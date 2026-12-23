"""How many NEPSE companies are above the level of the 2016 and 2021 peaks? (23 Dec 2026, second version: merged and stopped companies added)
Compounds the daily percentage changes of each company from the day after the peak; days beyond the daily limit (rights, bonus, errors) left out. No cash dividends.
Companies that still trade are measured to December 2026. Companies that merged or stopped trading are measured to their last trading day.
Companies with no price file at all are still missing; for 2016 that includes many small lenders that merged in 2016-2018.
Usage: python3 recovery_from_peaks_2026.py <path to nepse-data/data/company-wise>
"""
import csv, glob, os, re, sys, statistics as st
S = sys.argv[1] if len(sys.argv) > 1 else "nepse-data/data/company-wise"
for a in ("2016-07-27", "2021-08-18"):
    live, gone = [], []
    for p in glob.glob(S + "/*.csv"):
        s = os.path.basename(p)[:-4]
        if re.search(r"\d", s) or s.endswith("PO") or (s.endswith("P") and os.path.exists(f"{S}/{s[:-1]}.csv")): continue
        R = sorted(csv.DictReader(open(p, encoding="utf-8")), key=lambda r: r["published_date"])
        if not R or R[0]["published_date"] > a or R[-1]["published_date"] < a or st.median(float(r["close"] or 0) for r in R) < 30: continue
        g = 1.0
        for r in R:
            try: c = float(r["per_change"])
            except (TypeError, ValueError): continue
            if r["published_date"] > a and abs(c) <= (15.5 if r["published_date"] >= "2026-04-20" else 10.5): g *= 1 + c / 100
        (live if R[-1]["published_date"] >= "2026-11-01" else gone).append((g - 1, s, R[-1]["published_date"]))
    print("peak of", a)
    for n, v in (("still trading", live), ("merged or stopped", gone), ("all", live + gone)):
        x = [q[0] for q in v]; print(f"   {n:<18} {len(x):>3} companies, higher {sum(q > 0 for q in x):>3}, middle {100*st.median(x):+.0f}%, down more than half {sum(q < -.5 for q in x)}")
    print("   merged or stopped:", ", ".join(f"{s} {100*g:+.0f}% ({d})" for g, s, d in sorted(gone)))
