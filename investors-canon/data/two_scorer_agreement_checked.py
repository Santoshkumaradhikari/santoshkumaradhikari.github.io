#!/usr/bin/env python3
"""Record 2 input-integrity gate (30 December 2026).
Use before the already registered agreement method, not as a scoring model.
No change to the model, agreement statistics, cap or frozen form.
"""
import csv
import hashlib
import re
import sys
from pathlib import Path
from tempfile import TemporaryDirectory
from two_scorer_agreement import compare, show

ROOT = Path(__file__).resolve().parent
TEMPLATE = ROOT / "two-scorer-form-record-2.csv"
TEMPLATE_HASH = "d621b30d31301cb9aff8910a5e3f55b42a82afa871ca474dec813b65326008e3"
HEADERS = ["bank", "check", "name", "max_points", "points", "cap_applies_yes_no", "reason_and_page"]


def rows(path):
    with Path(path).open(encoding="utf-8-sig", newline="") as fh:
        reader = csv.DictReader(fh)
        if reader.fieldnames != HEADERS:
            raise ValueError(f"{path}: expected the exact Record 2 header")
        for line, row in enumerate(reader, 2):
            if None in row or any(v is None for v in row.values()):
                raise ValueError(f"{path}:{line}: wrong number of columns")
            yield line, {k: v.strip() for k, v in row.items()}


def manifest():
    if hashlib.sha256(TEMPLATE.read_bytes()).hexdigest() != TEMPLATE_HASH:
        raise ValueError("Record 2 blank form fingerprint differs from the frozen template")
    result = {}
    for _, row in rows(TEMPLATE):
        key = row["bank"], row["check"]
        if key in result:
            raise ValueError("Duplicate key in template")
        result[key] = row
    if len(result) != 19 * 17:
        raise ValueError("Record 2 requires 19 banks with 16 checks and a cap line each")
    return result


def read_checked(path, expected):
    points, caps, limits, seen = {}, {}, {}, set()
    for line, row in rows(path):
        bank, check = row["bank"], row["check"]
        key = bank, check
        def fail(reason):
            raise ValueError(f"{path}:{line}: {bank}/{check}: {reason}")
        if key not in expected:
            fail("unknown bank or check")
        if key in seen:
            fail("duplicate row")
        seen.add(key)
        base = expected[key]
        if row["name"] != base["name"] or row["max_points"] != base["max_points"]:
            fail("modified check label or maximum")
        if check == "cap":
            cap = row["cap_applies_yes_no"].lower()
            if cap not in ("yes", "no") or row["points"]:
                fail("write yes or no only; points must be blank on cap row")
            caps[bank] = cap == "yes"
            continue
        if row["cap_applies_yes_no"]:
            fail("cap response belongs on the cap row")
        if not re.fullmatch(r"[0-9]+", row["points"]):
            fail("enter a whole-number score; nonfinite and fractional values are invalid")
        val, maximum = int(row["points"]), int(base["max_points"])
        if not 0 <= val <= maximum:
            fail("score outside the frozen maximum")
        if not row["reason_and_page"]:
            fail("record evidence, reason and page, or explicitly write missing")
        points[key], limits[check] = val, maximum
    if seen != set(expected):
        raise ValueError(f"{path}: {len(set(expected)-seen)} missing frozen rows")
    # Preserve frozen template order, independent of CSV line ordering.
    limits = {check: limits[check] for _, check in expected if check != "cap"}
    if sum(limits.values()) != 100:
        raise ValueError("Check maxima do not total 100")
    return points, caps, limits


def self_test():
    expected = manifest()
    source = [dict(row, points="0", reason_and_page="missing") if row["check"] != "cap"
              else dict(row, cap_applies_yes_no="no") for row in expected.values()]
    with TemporaryDirectory() as temp:
        p = Path(temp) / "invented.csv"
        def write(values):
            with p.open("w", encoding="utf-8", newline="") as fh:
                writer = csv.DictWriter(fh, fieldnames=HEADERS)
                writer.writeheader()
                writer.writerows(values)
        write(source)
        good = read_checked(p, expected)
        assert len(good[0]) == 304 and len(good[1]) == 19
        aa, totals = compare(good, good)
        assert len(aa) == 16 and len(totals) == 19 and all(row[1] == 1 for row in aa)
        invalid = [source[1:], source + [source[16]], source + [source[0]]]
        for key, value in [
            ("bank","UNKNOWN"), ("check","unknown"), ("name","altered"), ("max_points","900"),
            ("points","900"), ("points","1.5"), ("points","nan"), ("points","inf"),
            ("points","-1"), ("reason_and_page",""), ("cap_applies_yes_no","yes")
        ]:
            invalid.append([dict(source[0], **{key:value})] + source[1:])
        invalid.append(source[:16] + [dict(source[16],cap_applies_yes_no="unknown")] + source[17:])
        for case in invalid:
            write(case)
            try:
                read_checked(p, expected)
            except ValueError:
                pass
            else:
                raise AssertionError("Invalid invented form accepted")
    print(f"Record 2 integrity gate: {len(invalid)+1} synthetic cases passed; no actual scorer forms processed")


def main():
    try:
        if sys.argv[1:] == ["--self-test"]:
            self_test()
        elif len(sys.argv) == 3:
            expected = manifest()
            show(*compare(read_checked(sys.argv[1], expected), read_checked(sys.argv[2], expected)))
        else:
            raise SystemExit("Usage: two_scorer_agreement_checked.py first.csv second.csv | --self-test")
    except (ValueError, OSError, csv.Error) as error:
        raise SystemExit(str(error))


if __name__ == "__main__":
    main()
