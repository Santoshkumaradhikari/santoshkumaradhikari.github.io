#!/usr/bin/env python3
"""Educational retrospective OLS with Newey-West HAC sensitivity.

Uses the archived quarter-end vintage table. It does not contain all publication
timestamps, CPI or revised-vintage history, so cannot support a real-time
forecast or deflated-credit test. Does not edit any existing archive/protocol.
"""
import csv,math,sys
from pathlib import Path

def fit(x,y,q):
    n=len(x)
    if n!=len(y) or n<5 or not 0<=q<n or any(not math.isfinite(v) for v in x+y):
        raise ValueError("Invalid data or bandwidth")
    mx=sum(x)/n;my=sum(y)/n
    d=[v-mx for v in x];ss=sum(v*v for v in d)
    if ss<=0:raise ValueError("Credit-growth predictor has no variation")
    beta=sum(v*(w-my) for v,w in zip(d,y))/ss
    alpha=my-beta*mx
    u=[w-alpha-beta*v for v,w in zip(x,y)]
    z=[v*w for v,w in zip(d,u)]
    # Bartlett-kernel sandwich variance of demeaned regressor's slope.
    meat=sum(v*v for v in z)+2*sum((1-k/(q+1))*sum(z[t]*z[t-k] for t in range(k,n)) for k in range(1,q+1))
    if meat<-1e-12:raise ValueError("Negative variance")
    se=math.sqrt(max(0,meat)*n/(n-2))/ss
    return alpha,beta,se,(beta-1.96*se,beta+1.96*se)

def read(p):
    with p.open(newline='') as f:r=list(csv.DictReader(f))
    if len(r)<9:raise ValueError("Too few quarters")
    ix=[]
    for a in r:
        yr,mo=map(int,a['month'].split('-'))
        assert mo in (1,4,7,10)
        ix.append(yr*12+mo)
        for k in ('cg','nepse'):
            if not math.isfinite(float(a[k])):raise ValueError(k+' not finite')
        if float(a['nepse'])<=0 or not a['source'].strip():raise ValueError('Invalid level or source')
    if any(b-a!=3 for a,b in zip(ix,ix[1:])):raise ValueError("Duplicate, missing or unsorted quarter")
    return r

def run(p):
    r=read(p)
    print('RETROSPECTIVE EDUCATIONAL ANALYSIS — not a forecast or preregistered research result')
    print('Input:',p.name,'rows:',len(r),'dates:',r[0]['month'],'to',r[-1]['month'])
    print('Predictor: reported nominal year-on-year private credit growth (% points) at observation t.')
    print('Outcome: following one- or four-quarter NEPSE price return (%); cash dividends and costs excluded.')
    print('Publication dates, full point-in-time revisions, CPI and investable benchmark are absent.')
    for h in (1,4):
        x=[float(a['cg']) for a in r[:-h]]
        y=[100*(float(r[i+h]['nepse'])/float(r[i]['nepse'])-1) for i in range(len(x))]
        for q in (0,1,3):
            a,b,se,(lo,hi)=fit(x,y,q)
            print(f'h={h} q={q} n={len(x)} intercept={a:.4f} slope={b:.4f} HAC_SE={se:.4f} approx_95pct=[{lo:.4f},{hi:.4f}]')
    print('Intervals are large-sample normal approximations with small-sample correction; overlap and regime shifts remain.')
    print('Slope is an association, not causation; do not select a horizon/bandwidth by its result.')

def test():
    x=[0.,1.,2.,3.,4.,5.];y=[2+3*v for v in x]
    for q in (0,1,3):
        a,b,se,_=fit(x,y,q);assert abs(a-2)<1e-10 and abs(b-3)<1e-10 and se<1e-10
    x=[1.,2.,3.,4.,5.,6.];y=[3.,2.,5.,4.,7.,6.]
    a,b,se,(lo,hi)=fit(x,y,1);assert math.isfinite(se) and lo<=b<=hi
    try:fit([1.]*6,y,1)
    except ValueError:pass
    else:raise AssertionError('constant input accepted')
    print('HAC exact-line, bandwidth, interval and invalid-input checks passed')

if __name__=='__main__':
    if '--selftest' in sys.argv:test()
    else:run(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name('regime-test-data-2015-2026.csv'))
