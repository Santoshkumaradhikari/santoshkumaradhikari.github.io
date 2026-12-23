"""How many NEPSE companies are above the level of the 2016 and 2021 peaks? (23 Dec 2026)
Compounds the daily percentage changes of each company from the day after the peak; days beyond the daily limit (rights, bonus, errors) left out.
No cash dividends. Only companies that traded on the peak day and still trade in Nov-Dec 2026, so merged and dead companies are missing and the picture is kinder than reality.
Usage: python3 recovery_from_peaks_2026.py <path to nepse-data/data/company-wise>
"""
import csv,glob,os,re,sys,statistics as st
S=sys.argv[1] if len(sys.argv)>1 else "nepse-data/data/company-wise"
for a,lab in (("2016-07-27","peak 2016"),("2021-08-18","peak 2021")):
    v=[]
    for p in glob.glob(S+"/*.csv"):
        s=os.path.basename(p)[:-4]
        if re.search(r"\d",s) or s.endswith("PO") or (s.endswith("P") and os.path.exists(f"{S}/{s[:-1]}.csv")): continue
        R=[r for r in csv.DictReader(open(p,encoding="utf-8"))]; R.sort(key=lambda r:r["published_date"])
        if not R or R[0]["published_date"]>a or R[-1]["published_date"]<"2026-11-01": continue
        g=1.0
        for r in R:
            d=r["published_date"]
            try:c=float(r["per_change"])
            except: continue
            if d>a and abs(c)<=(15.5 if d>="2026-04-20" else 10.5): g*=1+c/100
        if st.median(float(r["close"] or 0) for r in R)<30: continue
        v.append(g-1)
    v.sort(); n=len(v); print(lab,n,"median %.0f%%"%(100*st.median(v)),"above",sum(x>0 for x in v),"still down over half",sum(x<-.5 for x in v), "q1 %.0f q3 %.0f"%(100*v[n//4],100*v[3*n//4]))
