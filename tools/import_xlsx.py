#!/usr/bin/env python3
"""Convert Dad's Diary.xlsx into the app's import file (diary-import.json).

Usage:
    python3 tools/import_xlsx.py path/to/Diary.xlsx private/diary-import.json

The output holds personal diary text. It is git-ignored: never commit it.
Copy it to the phone and use "Load diary file" in the app.

What it does:
  * Diary sheet: Date / Day / Entry rows from row 3. Blank entries are skipped.
    Rows that share a date are merged into one entry, joined with " / ".
  * Exercise sheet: Date / Day / Distance rows. Distances written as a formula
    like "=46*25" are worked out (and 46 is kept as lengths of a 25 m pool).
    Zero distances and the yearly SUM rows are skipped.
  * "Ste P Sayings" sheet: every non-empty cell in column A after the heading.
"""

from __future__ import annotations

import argparse
import ast
import datetime as dt
import json
import operator
import re
import sys
from collections import OrderedDict, defaultdict
from pathlib import Path

import openpyxl

FORMAT = "dads-diary"
VERSION = 1

DIARY_SHEET = "Diary"
EXERCISE_SHEET = "Exercise"
SAYINGS_SHEET = "Ste P Sayings"

_OPS = {ast.Add: operator.add, ast.Sub: operator.sub, ast.Mult: operator.mul}
_LENGTHS = re.compile(r"=\s*(\d+)\s*\*\s*(\d+)\s*")


def _eval_arithmetic(expr: str) -> int:
    """Safely evaluate a whole-number formula using only + - * (no cell references)."""

    def ev(node: ast.AST) -> int:
        if isinstance(node, ast.Expression):
            return ev(node.body)
        if isinstance(node, ast.Constant) and isinstance(node.value, int):
            return node.value
        if isinstance(node, ast.BinOp) and type(node.op) in _OPS:
            return _OPS[type(node.op)](ev(node.left), ev(node.right))
        raise ValueError(f"unsupported formula: {expr!r}")

    try:
        tree = ast.parse(expr, mode="eval")
    except SyntaxError:
        raise ValueError(f"unsupported formula: {expr!r}") from None
    return ev(tree)


def parse_distance(value) -> tuple[int, int | None, int | None] | None:
    """Return (metres, lengths, pool_metres) for a distance cell, or None if empty."""
    if value is None or value == "":
        return None
    if isinstance(value, bool):
        raise ValueError(f"unexpected distance: {value!r}")
    if isinstance(value, (int, float)):
        if value != int(value):
            raise ValueError(f"distance isn't a whole number: {value!r}")
        return int(value), None, None
    text = str(value).strip()
    m = _LENGTHS.fullmatch(text)
    if m:
        lengths, pool = int(m[1]), int(m[2])
        return lengths * pool, lengths, pool
    if text.startswith("="):
        return _eval_arithmetic(text[1:]), None, None
    if text.isdigit():
        return int(text), None, None
    raise ValueError(f"can't read distance: {value!r}")


def _iso(value) -> str | None:
    if isinstance(value, dt.datetime):
        return value.date().isoformat()
    if isinstance(value, dt.date):
        return value.isoformat()
    return None


def read_diary(ws) -> list[dict]:
    by_date: "OrderedDict[str, list[str]]" = OrderedDict()
    for row in ws.iter_rows(min_row=3, max_col=3, values_only=True):
        date = _iso(row[0])
        text = row[2]
        if date is None or text is None:
            continue
        text = str(text).strip()
        if text:
            by_date.setdefault(date, []).append(text)
    return [{"date": d, "text": " / ".join(parts)} for d, parts in sorted(by_date.items())]


def read_swims(ws) -> list[dict]:
    swims = []
    for row in ws.iter_rows(min_row=3, max_col=3, values_only=True):
        date = _iso(row[0])
        if date is None:  # headings and the yearly SUM/TOTAL rows have no date
            continue
        try:
            parsed = parse_distance(row[2])
        except ValueError as e:
            raise ValueError(f"Exercise sheet, {date}: {e}") from None
        if parsed is None or parsed[0] <= 0:
            continue
        metres, lengths, pool = parsed
        swim = {"date": date, "metres": metres}
        if lengths is not None:
            swim["lengths"] = lengths
            swim["pool_metres"] = pool
        swims.append(swim)
    swims.sort(key=lambda s: s["date"])
    return swims


def read_sayings(ws) -> list[dict]:
    out = []
    for row in ws.iter_rows(min_row=2, max_col=1, values_only=True):
        if row[0] is not None and str(row[0]).strip():
            out.append({"text": str(row[0]).strip()})
    return out


def convert(xlsx_path: Path) -> dict:
    wb = openpyxl.load_workbook(xlsx_path)  # formulas as text: cached values may be missing
    missing = [s for s in (DIARY_SHEET, EXERCISE_SHEET) if s not in wb.sheetnames]
    if missing:
        raise ValueError(f"spreadsheet has no sheet named {', '.join(missing)}")
    return {
        "format": FORMAT,
        "version": VERSION,
        "exported_at": dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat(),
        "diary": read_diary(wb[DIARY_SHEET]),
        "swims": read_swims(wb[EXERCISE_SHEET]),
        "sayings": read_sayings(wb[SAYINGS_SHEET]) if SAYINGS_SHEET in wb.sheetnames else [],
    }


def summary(data: dict) -> str:
    per_year: dict[str, int] = defaultdict(int)
    for s in data["swims"]:
        per_year[s["date"][:4]] += s["metres"]
    lines = [
        f"Diary entries: {len(data['diary'])}"
        + (f" ({data['diary'][0]['date']} to {data['diary'][-1]['date']})" if data["diary"] else ""),
        f"Swims: {len(data['swims'])}, {sum(per_year.values()):,} m in total",
    ]
    lines += [f"  {year}: {metres:,} m" for year, metres in sorted(per_year.items())]
    lines.append(f"Sayings: {len(data['sayings'])}")
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("xlsx", type=Path)
    ap.add_argument("out", type=Path)
    args = ap.parse_args(argv)
    try:
        data = convert(args.xlsx)
    except ValueError as e:
        print(f"error: {e}", file=sys.stderr)
        return 1
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(data, ensure_ascii=False, indent=1), encoding="utf-8")
    print(summary(data))
    print(f"Wrote {args.out}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
