import hashlib
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

from scripts.schedule_import import INDEX, REPOSITORY, check_blobs, component, parse_list, pin, sync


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

    def make_warehouse(self, root):
        (root / "index").mkdir()
        (root / INDEX).write_bytes(b"schools:\r\n- resource_folder: SAMPLE\r\n- resource_folder: GLOBAL_TOOLS\r\n")
        sample = root / "resources/SAMPLE"
        sample.mkdir(parents=True)
        (sample / "adapters.yaml").write_text(
            'adapters:\n- adapter_id: A\n  import_url: "http://example.edu.cn"\n  asset_js_path: "a.js"\n'
            '- adapter_id: B\n  import_url: ""\n  asset_js_path: "a.js"\n'
        )
        (sample / "a.js").write_bytes("// 课表\r\n".encode())
        (sample / "unused.js").write_text("unused")
        tools = root / "resources/GLOBAL_TOOLS"
        tools.mkdir()
        (tools / "adapters.yaml").write_text('adapters:\n- adapter_id: GENERAL_TOOL_02\n  asset_js_path: "test.js"')
        return sample

    def test_pin_contains_raw_bytes_once_without_catalogue_data(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            self.make_warehouse(root)
            data = pin(root, "a" * 40)
            self.assertNotIn(b"example.edu.cn", data)
            self.assertEqual(data, pin(root, "a" * 40))
            expected = {}
            for name in [INDEX, "resources/SAMPLE/adapters.yaml", "resources/SAMPLE/a.js",
                         "resources/GLOBAL_TOOLS/adapters.yaml"]:
                raw = (root / name).read_bytes()
                expected[name] = {"sha256": hashlib.sha256(raw).hexdigest(), "size": len(raw)}
            self.assertEqual({"repository": REPOSITORY, "commit": "a" * 40, "license": "MIT",
                              "files": expected}, json.loads(data))
            (root / "resources/GLOBAL_TOOLS/test.js").write_text("test")
            self.assertIn("resources/GLOBAL_TOOLS/test.js", json.loads(pin(root, "a" * 40))["files"])

    def test_check_never_writes_and_detects_pin_drift(self):
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            folder = self.make_warehouse(root)
            output = root / "assets/pin.json"
            expected = pin(root, "b" * 40)
            self.assertFalse(sync(expected, output, True))
            self.assertFalse(output.exists())
            self.assertTrue(sync(expected, output, False))
            self.assertTrue(sync(expected, output, True))
            self.assertFalse(sync(pin(root, "c" * 40), output, True))
            (folder / "a.js").write_text("changed")
            self.assertFalse(sync(pin(root, "b" * 40), output, True))
            self.assertEqual(expected, output.read_bytes())
            self.assertEqual([output], list(output.parent.iterdir()))

    def test_invalid_or_missing_sources_fail_closed(self):
        for part in [".", "..", "/absolute", "../file.js", "scripts/a.js", "a\\b", "%2e"]:
            with self.assertRaises(ValueError):
                component(part)
        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            folder = self.make_warehouse(root)
            with self.assertRaises(ValueError):
                pin(root, "branch")
            (folder / "a.js").rename(folder / "other.js")
            with self.assertRaises(ValueError):
                pin(root, "a" * 40)
            (folder / "a.js").symlink_to("other.js")
            with self.assertRaises(ValueError):
                pin(root, "a" * 40)

    def test_requires_exact_git_blob_even_with_clean_worktree(self):
        files = {INDEX: {"size": 3, "sha256": hashlib.sha256(b"abc").hexdigest()}}
        with patch("scripts.schedule_import.subprocess.check_output") as batch:
            batch.return_value = b"object blob 3\nabc\n"
            check_blobs(["git"], "a" * 40, files)
            for response in [b"path missing\n", b"object blob 3\nxyz\n", b"object blob 2\nab\n"]:
                batch.return_value = response
                with self.assertRaises(ValueError):
                    check_blobs(["git"], "a" * 40, files)
