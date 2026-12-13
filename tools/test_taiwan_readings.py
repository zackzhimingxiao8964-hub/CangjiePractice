"""Offline tests for the additional reading layer and its source boundaries."""
import gzip
import sqlite3
import unittest

from commercial_data import BUNDLE
import taiwan_readings as tw


class TaiwanReadingsTest(unittest.TestCase):
    def test_exact_dictionary_redirect_only(self):
        redirect = "\x1f「參」的異體字。"
        definitions = {ord("參"): "ㄘㄢ\x1f...\x1eㄕㄣ\x1f..."}
        self.assertEqual(("ㄘㄢ ㄕㄣ", tw.VARIANT),
                         tw.char_reading("㕘", "", "", redirect, ord("參"), definitions, {}))
        self.assertIsNone(tw.char_reading("㕘", "", "", redirect, ord("甲"), definitions, {}))
        self.assertIsNone(tw.char_reading("㕘", "", "", "", ord("參"), definitions, {}))

    def test_mixed_redirect_does_not_drop_modern_reading(self):
        mixed = "\x1f「臺」的異體字。\x1eㄊㄞ\x1f地名用字。"
        self.assertIsNone(tw.char_reading("台", "tái tāi", "ㄊㄞˊ ㄊㄞ", mixed, ord("台"), {}, {}))

    def test_preserve_syllable_boundaries_neutral_tone_and_erhua(self):
        self.assertEqual("ㄒㄧ ㄢ", tw.transcribe("xi1 an1"))
        self.assertEqual("ㄒㄧㄢ", tw.transcribe("xian1"))
        self.assertEqual("ㄓㄜˋ ˙ㄍㄜ", tw.transcribe("zhe4 ge5"))
        self.assertEqual("ㄧ ㄎㄨㄞˋㄦ", tw.transcribe("yi1 kuai4 r5"))
        self.assertEqual("ㄕˊ ㄎㄜˋ", tw.transcribe("shi2ke4"))
        self.assertEqual("", tw.transcribe("ka3 la1 O K"))
        self.assertEqual("", tw.transcribe("wu4 cue"))
        self.assertEqual("", tw.transcribe("xx5"))

    def test_word_matching_is_exact_and_source_specific(self):
        moe = {"危險": "ㄨㄟˊ ㄒㄧㄢˇ"}
        cedict = {"銀行": [("yin2 hang2", ["bank"], "银行", False)]}
        self.assertEqual(("ㄨㄟˊ ㄒㄧㄢˇ", 0), tw.word_reading("危險", "wēixiǎn", moe, cedict))
        self.assertEqual(("ㄧㄣˊ ㄏㄤˊ", 1), tw.word_reading("銀行", "yínháng", moe, cedict))
        with self.assertRaisesRegex(ValueError, "version mismatch"):
            tw.word_reading("銀行", "yínxíng", moe, cedict)

    def test_bundled_reading_coverage_and_source_integrity(self):
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        db.deserialize(gzip.decompress(BUNDLE.read_bytes()))
        summary = tw.verify(db)
        self.assertEqual(61272, summary["bpmf_chars"])
        self.assertEqual(72, summary["bpmf_added_chars"])
        self.assertEqual(22431, summary["bpmf_moe_words"])
        self.assertEqual(7172, summary["bpmf_converted_words"])
        self.assertEqual({"卡拉OK", "唱K", "勿cue"},
                         {w for w, in db.execute("SELECT w FROM words WHERE bpmf=''")})
        self.assertEqual(0, db.execute(
            "SELECT COUNT(*) FROM chars WHERE tier>0 AND (py<>'' OR en<>'' OR zh<>'') "
            "AND COALESCE(tw_bpmf,bpmf,'')=''").fetchone()[0])
        db.execute("UPDATE chars SET tw_bpmf='ㄨㄟ' WHERE cp=?", (ord("危"),))
        with self.assertRaisesRegex(ValueError, "MOE reading/source mismatch"):
            tw.verify(db)


if __name__ == "__main__":
    unittest.main()
