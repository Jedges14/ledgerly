import unittest
from datetime import date
from decimal import Decimal

import metrics


class VendorTest(unittest.TestCase):
    def test_normalizes_case_punctuation_and_spacing(self):
        self.assertEqual(metrics.normalize_vendor(" Book Ta.K (Taman  Daya) Sdn. Bhd. "),
                         "BOOK TA K TAMAN DAYA SDN BHD")

    def test_fuzzy_match_tolerates_small_ocr_differences(self):
        self.assertTrue(metrics.vendor_match("BOOK TA K (TAMAN DAYA) SDN BHD", "BOOK TA .K (TAMAN DAYA) SDN BHD"))
        self.assertTrue(metrics.vendor_match("UNIHAKKA INTERNATIONAL SDN BHD", "UNIHAKKA INTERNATIONAL SDN. BHD."))

    def test_different_vendor_does_not_match(self):
        self.assertFalse(metrics.vendor_match("STARBUCKS", "BOOK TA .K (TAMAN DAYA) SDN BHD"))
        self.assertFalse(metrics.vendor_match(None, "X"))
        self.assertFalse(metrics.vendor_match("", ""))


class DateTest(unittest.TestCase):
    def test_parses_sroie_formats(self):
        cases = {
            "25/12/2018": date(2018, 12, 25),
            "25-12-18": date(2018, 12, 25),
            "25.12.2018": date(2018, 12, 25),
            "2018-12-25": date(2018, 12, 25),
            "25 DEC 2018": date(2018, 12, 25),
            "25-Dec-18": date(2018, 12, 25),
            "25DEC2018": date(2018, 12, 25),
        }
        for text, expected in cases.items():
            with self.subTest(text=text):
                self.assertEqual(metrics.parse_date(text), expected)

    def test_rejects_garbage_and_impossible_dates(self):
        for text in [None, "", "yesterday", "31/02/2018", "2018-13-01"]:
            with self.subTest(text=text):
                self.assertIsNone(metrics.parse_date(text))

    def test_match_compares_calendar_dates(self):
        self.assertTrue(metrics.date_match("2018-12-25", "25/12/2018"))
        self.assertFalse(metrics.date_match("2018-12-24", "25/12/2018"))
        self.assertFalse(metrics.date_match(None, "25/12/2018"))


class TotalTest(unittest.TestCase):
    def test_parses_amounts(self):
        self.assertEqual(metrics.parse_amount("RM 1,234.5"), Decimal("1234.50"))
        self.assertEqual(metrics.parse_amount("9.00"), Decimal("9.00"))
        self.assertIsNone(metrics.parse_amount("n/a"))
        self.assertIsNone(metrics.parse_amount(None))

    def test_exact_match_after_normalization(self):
        self.assertTrue(metrics.total_match("9.00", "9.00"))
        self.assertTrue(metrics.total_match("9", "9.00"))
        self.assertFalse(metrics.total_match("9.01", "9.00"))
        self.assertFalse(metrics.total_match(None, "9.00"))


class AggregateTest(unittest.TestCase):
    def test_percentile_nearest_rank(self):
        values = [10, 20, 30, 40, 50, 60, 70, 80, 90, 100]
        self.assertEqual(metrics.percentile(values, 50), 50)
        self.assertEqual(metrics.percentile(values, 95), 100)
        self.assertEqual(metrics.percentile([7], 95), 7)
        self.assertIsNone(metrics.percentile([], 50))

    def test_failed_extraction_scores_zero(self):
        self.assertEqual(metrics.score(None, {"company": "X", "date": "01/01/2018", "total": "1.00"}),
                         {"vendor": False, "vendor_similarity": 0.0, "date": False, "total": False})

    def test_summarize(self):
        expected = {"company": "SHOP A", "date": "01/01/2018", "total": "5.00"}
        good = {"vendor": "Shop A", "date": "2018-01-01", "total": "5.00"}
        rows = [
            {"scores": metrics.score(good, expected), "status": "EXTRACTED", "latency_ms": 100, "wall_ms": 600},
            {"scores": metrics.score({**good, "total": "6.00"}, expected), "status": "EXTRACTED",
             "latency_ms": 300, "wall_ms": 900},
            {"scores": metrics.score(None, expected), "status": "FAILED", "latency_ms": 200, "wall_ms": 700},
            {"scores": metrics.score(good, expected), "status": "EXTRACTED", "latency_ms": 400, "wall_ms": 1000},
        ]
        summary = metrics.summarize(rows)
        self.assertEqual(summary["n"], 4)
        self.assertEqual(summary["failed"], 1)
        self.assertEqual(summary["accuracy_pct"], {"vendor": 75.0, "date": 75.0, "total": 50.0, "all_three": 50.0})
        self.assertEqual(summary["model_latency_ms"], {"p50": 200, "p95": 400})


if __name__ == "__main__":
    unittest.main()
