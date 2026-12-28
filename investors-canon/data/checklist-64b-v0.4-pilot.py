"""Run python3 checklist-64b-v0.4-pilot.py bank-score-test-2021.csv
Historical descriptive replication only. Inputs are the published rounded CSV.
"""
import csv, sys, hashlib
from pathlib import Path
from statistics import mean, median
from decimal import Decimal as D
from io import StringIO

def pilot(path):
    source = Path(path).read_text(encoding="utf-8-sig").replace("\r\n","\n")
    print("Input SHA256 (LF)", hashlib.sha256(source.encode()).hexdigest())
    reader = csv.DictReader(StringIO(source))
    rows = [(r["Bank"],D(r["P/E on 19 Aug 2021"]),D(r["Return 19 Aug 2021 to end-2022 %"])) for r in reader]
    if len(rows)!=24 or len(set(b for b,p,r in rows))!=24 or any(not b or not p.is_finite() or p<=0 or not r.is_finite() for b,p,r in rows):
        raise ValueError("Expected 24 unique banks with complete observations")
    m=median(p for b,p,r in rows)
    print("Median P/E",m)
    print("End-2022 change (%) | count | mean | median | ending down at least 30%")
    for label,group in [("Below", [t for t in rows if t[1]<m]),("At or above",[t for t in rows if t[1]>=m]),("All", rows)]:
        values=[r for b,p,r in group]
        print(label,len(values),round(mean(values),2),median(values),sum(r<=-30 for r in values))
        print(" ".join(sorted(b for b,p,r in group)))
    print("One selected peak date. Endpoint losses are not maximum drawdowns or verified net total returns.")
    print("No bank clears or fails the full checklist in this exercise. No causal inference.")
if __name__=="__main__":
    pilot(sys.argv[1])
