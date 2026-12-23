#!/usr/bin/env python3
"""Reporting-only diagnostics; no alteration of frozen scores."""
import csv,json,sys
from record_2_challengers import models,rank,CAP
from pathlib import Path
WEIGHTS=(75,60,50,40,25)
KEYS=tuple(k for w in (*WEIGHTS,'equal') for k in (f'{w}_raw',f'{w}_capped'))
def factor(s,i):
    if s['excluded']: return dict.fromkeys(KEYS)
    m=models(s,i)
    v={str(w): round(w*s['bq']/75+(100-w)*s['sa']/25,6) for w in WEIGHTS}
    v['equal']=m['checks_equal']
    return {f'{k}_{kind}': min(x,CAP) if kind=='capped' and s['capReasons'] else x
            for k,x in v.items() for kind in ('raw','capped')}
def build(f):
    a={b:factor(s,f['inputs'][b]) for b,s in f['scores'].items()}
    ranks={k:rank({b:v[k] for b,v in a.items()}) for k in KEYS}
    return [dict(bank=b,**v,**{'rank_'+k:ranks[k].get(b) for k in KEYS}) for b,v in sorted(a.items())]
def test():
    p=[dict(key='promoter',pts=2,max=6)]+[dict(key=str(n),pts=2,max=4) for n in range(15)]
    s=dict(raw=90,total=54,bq=70,sa=20,dims=dict(gov=10),parts=p,capReasons=['test flag'],excluded=False)
    x=factor(s,{})
    assert x['75_raw']==90 and x['50_raw']==86.666667
    assert x['75_capped']==x['50_capped']==54
    s['capReasons']=[]; s['total']=90
    x=factor(s,{})
    assert all(x[f'{k}_raw']==x[f'{k}_capped'] for k in (*WEIGHTS,'equal'))
    assert all(v is None for v in factor(dict(excluded=True),{}).values())
    assert rank({'A':9,'B':9,'C':None})=={'A':1.5,'B':1.5}
    print('Factorial alternatives: synthetic tests passed; no investment outcome tested')
if __name__=='__main__':
    if sys.argv[1:]==['--self-test']: test(); sys.exit()
    if len(sys.argv)!=3: sys.exit('Usage: record_2_factorial.py FROZEN_RECORD OUTPUT.csv')
    f=json.loads(Path(sys.argv[1]).read_text())
    if f.get('dry_run') or f.get('record')!=2 or f.get('freeze_date')!='2027-01-15':
        sys.exit('Refusing non-frozen Record 2')
    rows=build(f)
    with open(sys.argv[2],'x',encoding='utf-8',newline='') as fh:
        w=csv.DictWriter(fh,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
