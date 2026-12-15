"""Tests for import_xlsx.py, using a small made-up workbook (never the real diary)."""

import datetime as dt
import json
import sys
import tempfile
import unittest
from pathlib import Path

import openpyxl

sys.path.insert(0, str(Path(__file__).parent))
import import_xlsx as ix  # noqa: E402


def make_workbook(path: Path) -> None:
    wb = openpyxl.Workbook()
    d = wb.active
    d.title = "Diary"
    d.append([None, None, None])
    d.append(["Date", "Day", "My Diary Entry"])
    d.append([dt.datetime(2020, 1, 2), "Thursday", "  Golf with Bob  "])
    d.append([dt.datetime(2020, 1, 3), "Friday", None])
    d.append([dt.datetime(2020, 1, 1), "Wednesday", "New year"])
    d.append([dt.datetime(2020, 1, 2), "Thursday", "Pint later"])
    d.append([dt.datetime(2020, 1, 4), "Saturday", "   "])

    e = wb.create_sheet("Exercise")
    e.append([None, None, "Swimming:"])
    e.append(["Date", "Day", "Distance mtrs"])
    e.append([dt.datetime(2020, 1, 1), "Wednesday", 500])
    e.append([dt.datetime(2020, 1, 2), "Thursday", "=46*25"])
    e.append([dt.datetime(2020, 1, 3), "Friday", None])
    e.append([dt.datetime(2020, 1, 4), "Saturday", 0])
    e.append([dt.datetime(2020, 1, 5), "Sunday", "=500+250"])
    e.append([None, 2020, "=SUM(C3:C7)"])
    e.append([None, "TOTAL", "=SUM(C8:C8)"])

    s = wb.create_sheet("Ste P Sayings")
    s.append(["Ste P sayings:"])
    s.append(["Close the car door"])
    s.append([None])
    s.append(["Is the car in Park mode"])
    wb.save(path)


class ConvertTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.xlsx = Path(cls.tmp.name) / "test.xlsx"
        make_workbook(cls.xlsx)
        cls.data = ix.convert(cls.xlsx)

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def test_header(self):
        self.assertEqual(self.data["format"], "dads-diary")
        self.assertEqual(self.data["version"], 1)

    def test_diary_sorted_trimmed_merged_blank_skipped(self):
        self.assertEqual(
            self.data["diary"],
            [
                {"date": "2020-01-01", "text": "New year"},
                {"date": "2020-01-02", "text": "Golf with Bob / Pint later"},
            ],
        )

    def test_swims(self):
        self.assertEqual(
            self.data["swims"],
            [
                {"date": "2020-01-01", "metres": 500},
                {"date": "2020-01-02", "metres": 1150, "lengths": 46, "pool_metres": 25},
                {"date": "2020-01-05", "metres": 750},
            ],
        )

    def test_sayings(self):
        self.assertEqual(
            [s["text"] for s in self.data["sayings"]],
            ["Close the car door", "Is the car in Park mode"],
        )

    def test_main_writes_json(self):
        out = Path(self.tmp.name) / "out" / "diary-import.json"
        self.assertEqual(ix.main([str(self.xlsx), str(out)]), 0)
        self.assertEqual(json.loads(out.read_text(encoding="utf-8"))["diary"], self.data["diary"])


class DistanceTest(unittest.TestCase):
    def test_values(self):
        self.assertIsNone(ix.parse_distance(None))
        self.assertEqual(ix.parse_distance(650), (650, None, None))
        self.assertEqual(ix.parse_distance(650.0), (650, None, None))
        self.assertEqual(ix.parse_distance("= 40 * 25"), (1000, 40, 25))
        self.assertEqual(ix.parse_distance("=1000-50"), (950, None, None))
        self.assertEqual(ix.parse_distance("800"), (800, None, None))

    def test_rejects_unsafe_or_odd(self):
        for bad in ["=SUM(C1:C2)", "=__import__('os')", "lots", 12.5, "=2**99"]:
            with self.assertRaises(ValueError, msg=bad):
                ix.parse_distance(bad)


if __name__ == "__main__":
    unittest.main()
