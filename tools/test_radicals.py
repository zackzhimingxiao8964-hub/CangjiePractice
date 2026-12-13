"""Offline checks for correspondence between the teaching chart and bundled vector paths."""

from importlib.util import find_spec
import json
from pathlib import Path
import tempfile
import unittest


@unittest.skipUnless(find_spec("fontTools"), "Install tools/requirements-font-audit.txt for SVG checks")
class RadicalSourceTests(unittest.TestCase):
    def test_source_geometry_and_group_order(self):
        from audit_radicals import SOURCES, audit
        result = audit(None, SOURCES, True)
        self.assertEqual(result["third"], {"groups": 99, "vectors": 215})
        self.assertEqual(result["fifth"]["added"], {"e9": "Cjr5m-e1", "s11": "Cjr5m-s1"})
        self.assertEqual(result["commons_revision_hashes_checked"], 217)
        self.assertEqual(result["commons_matches"], 217)
        self.assertEqual(result["unchecked"], [])

    def test_mismatched_vector_is_rejected(self):
        from audit_radicals import SOURCES, audit
        with tempfile.TemporaryDirectory() as base:
            root = Path(base)
            (root / "manifest.json").write_bytes((SOURCES / "manifest.json").read_bytes())
            (root / "Cjrm-a0.svg").write_bytes((SOURCES / "Cjrm-a1.svg").read_bytes())
            with self.assertRaisesRegex(ValueError, "a0: local hash differs"):
                audit(None, root, False)

    def test_misplaced_group_is_rejected(self):
        from audit_radicals import SOURCES, audit
        with tempfile.TemporaryDirectory() as base:
            manifest = json.loads((SOURCES / "manifest.json").read_text(encoding="utf-8"))
            manifest["groups"].reverse()
            (Path(base) / "manifest.json").write_text(json.dumps(manifest), encoding="utf-8")
            with self.assertRaisesRegex(ValueError, "order differs"):
                audit(None, Path(base), True)


if __name__ == "__main__":
    unittest.main()
