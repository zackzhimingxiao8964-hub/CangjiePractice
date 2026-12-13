"""Regression checks for source isolation when generating release dictionary data."""
import sqlite3
import unittest
from unittest.mock import patch

import commercial_data
import cangjie_aliases


class CommercialDataTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        self.db.executescript("""
            CREATE TABLE chars(cp INTEGER PRIMARY KEY, tier INTEGER, yue TEXT,
                en TEXT, df TEXT, jp TEXT, py TEXT, bpmf TEXT, rsrc INTEGER,
                cj3 TEXT, p3 TEXT, cj5 TEXT, p5 TEXT);
            CREATE TABLE codes(gen INTEGER, code TEXT, cp INTEGER, pri INTEGER);
            CREATE TABLE split(cp INTEGER, parts TEXT);
            CREATE TABLE words(w TEXT PRIMARY KEY, jp TEXT, py TEXT, en TEXT,
                yue TEXT, hen TEXT, src INTEGER);
            CREATE TABLE cw(cp INTEGER, r INTEGER, w TEXT);
            CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
            INSERT INTO chars VALUES(23383,1,'nc-char','old-en','unihan','zi6','zi','b',1,'jnd','jnd','jnd','jnd');
            INSERT INTO chars(cp,tier,cj3,p3,cj5,p5) VALUES
                (25423,1,'qag','qag','qag','qag'), (25744,1,'qfbh','qfbh','qfbh','qfbh');
            INSERT INTO codes VALUES(5,'jnd',23383,1), (3,'qag',25423,1), (3,'qfbh',25744,1),
                (3,'jnd',23383,1), (5,'qag',25423,1), (5,'qfbh',25744,1);
            INSERT INTO split VALUES(23383,'keep-split');
            INSERT INTO words VALUES('overlap','nc-reading','old-py','open-en','nc-yue','nc-en',3);
            INSERT INTO cw VALUES(23383,0,'overlap');
        """)

    def regenerate(self):
        word = {"jp": "open-reading", "py": "zì", "en": "letter", "yue": "", "hen": "", "src": 2}
        with (
            patch.object(commercial_data.lexicon, "load_wordshk", side_effect=AssertionError("NC source opened")),
            patch.object(commercial_data.lexicon, "load_cedict", return_value=({}, {"字": []})),
            patch.object(commercial_data.lexicon, "load_canto", return_value=({}, {})),
            patch.object(commercial_data.lexicon, "load_subtlex", return_value={}),
            patch.object(commercial_data.lexicon, "load_hkfreq", return_value={}),
            patch.object(commercial_data.lexicon, "build_words", return_value=({"字": word}, {"字": ["字"]})) as build_words,
        ):
            result = commercial_data.regenerate(self.db)
            self.assertEqual({}, build_words.call_args.args[1])
            return result

    def test_overlapping_dictionary_rows_are_rebuilt_including_readings(self):
        result = self.regenerate()
        self.assertEqual(("字", "open-reading", "zì", "letter", "", "", 2),
                         self.db.execute("SELECT * FROM words").fetchone())
        self.assertIsNone(self.db.execute("SELECT yue FROM chars").fetchone()[0])
        self.assertEqual(0, result["after"]["wordshk_chars"])
        self.assertEqual(0, result["after"]["wordshk_words"])
        self.assertEqual(0, result["after"]["orphan_links"])
        self.assertEqual("keep-split", self.db.execute("SELECT parts FROM split").fetchone()[0])
        self.assertEqual("zi6", self.db.execute("SELECT jp FROM chars").fetchone()[0])

    def test_repeated_regeneration_is_logically_idempotent(self):
        first = self.regenerate()["after"]
        second = self.regenerate()["after"]
        self.assertEqual(first, second)
        self.assertEqual(commercial_data.PROFILE,
                         self.db.execute("SELECT v FROM meta WHERE k='data_profile'").fetchone()[0])

    def test_incomplete_input_schema_is_rejected(self):
        self.db.execute("DROP TABLE cw")
        with self.assertRaisesRegex(ValueError, "schema"):
            commercial_data.inspect(self.db)

    def test_legacy_codes_are_added_as_cangjie_three_alternatives(self):
        result = self.regenerate()
        self.assertEqual(2, result["after"]["codes"] - result["before"]["codes"])
        for char, primary, alias in (("捏", "qag", "qhxm"), ("撐", "qfbh", "qfbq")):
            self.assertEqual((f"{primary} {alias}", primary, primary, primary), self.db.execute(
                "SELECT cj3,p3,cj5,p5 FROM chars WHERE cp=?", (ord(char),)
            ).fetchone())
            self.assertEqual([(3, 0)], self.db.execute(
                "SELECT gen,pri FROM codes WHERE code=? AND cp=?", (alias, ord(char))
            ).fetchall())
        cangjie_aliases.verify(self.db)

    def test_codes_only_updates_sanitized_version_nine_and_can_be_repeated(self):
        self.db.executescript("""
            UPDATE chars SET yue=NULL;
            UPDATE words SET yue='', hen='', src=2;
            INSERT INTO meta VALUES ('data_profile','without-wordshk-dictionary-v1'), ('version','9');
        """)
        words = self.db.execute("SELECT * FROM words").fetchall()
        splits = self.db.execute("SELECT * FROM split").fetchall()
        sample = {"字": ("jnd",), "捏": ("qag",), "撐": ("qfbh",)}
        with patch.object(commercial_data.code_tables, "load", return_value={3: sample, 5: sample}):
            first = commercial_data.upgrade_codes(self.db)
            second = commercial_data.upgrade_codes(self.db)
        self.assertEqual(2, first["after"]["codes"] - first["before"]["codes"])
        self.assertEqual(first["after"], second["before"])
        self.assertEqual(second["before"], second["after"])
        self.assertEqual(words, self.db.execute("SELECT * FROM words").fetchall())
        self.assertEqual(splits, self.db.execute("SELECT * FROM split").fetchall())
        self.assertEqual((commercial_data.DB_VERSION,), self.db.execute("SELECT v FROM meta WHERE k='version'").fetchone())

    def test_codes_only_rejects_unsanitized_content(self):
        with self.db:
            self.db.executemany("INSERT INTO meta VALUES (?,?)", [
                ("data_profile", commercial_data.PROFILE), ("version", "9"),
            ])
        with self.assertRaisesRegex(ValueError, "excluded dictionary data"):
            commercial_data.upgrade_codes(self.db)
        self.assertEqual(("9",), self.db.execute("SELECT v FROM meta WHERE k='version'").fetchone())
        self.assertEqual(0, self.db.execute("SELECT COUNT(*) FROM codes WHERE code='qhxm'").fetchone()[0])


if __name__ == "__main__":
    unittest.main()
