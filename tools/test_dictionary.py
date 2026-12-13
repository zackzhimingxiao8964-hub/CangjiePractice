"""Repeatable offline checks for the pinned table inputs and release kit."""
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from audit_dictionary import assigned_ideographs, validate_parts
import blocks
import build_split
import code_tables
import commercial_data
import readings
import rebuild_dictionary
import verify_release


class TableTest(unittest.TestCase):
    def test_exact_assignments_and_aliases(self):
        codes = code_tables.codes_for
        self.assertIn("xvop", codes(ord("㤀"), 5))
        self.assertNotIn("xvop", codes(ord("𡛐"), 5))
        self.assertEqual(("hxdi", "hldi"), codes(ord("𡬯"), 5)[:2])
        self.assertEqual("mwyl", codes(ord("面"), 3)[0])
        self.assertEqual("mwsl", codes(ord("面"), 5)[0])
        self.assertEqual(("ano",), codes(0x2B81E, 3))
        for text, primary, compatibility in (("捏", "qag", "qhxm"), ("撐", "qfbh", "qfbq")):
            group = codes(ord(text), 3)
            self.assertEqual(primary, group[0])
            self.assertEqual(1, group.count(compatibility))

    def test_every_assigned_character_and_only_assigned_ranges(self):
        self.assertEqual(102999, sum(b-a+1 for a,b in blocks.HAN_RANGES))
        for cp in (0xFA6E, 0xFA6F, 0x2B81F, 0x2CEAE, 0x2EBE1, 0x3134B, 0x3347A):
            self.assertFalse(blocks.is_han(cp))
            self.assertFalse(build_split.is_comp(chr(cp)))
        for cp in (0xF900, 0xFAD9, 0x2FA1D, 0x2B81E, 0x33479):
            self.assertTrue(build_split.is_comp(chr(cp)))
            for gen in (3, 5):
                self.assertTrue(code_tables.codes_for(cp, gen))

    def test_unicode_ranges_reject_gaps_and_malformed_records(self):
        first = "20000;<CJK Ideograph Extension B, First>;Lo"
        last = "20002;<CJK Ideograph Extension B, Last>;Lo"
        compat = "F900;CJK COMPATIBILITY IDEOGRAPH-F900;Lo"
        self.assertEqual({0x20000, 0x20001, 0x20002, 0xF900},
                         assigned_ideographs([first, last, compat, "0041;LATIN CAPITAL LETTER A;Lu"]))
        for lines in ([first], [last], [first, first], [first, last.replace("B,", "C,")]):
            with self.assertRaises(ValueError):
                assigned_ideographs(lines)

    def test_unresolved_ids_entity_is_not_a_component(self):
        self.assertFalse(build_split.is_comp("&CDP-8CA1;"))
        self.assertFalse(build_split.is_comp(""))
        self.assertIsNone(build_split._flatten(build_split.parse("⿰亻&CDP-8CA1;")[0], 4))

    def test_compatibility_shapes_are_not_new_phonetic_evidence(self):
        ids = {"𬞵": "⿱艹銀"}
        self.assertIsNotNone(build_split.parse(ids["𬞵"])[0])
        self.assertIsNone(readings.phonetic_of("𬞵", ids, 140))

    def test_segments_handle_astral_components_without_inferring_actual_rules(self):
        primary = {(5, ord("日")): "a", (5, ord("月")): "b", (5, ord("𦥔")): "hxl"}
        validate_parts("日1F月1F", "ab", 5, primary)
        validate_parts("𦥔2D月1F", "hxb", 5, primary)
        validate_parts("𦥔2H月1F", "hlb", 5, primary)
        validate_parts("𦥔1L月1F", "xb", 5, primary)
        for parts, code in [("日1F", "a"), ("日1F月", "ab"), ("日1F月1F", "ac"),
                            ("日1F月1F", "abc"), ("月2H日1F", "bba"), ("日1F月1Z", "ab"),
                            ("a1L月1F", "ab"), ("𦥔2D月1F", "hlb"), ("𦥔3T月1F", "hx")]:
            with self.subTest(parts=parts, code=code), self.assertRaises(ValueError):
                validate_parts(parts, code, 5, primary)

    def test_direct_form_not_overwritten_by_inferred_match(self):
        aligner = build_split.Aligner({"日": "a"})
        aligner.learned[0]["日"] = {"b", "a"}
        self.assertEqual("F", aligner.cand("日", True)["a"][0])
        self.assertEqual("L", aligner.cand("日", True)["b"][0])

    def test_shared_rows_not_duplicated(self):
        same = ("⿰", "ab", "日1F月1F")
        data = {3: {"明": same, "三": ("⿱", "mmm", "一1F二2F")}, 5: {"明": same}}
        self.assertEqual([(ord("明"), 0, *same), (ord("三"), 3, *data[3]["三"])],
                         list(build_split.split_records(data)))

    def test_sources_and_output_paths_cannot_alias(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "input.dbz"
            for output, report in [(path, path), (commercial_data.BUNDLE, path.with_suffix(".json")),
                                   (path.with_suffix(".out"), commercial_data.BUNDLE)]:
                with self.assertRaises(ValueError):
                    commercial_data.build(path, output, report)
            with self.assertRaises(ValueError):
                rebuild_dictionary.rebuild(commercial_data.BUNDLE, path)

    def test_pinned_ids(self):
        self.assertEqual({"ids.txt", "ids-ext-cdef.txt"}, set(commercial_data.ids_digests()))
        with patch.object(commercial_data, "sha256", return_value="bad"), self.assertRaises(ValueError):
            commercial_data.ids_digests()

    def test_release_names(self):
        for path in ("", "../source", "dir/../secret", "/root", "dir//skipped", "C:/file", "a\\b"):
            with self.subTest(path=path), self.assertRaises(ValueError):
                verify_release.safe_archive_name(path)
        self.assertEqual("倉頡練習/明.kt", str(verify_release.safe_archive_name("倉頡練習/明.kt")))


if __name__ == "__main__":
    unittest.main()
