import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from scripts.schedule_import import (
    DEMO_URL, component, import_host, parse_list, school_parent, script_exclusion, snapshot, sync,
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
                    "https://example.invalid/\\path"]:
            with self.subTest(url=url), self.assertRaises(ValueError):
                import_host("A", url)

    def test_fixed_literals_take_priority_over_size(self):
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
            self.assertEqual("oversized", script_exclusion(host, b"x\n" + script))
        self.assertEqual("ip_literal", script_exclusion("192.0.2.1", b""))
        self.assertEqual("ip_literal", script_exclusion(host, b"// 192.0.2.1"))

    def test_paths_and_parents(self):
        for part in [".", "..", "/absolute", "../file.js", "scripts/a.js", "a\\b"]:
            with self.assertRaises(ValueError):
                component(part)
        self.assertEqual("example.edu.cn", school_parent("a.b.example.edu.cn"))
        for host in ["example.edu.cn", "portal.example.com", "x.example.edu.cn.invalid"]:
            self.assertIsNone(school_parent(host))

    def test_filters_and_drift_detection(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "index").mkdir()
            (root / "index/root_index.yaml").write_text(
                "schools:\n  - id: SAMPLE\n    name: Sample\n    initial: S\n    resource_folder: GLOBAL_TOOLS\n"
            )
            folder = root / "resources/GLOBAL_TOOLS"
            folder.mkdir(parents=True)
            (folder / "school.js").write_text("void 0;")
            rows = ["adapters:"]
            for key, url in [
                ("GENERAL_TOOL_01", ""), ("GENERAL_TOOL_02", ""), ("empty", ""),
                ("plain", "http://example.invalid"), ("school", "https://example.invalid"),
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
            expected = snapshot(root, "example")
            adapters = json.loads(expected["catalog.json"])["schools"][0]["adapters"]
            self.assertEqual([DEMO_URL, "https://example.invalid"], [a["import_url"] for a in adapters])
            source = json.loads(expected["SOURCE.json"])
            self.assertEqual((1, 2, 1), (source["schools"], source["adapters"], source["scripts"]))
            self.assertEqual({"test": 1, "fixed_authentication": 1, "empty_url": 1, "not_https": 1},
                             source["excluded_adapters"])
            (folder / "school.js").write_bytes(b'const apiKey = "' + b"x" * 16 + b'";')
            filtered = snapshot(root, "example")
            self.assertEqual(3, json.loads(filtered["SOURCE.json"])["excluded_adapters"]["fixed_authentication"])
            self.assertEqual([], json.loads(filtered["catalog.json"])["schools"])
            self.assertNotIn("scripts/GLOBAL_TOOLS/school.js", filtered)
            output = root / "assets"
            self.assertTrue(sync(expected, output, True))
            self.assertEqual([], sync(expected, output, False))
            self.assertEqual([], sync(expected, output, True))
            (output / "catalog.json").write_text("changed")
            (output / "obsolete.js").write_text("")
            self.assertCountEqual(["catalog.json", "obsolete.js"], sync(expected, output, True))
            self.assertEqual("changed", (output / "catalog.json").read_text())
