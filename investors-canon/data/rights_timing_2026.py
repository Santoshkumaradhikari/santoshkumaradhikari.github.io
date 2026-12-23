"""In which months does SEBON approve rights issues? (23 Dec 2026). Reads rights-issues-approved-2075-2083.csv in this folder."""
import csv, os
from collections import Counter
M = "Shrawan Bhadra Ashwin Kartik Mangsir Poush Magh Falgun Chaitra Baisakh Jestha Ashad".split()
R = list(csv.DictReader(x for x in open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "rights-issues-approved-2075-2083.csv")) if x[0] != "#"))
i = lambda r: (int(r["approved_bs"].split("/")[1]) - 4) % 12
c = Counter(i(r) for r in R)
print(len(R), "approvals, fiscal years 2075/76 to 2082/83")
for k, m in enumerate(M): print(f"   {m:<8} {c[k]}")
print("   first half (Shrawan-Poush)", sum(c[k] for k in range(6)), " second half (Magh-Ashad)", sum(c[k] for k in range(6, 12)))
print("   last three months (Baisakh-Ashad)", sum(c[k] for k in (9, 10, 11)), " Falgun-Chaitra", c[7] + c[8])
for y in sorted({r["fiscal_year"] for r in R}):
    a = [i(r) for r in R if r["fiscal_year"] == y]; print(f"   {y}: first half {sum(k < 6 for k in a)}, second half {sum(k >= 6 for k in a)}, last three months {sum(k >= 9 for k in a)}")
