"""Pin raw resources from a reviewed schedule adapter warehouse checkout."""

import argparse
import hashlib
from io import BytesIO
from itertools import groupby
import json
from pathlib import Path
import re
import subprocess

REPOSITORY = "ShiGuangSchedule/shiguang_warehouse"
DEFAULT_OUTPUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/schedule-import/pin.json"
INDEX = "index/root_index.yaml"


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


def required_file(root, relative):
    path = root / relative
    if path.resolve() != root.resolve() / relative or not path.is_file():
        raise ValueError(f"Missing or indirect file: {relative}")
    return path


def warehouse_paths(root):
    paths = {INDEX}
    for school in read_list(required_file(root, INDEX), "schools"):
        folder = component(school["resource_folder"])
        base = f"resources/{folder}"
        metadata = f"{base}/adapters.yaml"
        paths.add(metadata)
        for row in read_list(required_file(root, metadata), "adapters"):
            script = component(row["asset_js_path"])
            if not script.endswith(".js"):
                raise ValueError(f"Invalid script in {folder}")
            relative = f"{base}/{script}"
            # The disabled second test tool references a nonexistent file upstream.
            if (folder, row["adapter_id"], script) == ("GLOBAL_TOOLS", "GENERAL_TOOL_02", "test.js"):
                if not (root / relative).exists():
                    continue
            required_file(root, relative)
            paths.add(relative)
    return paths


def pin_bytes(commit, files):
    if not re.fullmatch("[0-9a-f]{40}", commit):
        raise ValueError("Expected full commit id")
    header = {"repository": REPOSITORY, "commit": commit, "license": "MIT"}
    # One line per school keeps the asset compact and pin updates reviewable.
    groups = []
    for _, paths in groupby(sorted(files), key=lambda name: name.rsplit("/", 1)[0]):
        group = {path: files[path] for path in paths}
        groups.append(json.dumps(group, separators=(",", ":"))[1:-1])
    data = json.dumps(header, indent=2)[:-2] + ',\n  "files": {\n    '
    return (data + ",\n    ".join(groups) + "\n  }\n}\n").encode()


def check_blobs(git, commit, files):
    """Reject ignored files and clean worktrees with checkout-time transformations."""
    queries = "".join(f"{commit}:{path}\n" for path in files).encode()
    data = BytesIO(subprocess.check_output(git + ["cat-file", "--batch"], input=queries))
    for path, record in files.items():
        header = data.readline().split()
        if len(header) != 3 or header[1] != b"blob" or int(header[2]) != record["size"]:
            raise ValueError(f"Missing or changed upstream file: {path}")
        digest = hashlib.sha256(data.read(record["size"])).hexdigest()
        if record["sha256"] != digest or data.read(1) != b"\n":
            raise ValueError(f"Checkout differs from upstream bytes: {path}")


def pin(root, commit, git=None):
    files = {}
    for relative in warehouse_paths(root):
        raw = (root / relative).read_bytes()
        if len(raw) > 4_194_304:
            raise ValueError(f"File exceeds client limit: {relative}")
        files[relative] = {"sha256": hashlib.sha256(raw).hexdigest(), "size": len(raw)}
    if git is not None:
        check_blobs(git, commit, files)
    return pin_bytes(commit, files)


def sync(data, output, check):
    if check:
        return output.is_file() and output.read_bytes() == data
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_bytes(data)
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("warehouse", type=Path)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="pin JSON file")
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    git = ["git", "--no-optional-locks", "-C", str(args.warehouse)]
    commit = subprocess.check_output(git + ["rev-parse", "HEAD"], text=True).strip()
    if subprocess.check_output(git + ["status", "--porcelain", "--", "index", "resources", "LICENSE"]):
        parser.error("Use a clean warehouse checkout")
    if not required_file(args.warehouse, "LICENSE").read_text(encoding="utf-8").startswith("MIT License"):
        parser.error("Review the changed warehouse license")
    if not sync(pin(args.warehouse, commit, git), args.output, args.check):
        parser.error("Missing or outdated pin")


if __name__ == "__main__":
    main()
