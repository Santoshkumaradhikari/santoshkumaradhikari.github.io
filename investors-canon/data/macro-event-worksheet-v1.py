#!/usr/bin/env python3
"""Descriptive episode-window teaching worksheet, not a causal event study.
Quarter anchors are the seven visual marks in Chapter 3; they are not exact
announcement dates. The July 2016 anchor is a peak, not a policy release.
Only the archived index levels are used; input is not modified.
"""
import argparse,csv,math,statistics
from pathlib import Path
MARKS={"2016-07":"paid-up capital episode (peak marker)","2020-07":"pandemic easing","2021-07":"August margin caps (nearby quarter marker)","2022-07":"July policy package","2023-10":"October margin directive","2025-10":"October margin ceiling removal","2026-07":"July qualifying-share LTV directive"}
def load(path):
    with open(path,newline='',encoding='utf-8-sig') as f:
        r=list(csv.DictReader(f))
    months=[x['month'] for x in r]
    assert len(months)==len(set(months)) and months==sorted(months), 'duplicate or unordered months'
    v=[float(x['nepse']) for x in r]
    assert all(math.isfinite(x) and x>0 for x in v)
    return months,v
def calc(months,v,marked=MARKS):
    results=[]
    for m,label in marked.items():
        i=months.index(m)
        vals=[]
        for a,b in [(i-1,i),(i,i+1),(i,i+2)]:
            vals.append(100*(v[b]/v[a]-1) if a>=0 and b<len(v) else None)
        results.append((m,label,*vals))
    comparison=[100*(v[i+1]/v[i]-1) for i in range(len(v)-1) if months[i] not in marked]
    return results,comparison
def fmt(x): return 'unavailable' if x is None else f'{x:+.2f}%'
def main():
    p=argparse.ArgumentParser()
    p.add_argument('file',nargs='?',default=str(Path(__file__).with_name('regime-test-data-2015-2026.csv')))
    p.add_argument('--selftest',action='store_true')
    a=p.parse_args()
    if a.selftest:
        r,c=calc(['a','b','c','d'],[100,110,99,108.9],{'b':'test','d':'end'})
        assert math.isclose(r[0][2],10) and math.isclose(r[0][3],-10)
        assert math.isclose(r[0][4],-1) and r[1][3:] == (None,None)
        assert len(c)==2
        print('Deterministic window and boundary tests pass.');return
    m,v=load(a.file);r,c=calc(m,v)
    print('DESCRIPTIVE QUARTER-ANCHOR WORKSHEET — price returns only; no causal or predictive conclusion')
    print('marker, label, prior-to-marker, next-quarter, next-two-quarters')
    for month,label,pre,one,two in r: print(f'{month} | {label} | {fmt(pre)} | {fmt(one)} | {fmt(two)}')
    chosen=[x[3] for x in r if x[3] is not None]
    print(f'Available marked one-quarter windows: {len(chosen)}; median {fmt(statistics.median(chosen))}; positive {sum(x>0 for x in chosen)}')
    print(f'Other available anchor windows: {len(c)}; median {fmt(statistics.median(c))}; positive {sum(x>0 for x in c)}')
    print('Other windows are not matched untreated controls; the chosen marks are retrospective.')
    print('No daily adjusted prices, exact decision-time benchmark, announcement surprise, spread, fills, dividends or costs.')
    print('Missing forward windows remain unavailable; no extrapolation.')
if __name__=='__main__':main()
