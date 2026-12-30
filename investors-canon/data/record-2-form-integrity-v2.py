#!/usr/bin/env python3
"""Supplementary pre-comparison review gate; original Record 2 protocol unchanged.

Runs on independently locked forms only in the custodian's possession. Reports
aggregate issue categories (not bank names, scores or outcomes). This is a
data-quality check, not a score calculation, evidence certification or model.
"""
import collections
import csv
import hashlib
import sys
from pathlib import Path
from tempfile import TemporaryDirectory
from two_scorer_agreement_checked import HEADERS, manifest, read_checked, rows

ROOT = Path(__file__).resolve().parent
SPEC = ROOT / "canon-score-spec-v1.6.0.json"
SPEC_HASH = "19e436a3ef611df8dcbf0fee45b053290d6cfa080f50c00bbdbc5d4019dccb9e"
# Published 1.6.0 Class A bands, including possible 1-point earnings deduction.
# Unlisted results may warrant review of a documented adjustment; do not rewrite
# any original points or infer the facts from this list.
BANDS = {
    "roe": {8,6,4,1}, "capital": {7,5,3,0},
    "earnings": {5,4,3,2,1,0}, "promoter": {6,4,2,0},
    "audit": {5,4,3,2,1,0}, "board": {4,3,2,1,0},
    "turnover": {5,3,1,0}, "float": {5,3,1,0}, "pe": {8,6,3,1,0},
    "pb": {7,5,3,1,0}, "moat": {8,5,2,0},
    "concentration": {7,4,2,0}, "growth": {8,5,2},
    "eps": {7,4,2,0}, "div_record": {6,4,2,0}, "div_source": {4,2,0},
}
# The frozen missing-data rule is a ceiling, not entitlement to a score.
# Explicit exceptions: promoter <=4, capital <=5; for a missing PE or PB use
# the stated in-line rows from Chapter 64, subject to evidence review.
MISSING_CEILING = {
    "roe":4, "capital":5, "earnings":2, "promoter":4, "audit":2,
    "board":2, "turnover":1, "float":1, "pe":6, "pb":5, "moat":2,
    "concentration":2, "growth":5, "eps":2, "div_record":2, "div_source":2,
}

def check_spec():
    if hashlib.sha256(SPEC.read_bytes()).hexdigest() != SPEC_HASH:
        raise ValueError("Public v1.6.0 specification fingerprint differs")
    expected = manifest()
    labels = {check for _, check in expected if check != "cap"}
    if labels != set(BANDS) or labels != set(MISSING_CEILING):
        raise ValueError("Published template/check mapping differs")
    return expected

def quality(path, expected):
    # Validate exact template, maxima, whole numbers, reasons and cap syntax.
    # Do not repeat detailed error messages: they can contain private inputs.
    try:
        points, caps, _ = read_checked(path, expected)
    except (ValueError, OSError, csv.Error):
        return collections.Counter({"schema_or_coverage":1})
    issues = collections.Counter()
    for _, row in rows(path):
        check = row["check"]
        if check == "cap":
            continue
        val = points[row["bank"], check]
        if val not in BANDS[check]:
            issues["out_of_band_review"] += 1
        # Only a literal missing field is mechanically classified; a narrative
        # explanation needs human review. Do not invent a different missing rule.
        if row["reason_and_page"].strip().casefold() == "missing":
            if val > MISSING_CEILING[check]:
                issues["missing_ceiling_review"] += 1
    for bank, cap in caps.items():
        def p(check):
            return points[bank, check]
        # Only contradictions inferable from the declared points. Other severe
        # factors require evidence, and a yes cap can have other lawful reasons.
        implied = (p("capital") == 0 or p("promoter") == 0 or p("audit") <= 1
                   or p("promoter") + p("audit") + p("board") < 5)
        if implied and not cap:
            issues["cap_consistency_review"] += 1
    return issues

def self_test():
    expected = check_spec()
    invented = [dict(row, points=str(max(BANDS[row["check"]])), reason_and_page="invented citation")
                if row["check"] != "cap" else dict(row, cap_applies_yes_no="no")
                for row in expected.values()]
    with TemporaryDirectory() as temp:
        file = Path(temp) / "invented.csv"
        def write(data):
            with file.open("w", encoding="utf-8", newline="") as fh:
                writer=csv.DictWriter(fh, fieldnames=HEADERS);writer.writeheader();writer.writerows(data)
        def setrow(index, **kw):
            return [dict(row, **kw) if i == index else row for i,row in enumerate(invented)]
        def index(check):
            return next(i for i,r in enumerate(invented) if r["check"]==check)
        tests=[
            (invented,{}),
            (invented[1:],{"schema_or_coverage":1}),
            (invented+[invented[index("cap")]],{"schema_or_coverage":1}),
            (setrow(index("roe"),points="3"),{"out_of_band_review":1}),
            (setrow(index("capital"),points="2"),{"out_of_band_review":1}),
            (setrow(index("growth"),points="0"),{"out_of_band_review":1}),
            (setrow(index("roe"),points="8",reason_and_page="missing"),{"missing_ceiling_review":1}),
            (setrow(index("roe"),points="4",reason_and_page="missing"),{}),
            (setrow(index("capital"),points="0"),{"cap_consistency_review":1}),
            (setrow(index("promoter"),points="0"),{"cap_consistency_review":1}),
            (setrow(index("audit"),points="1"),{"cap_consistency_review":1}),
            (setrow(index("cap"),cap_applies_yes_no="yes"),{}),
            (setrow(index("roe"),points="NaN"),{"schema_or_coverage":1}),
            (setrow(index("roe"),reason_and_page=""),{"schema_or_coverage":1}),
            (setrow(index("earnings"),points="4"),{}),
            (setrow(index("promoter"),points="4",reason_and_page="missing"),{}),
            (setrow(index("pe"),points="6",reason_and_page="missing"),{}),
            (setrow(index("pb"),points="7",reason_and_page="missing"),{"missing_ceiling_review":1}),
        ]
        for data, wanted in tests:
            write(data)
            observed=quality(file,expected)
            assert dict(observed)==wanted,(dict(observed),wanted)
    print(f"Record 2 supplementary form-integrity check: {len(tests)} invented-form tests passed; no real scorer forms accessed.")

def main():
    if sys.argv[1:] == ["--self-test"]:
        self_test();return 0
    if len(sys.argv) != 2:
        print("Usage: record-2-form-integrity-v2.py --self-test | locked-form.csv");return 2
    try:
        results=quality(Path(sys.argv[1]),check_spec())
    except (ValueError,OSError,csv.Error):
        print("Template/specification or file integrity issue; custodian review required.");return 2
    if results:
        print("Custodian review required (aggregate issue counts):")
        for name,count in sorted(results.items()):
            print(f"{name}: {count}")
        return 1
    print("Structural check passed; actual source, rule and cap reasons still require independent review.")
    return 0

if __name__ == "__main__":
    sys.exit(main())
