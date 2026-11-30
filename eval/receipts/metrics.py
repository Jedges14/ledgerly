"""Field-level scoring for receipt extraction against SROIE key annotations (stdlib only)."""

from __future__ import annotations

import math
import re
from datetime import date, datetime
from decimal import Decimal, InvalidOperation
from difflib import SequenceMatcher

VENDOR_THRESHOLD = 0.9

_MONTHS = {m: i for i, m in enumerate(
    ["JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"], start=1)}


def normalize_vendor(name: str | None) -> str:
    """Uppercase, drop punctuation, collapse whitespace: 'Book Ta.K (Taman Daya) Sdn. Bhd.' -> 'BOOK TA K TAMAN DAYA SDN BHD'."""
    if not name:
        return ""
    cleaned = re.sub(r"[^0-9A-Z]+", " ", name.upper())
    return " ".join(cleaned.split())


def vendor_similarity(predicted: str | None, expected: str | None) -> float:
    a, b = normalize_vendor(predicted), normalize_vendor(expected)
    if not a or not b:
        return 0.0
    return SequenceMatcher(None, a, b).ratio()


def vendor_match(predicted: str | None, expected: str | None) -> bool:
    return vendor_similarity(predicted, expected) >= VENDOR_THRESHOLD


def parse_date(value: str | None) -> date | None:
    """Parses the formats that appear in SROIE keys (day-first) and ISO dates from the API."""
    if not value:
        return None
    text = value.strip().upper()
    # ISO first (the API always returns YYYY-MM-DD).
    m = re.fullmatch(r"(\d{4})-(\d{1,2})-(\d{1,2})", text)
    if m:
        return _safe_date(int(m[1]), int(m[2]), int(m[3]))
    # Day-first numeric: 25/12/2018, 25-12-18, 25.12.2018
    m = re.fullmatch(r"(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2}|\d{4})", text)
    if m:
        year = int(m[3])
        if year < 100:
            year += 2000
        return _safe_date(year, int(m[2]), int(m[1]))
    # 25 DEC 2018, 25-DEC-18, 25DEC2018
    m = re.fullmatch(r"(\d{1,2})[\s\-/]*([A-Z]{3})[A-Z]*[\s\-/,]*(\d{2}|\d{4})", text)
    if m and m[2] in _MONTHS:
        year = int(m[3])
        if year < 100:
            year += 2000
        return _safe_date(year, _MONTHS[m[2]], int(m[1]))
    return None


def _safe_date(year: int, month: int, day: int) -> date | None:
    try:
        return date(year, month, day)
    except ValueError:
        return None


def date_match(predicted: str | None, expected: str | None) -> bool:
    p, e = parse_date(predicted), parse_date(expected)
    return p is not None and p == e


def parse_amount(value: str | None) -> Decimal | None:
    if value is None:
        return None
    cleaned = re.sub(r"[^0-9.]", "", str(value).replace(",", ""))
    if not cleaned:
        return None
    try:
        return Decimal(cleaned).quantize(Decimal("0.01"))
    except InvalidOperation:
        return None


def total_match(predicted: str | None, expected: str | None) -> bool:
    p, e = parse_amount(predicted), parse_amount(expected)
    return p is not None and p == e


def percentile(values: list[float], pct: float) -> float | None:
    """Nearest-rank percentile (pct in 0..100)."""
    if not values:
        return None
    ordered = sorted(values)
    rank = max(1, math.ceil(pct / 100 * len(ordered)))
    return ordered[rank - 1]


def score(predicted: dict | None, expected: dict) -> dict:
    """Scores one receipt. `predicted` is the API's `extracted` object (None when extraction FAILED)."""
    predicted = predicted or {}
    return {
        "vendor": vendor_match(predicted.get("vendor"), expected.get("company")),
        "vendor_similarity": round(vendor_similarity(predicted.get("vendor"), expected.get("company")), 3),
        "date": date_match(predicted.get("date"), expected.get("date")),
        "total": total_match(predicted.get("total"), expected.get("total")),
    }


def summarize(rows: list[dict]) -> dict:
    """Aggregates per-receipt rows: {'scores': {...}, 'status': str, 'latency_ms': int|None, 'wall_ms': int}."""
    n = len(rows)
    if n == 0:
        return {"n": 0}

    def rate(field: str) -> float:
        return round(100 * sum(1 for r in rows if r["scores"][field]) / n, 1)

    model_latencies = [r["latency_ms"] for r in rows if r.get("latency_ms") is not None]
    wall = [r["wall_ms"] for r in rows if r.get("wall_ms") is not None]
    return {
        "n": n,
        "extracted": sum(1 for r in rows if r["status"] == "EXTRACTED"),
        "failed": sum(1 for r in rows if r["status"] == "FAILED"),
        "accuracy_pct": {
            "vendor": rate("vendor"),
            "date": rate("date"),
            "total": rate("total"),
            "all_three": round(100 * sum(1 for r in rows if all(r["scores"][f] for f in ("vendor", "date", "total"))) / n, 1),
        },
        "model_latency_ms": {"p50": percentile(model_latencies, 50), "p95": percentile(model_latencies, 95)},
        "end_to_end_ms": {"p50": percentile(wall, 50), "p95": percentile(wall, 95)},
    }


def now_iso() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")
