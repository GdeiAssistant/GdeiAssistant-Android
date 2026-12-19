"""Build a schedule import snapshot from a reviewed warehouse checkout."""

import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import subprocess
from urllib.parse import urlsplit

DEFAULT_OUTPUT = Path(__file__).resolve().parents[1] / "build/schedule-import"
# These scripts embed fixed authentication material. Do not redistribute it.
EXCLUDED = {("GLOBAL_TOOLS", "WakeUp"), ("YIBINU", "YIBINU_01")}


def ignored_line(line):
    return not line.strip() or line.lstrip().startswith("#")


def list_start(lines, root):
    for i, line in enumerate(lines, 1):
        if ignored_line(line):
            continue
        if root == "adapters" and line.strip() == "adapters: []" and all(map(ignored_line, lines[i:])):
            return None
        if line.split("#", 1)[0].strip() != root + ":":
            raise ValueError(f"Expected {root} header at line {i}")
        return i
    raise ValueError(f"Empty {root}")


def scalar(lines, i, indent, raw):
    if raw.startswith('"'):
        value, end = json.JSONDecoder().raw_decode(raw)
        if raw[end:].strip() and not raw[end:].lstrip().startswith("#"):
            raise ValueError(f"Unexpected text at line {i}")
    elif raw.strip() == "|":
        first = i
        while i < len(lines) and (not lines[i].strip() or lines[i].startswith(" " * (indent + 3))):
            i += 1
        block = lines[first:i]
        width = min((len(s) - len(s.lstrip(" ")) for s in block if s.strip()), default=0)
        value = "\n".join(s[width:] for s in block).rstrip("\n") + "\n"
    elif re.fullmatch(r"[A-Za-z0-9_-]+", raw.strip()):
        value = raw.strip()
    else:
        raise ValueError(f"Unsupported scalar at line {i}")
    return value, i


def parse_list(text, root):
    """Warehouse YAML subset: a single list of flat string maps."""
    lines = text.lstrip("\ufeff").splitlines()
    i = list_start(lines, root)
    if i is None:
        return []
    rows = []
    indent = None
    while i < len(lines):
        line = lines[i]
        i += 1
        if ignored_line(line):
            continue
        match = re.fullmatch(r"( *)(- )?(\w+): *(.*)", line)
        if not match:
            raise ValueError(f"Invalid YAML at line {i}")
        space, start, key, raw = match.groups()
        if start:
            if indent is None:
                indent = len(space)
            rows.append({})
        if indent is None or len(space) != indent + (0 if start else 2) or key in rows[-1]:
            raise ValueError(f"Unexpected indentation or duplicate key at line {i}")
        value, i = scalar(lines, i, indent, raw)
        rows[-1][key] = value
    if not rows:
        raise ValueError(f"Empty {root}")
    return rows


def read_list(path, root):
    return parse_list(path.read_text(encoding="utf-8"), root)


def component(name):
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]*", name):
        raise ValueError("Invalid path component")
    return name


IPV4 = re.compile(rb"(?<![0-9.])(?:[0-9]{1,3}\.){3}[0-9]{1,3}(?![0-9.])")
DNS_LABEL = re.compile(r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")


def canonical_host(host):
    name = host.encode("idna").decode("ascii").lower().removesuffix(".")
    if len(name) > 253 or not all(DNS_LABEL.fullmatch(label) for label in name.split(".")):
        raise ValueError("Invalid host")
    return name


def school_domain(host):
    if host.endswith(".edu.cn"):
        return ".".join(host.split(".")[-3:])
    return host


def public_script(folder, path):
    source = path.read_bytes()
    # Omit comments containing contact details or student/staff examples.
    markers = {
        "HUAT": "studId", "AEPU": "清洗教师名", "HBGUHX": "@qq.com", "HIST": "教师单元格形如",
        "UJS": "@", "JNGCXY": "@", "GDOU": "特别鸣谢 @",
    }
    if folder in markers:
        source = b"".join(line for line in source.splitlines(keepends=True)
                          if not (line.lstrip().startswith((b"//", b"* ")) and markers[folder].encode() in line))
    return source


def encode(obj):
    return (json.dumps(obj, ensure_ascii=False, indent=2) + "\n").encode()


# Match assigned literals and object properties, excluding interpolated templates.
KEY_LITERAL = re.compile(
    rb"""\b[\w-]*(?:key|secret|token|password|passwd|authorization)['"]?\s*[:=]\s*"""
    rb"""(['"`])(?:Bearer\s+)?(?![^'"`\r\n]*\$\{)[^\s'"`]{12,}\1""",
    re.IGNORECASE,
)


def adapter_url(folder, row):
    key = folder, row["adapter_id"]
    if folder == "GLOBAL_TOOLS" and row["adapter_id"] in {"GENERAL_TOOL_01", "GENERAL_TOOL_02"}:
        return None, "test"
    if key in EXCLUDED:
        return None, "fixed_authentication"
    url = row.get("import_url", "")
    if not url:
        return None, "empty_url"
    if urlsplit(url).scheme != "https":
        return None, "not_https"
    return url, None


def import_host(folder, url):
    target = urlsplit(url)
    if not target.hostname or target.username is not None or "\\" in url or any(c <= " " for c in url):
        raise ValueError(f"Invalid import URL in {folder}")
    host = canonical_host(target.hostname)
    if target.port == 0 or target.netloc.endswith(":") or host == "edu.cn":
        raise ValueError(f"Invalid import origin in {folder}")
    return host


# Scan quoted strings and template literals together with comments, so a
# comment marker in a string never hides the next URL. No script is executed.
JS_TOKEN = re.compile(
    r"//[^\r\n]*|/\*.*?\*/|"
    # Skip common regex literals with quote characters, e.g. /["']/.
    r"(?:^|[=(,:;!?{\[]|\breturn)\s*/(?![*/])(?:\\.|\[(?:\\.|[^\]\\\r\n])*\]|[^/\\\[\r\n])+/[a-z]*|"
    r"""'(?:\\.|[^'\\\r\n])*'|"(?:\\.|[^"\\\r\n])*"|`(?:\\.|[^`\\])*`""",
    re.DOTALL,
)
URL = re.compile(r"""https?://[^\s'"`<>()\\]*""", re.IGNORECASE)
XML_NAMESPACES = {
    "http://www.w3.org/1999/xhtml",
    "http://www.w3.org/1999/xlink",
    "http://www.w3.org/2000/svg",
    "http://www.w3.org/2000/xmlns/",
    "http://www.w3.org/2001/XMLSchema",
    "http://www.w3.org/2001/XMLSchema-instance",
    "http://www.w3.org/XML/1998/namespace",
    "http://schemas.xmlsoap.org/soap/envelope/",
}


def literal_urls(source):
    for token in JS_TOKEN.finditer(source.decode("utf-8")):
        if token[0][0] not in "'\"`":
            continue
        value = token[0][1:-1].replace(r"\/", "/")
        yield from URL.findall(value)


def allowed_hosts(host, urls):
    domain = school_domain(host)
    additional = set()
    if domain.endswith(".edu.cn"):
        for url in urls:
            try:
                if not url.lower().startswith("https://"):
                    continue
                name = import_host("script", url)
            except ValueError:
                continue
            if name.endswith("." + domain):
                additional.add(name)
    return [domain, *sorted(additional)]


def script_exclusion(host, source, urls=None):
    if KEY_LITERAL.search(source):
        return "fixed_authentication"
    if IPV4.search(host.encode()) or IPV4.search(source):
        return "ip_literal"
    if urls is None:
        urls = literal_urls(source)
    if any(url.lower().startswith("http://") and url not in XML_NAMESPACES for url in urls):
        return "http_request"
    return None


def catalog_entry(row, url, hosts, asset):
    return {
        "id": row["adapter_id"], "name": row["adapter_name"], "category": row["category"],
        "import_url": url, "allowed_hosts": hosts, "script": asset,
        "maintainer": re.sub(r"\S*@\S+|\d{7,}", "", row["maintainer"]).strip(),
        "description": re.split(r"[,，]如果有误请加入QQ频道|[,，]如有错误请联系作者|[,，][^,，]*@|\d{7,}",
                                row["description"])[0].strip(),
    }


def snapshot(warehouse, commit):
    schools = read_list(warehouse / "index/root_index.yaml", "schools")
    catalog, files = [], {}
    excluded = Counter()
    count = 0
    for school in schools:
        folder = component(school["resource_folder"])
        directory = warehouse / "resources" / folder
        if directory.is_symlink() or (directory / "adapters.yaml").is_symlink():
            raise ValueError("Unexpected warehouse symlink")
        adapters = []
        for row in read_list(directory / "adapters.yaml", "adapters"):
            url, reason = adapter_url(folder, row)
            if reason:
                excluded[reason] += 1
                continue
            host = import_host(folder, url)
            filename = component(row["asset_js_path"])
            path = directory / filename
            if not filename.endswith(".js") or path.is_symlink():
                raise ValueError(f"Invalid script in {folder}")
            asset = f"scripts/{folder}/{filename}"
            source = public_script(folder, path)
            urls = list(literal_urls(source))
            reason = script_exclusion(host, source, urls)
            if reason:
                excluded[reason] += 1
                continue
            files[asset] = source
            adapters.append(catalog_entry(row, url, allowed_hosts(host, urls), asset))
        if adapters:
            catalog.append({k: school[k] for k in ("id", "name", "initial")} | {"adapters": adapters})
            count += len(adapters)
    script_count = len(files)
    files["catalog.json"] = encode({"schools": catalog})
    files["SOURCE.json"] = encode({
        "warehouse": "shiguang_warehouse", "commit": commit, "license": "MIT",
        "schools": len(catalog), "adapters": count, "scripts": script_count,
        "excluded_schools": len(schools) - len(catalog), "excluded_adapters": dict(excluded),
    })
    files["manifest.json"] = encode({"files": {
        path: {"sha256": hashlib.sha256(data).hexdigest(), "size": len(data)}
        for path, data in sorted(files.items())
    }})
    return files


def sync(files, output, check):
    existing = {p.relative_to(output).as_posix() for p in output.rglob("*") if p.is_file()}
    differences = sorted(existing - files.keys())
    for asset, data in files.items():
        path = output / asset
        if check:
            if not path.is_file() or path.read_bytes() != data:
                differences.append(asset)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    return differences


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("warehouse", type=Path)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT,
                        help="snapshot directory (default: build/schedule-import)")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    git = ["git", "--no-optional-locks", "-C", str(args.warehouse)]
    commit = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
    if subprocess.check_output(git + ["status", "--porcelain", "--", "index", "resources", "LICENSE"]):
        parser.error("Use a clean warehouse checkout")
    if not (args.warehouse / "LICENSE").read_text(encoding="utf-8").startswith("MIT License"):
        parser.error("Review the changed warehouse license")
    files = snapshot(args.warehouse, commit)
    differences = sync(files, args.output, args.check)
    if differences:
        parser.error("Changed or obsolete assets: " + ", ".join(differences))


if __name__ == "__main__":
    main()
