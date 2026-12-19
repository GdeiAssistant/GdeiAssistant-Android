import hashlib
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from scripts.schedule_import import (
    DEFAULT_OUTPUT, allowed_hosts, component, import_host, literal_urls, parse_list,
    script_exclusion, snapshot, sync,
)


class WarehouseTest(unittest.TestCase):
    def test_comments_indentation_escapes_and_literal_block(self):
        rows = parse_list(r'''# Test
adapters: # header
- name: "A \"quoted\" # name" # comment
  category: GENERAL_TOOL
  description: |
    First line
    Second: # literal
- name: "B"
  description: "line\nnext"
''', "adapters")
        self.assertEqual(rows, [
            {"name": 'A "quoted" # name', "category": "GENERAL_TOOL",
             "description": "First line\nSecond: # literal\n"},
            {"name": "B", "description": "line\nnext"},
        ])
        self.assertEqual([], parse_list("adapters: []\n  # disabled", "adapters"))

    def test_rejects_unsupported_or_ambiguous_yaml(self):
        for text in ["schools:\n", "adapters: []\n- key: A", "adapters:\n  key: A", "adapters:\n- key: []",
                     "adapters:\n- key: A\n  key: B", 'adapters:\n- key: "A" junk',
                     "adapters:\n- key: A\n   name: B"]:
            with self.subTest(text=text), self.assertRaises(ValueError):
                parse_list(text, "adapters")

    def test_block_ends_at_next_field(self):
        text = "\ufeff# header\nadapters:\n  - body: |\n      one\n\n        two\n    id: A"
        self.assertEqual([{"body": "one\n\n  two\n", "id": "A"}], parse_list(text, "adapters"))

    def test_import_host(self):
        self.assertEqual("example.invalid", import_host("A", "https://EXAMPLE.invalid/login"))
        for url in ["https:///path", "https://user@example.invalid", "https://example.invalid ",
                    "https://example.invalid/\\path", "https://edu.cn", "https://example.invalid:0",
                    "https://example.invalid:99999", "https://bad..example.edu.cn"]:
            with self.subTest(url=url), self.assertRaises(ValueError):
                import_host("A", url)

    def test_fixed_literals(self):
        value = b"x" * 16
        for prefix, quote in [(b"const AES_KEY =", b"'"), (b'"apiKey":', b'"'),
                              (b"clientSecret:", b"`"), (b"access_token =", b'"')]:
            script = prefix + quote + value + quote + b";\n" * 601
            self.assertEqual("fixed_authentication", script_exclusion("example.invalid", script))
        for script in [b"const key = readValue()", b"key: `${course.id}-${day}`",
                       b"label: '" + value + b"'"]:
            self.assertIsNone(script_exclusion("example.invalid", script))

    def test_script_size_and_address_filters(self):
        host = "example.invalid"
        for ending in [b"", b"\n"]:
            script = b"x\r\n" * 599 + b"x" + ending
            self.assertIsNone(script_exclusion(host, script))
            self.assertIsNone(script_exclusion(host, b"x\n" + script))
        self.assertEqual("ip_literal", script_exclusion("192.0.2.1", b""))
        self.assertEqual("ip_literal", script_exclusion(host, b"// 192.0.2.1"))

    def test_paths_and_default_output(self):
        for part in [".", "..", "/absolute", "../file.js", "scripts/a.js", "a\\b"]:
            with self.assertRaises(ValueError):
                component(part)
        self.assertFalse(DEFAULT_OUTPUT.is_relative_to(Path("app/src/main").resolve()))

    def test_literal_http_requests(self):
        for script in [
            b"fetch('http://api.example.invalid')",
            b"fetch('http://' + host)",
            b"""const re = /["']/; fetch('http://example.invalid')""",
            b'const base = "HTTP://example.invalid:80/path";',
            b"fetch(`http://example.invalid/${id}`)",
            b"/* comment */ const url = 'https://example.invalid'; fetch('http://example.invalid')",
            br"""const quoted = "a\"b"; fetch('http:\/\/example.invalid')""",
            b"const marker = '/*'; fetch('http://example.invalid')",
            b"const ns = 'http://www.w3.org/2000/svg/other'",
            b"const x = 'http://www.w3.org.evil.invalid/2000/svg'",
        ]:
            with self.subTest(script=script):
                self.assertEqual("http_request", script_exclusion("example.invalid", script))

    def test_ignore_comments_xml_and_https(self):
        for script in [
            b"// fetch('http://example.invalid')\r\nfetch('https://example.invalid')",
            b"/*\n * const url = 'http://example.invalid'\n */",
            b"const url = 'https://example.invalid'; // http://example.invalid",
            b'document.createElementNS("http://www.w3.org/2000/svg", "svg")',
            b"const xml = `<x xmlns='http://www.w3.org/1999/xhtml'/>`",
            b'const type = "http://www.w3.org/2001/XMLSchema-instance"',
        ]:
            with self.subTest(script=script):
                self.assertIsNone(script_exclusion("example.invalid", script))

    def test_host_policy_is_bounded_by_school_domain(self):
        script = b"""
        // https://comment.example.edu.cn
        /* 'https://ignored.example.edu.cn' */
        fetch('https://COURSES.example.edu.cn:8443/portal')
        fetch(`https://a.b.example.edu.cn/${id}`)
        const links = ['https://courses.example.edu.cn', 'https://evil-example.edu.cn',
                       'https://example.edu.cn.evil.com', 'http://other.example.edu.cn',
                       'https://user@private.example.edu.cn', 'https://edu.cn', 'https://other.edu.cn'];
        """
        expected = ["example.edu.cn", "a.b.example.edu.cn", "courses.example.edu.cn"]
        for host in ["login.example.edu.cn", "a.b.login.example.edu.cn", "example.edu.cn"]:
            self.assertEqual(expected, allowed_hosts(host, literal_urls(script)))
        self.assertEqual(["portal.example.invalid"], allowed_hosts(
            "portal.example.invalid", ["https://a.portal.example.invalid", "https://other.example.invalid"]))
        host = import_host("A", "https://LOGIN.例子.EDU.CN.:443/")
        self.assertEqual(["xn--fsqu00a.edu.cn", "a.xn--fsqu00a.edu.cn"],
                         allowed_hosts(host, ["https://a.例子.edu.cn"]))

    def make_warehouse(self, root):
        (root / "index").mkdir()
        (root / "index/root_index.yaml").write_text(
            "schools:\n  - id: SAMPLE\n    name: Sample\n    initial: S\n    resource_folder: GLOBAL_TOOLS\n"
        )
        folder = root / "resources/GLOBAL_TOOLS"
        folder.mkdir(parents=True)
        (folder / "school.js").write_text('fetch("https://courses.example.edu.cn/课表")', encoding="utf-8")
        rows = ["adapters:"]
        for key, url in [
            ("GENERAL_TOOL_01", ""), ("GENERAL_TOOL_02", ""), ("empty", ""),
            ("plain", "http://example.invalid"), ("school", "https://login.example.edu.cn"),
            ("WakeUp", "https://example.invalid"),
        ]:
            rows.append(f'''  - adapter_id: "{key}"
    adapter_name: "Sample"
    category: GENERAL_TOOL
    import_url: "{url}"
    asset_js_path: "school.js"
    maintainer: "Example"
    description: "Local"''')
        (folder / "adapters.yaml").write_text("\n".join(rows))
        return folder

    def test_filters(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            folder = self.make_warehouse(root)
            expected = snapshot(root, "example")
            adapters = json.loads(expected["catalog.json"])["schools"][0]["adapters"]
            self.assertEqual(["school"], [a["id"] for a in adapters])
            self.assertEqual(["example.edu.cn", "courses.example.edu.cn"], adapters[0]["allowed_hosts"])
            source = json.loads(expected["SOURCE.json"])
            self.assertEqual((1, 1, 1), (source["schools"], source["adapters"], source["scripts"]))
            self.assertEqual({"test": 2, "fixed_authentication": 1, "empty_url": 1, "not_https": 1},
                             source["excluded_adapters"])
            (folder / "school.js").write_bytes(b'const apiKey = "' + b"x" * 16 + b'";')
            filtered = snapshot(root, "example")
            self.assertEqual(2, json.loads(filtered["SOURCE.json"])["excluded_adapters"]["fixed_authentication"])
            self.assertEqual([], json.loads(filtered["catalog.json"])["schools"])
            self.assertNotIn("scripts/GLOBAL_TOOLS/school.js", filtered)
            (folder / "school.js").write_bytes(b'fetch("http://example.invalid/")')
            filtered = snapshot(root, "example")
            self.assertEqual(1, json.loads(filtered["SOURCE.json"])["excluded_adapters"]["http_request"])
            self.assertNotIn("scripts/GLOBAL_TOOLS/school.js", filtered)

    def test_manifest_hashes_every_payload_byte_and_detects_drift(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.make_warehouse(root)
            expected = snapshot(root, "example")
            manifest = json.loads(expected["manifest.json"])["files"]
            self.assertEqual(set(expected) - {"manifest.json"}, set(manifest))
            self.assertEqual({"scripts/GLOBAL_TOOLS/school.js", "catalog.json", "SOURCE.json"}, set(manifest))
            for name, record in manifest.items():
                self.assertEqual({"sha256": hashlib.sha256(expected[name]).hexdigest(),
                                  "size": len(expected[name])}, record)
            output = root / "snapshot"
            self.assertTrue(sync(expected, output, True))
            self.assertEqual([], sync(expected, output, False))
            self.assertEqual([], sync(expected, output, True))
            (output / "catalog.json").write_text("changed")
            (output / "manifest.json").write_text("{}")
            (output / "SOURCE.json").unlink()
            (output / "obsolete.js").write_text("")
            self.assertCountEqual(["catalog.json", "obsolete.js", "manifest.json", "SOURCE.json"],
                                  sync(expected, output, True))
            self.assertEqual("changed", (output / "catalog.json").read_text())
