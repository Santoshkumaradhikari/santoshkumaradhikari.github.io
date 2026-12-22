# Reproduction and sensitivity checks for Chapter 0.1, Table 0.1.1.
# Run: python3 liquidity_correlation_check.py
import csv, math, random
from pathlib import Path
r=sorted(csv.DictReader(Path(__file__).with_name('regime-test-data-2015-2026.csv').open()),key=lambda x:x['month'])
n=len(r)
cg=[float(x['cg']) for x in r]; dg=[float(x['dg']) for x in r]; ib=[float(x['ib']) for x in r]; nx=[float(x['nepse']) for x in r]
def corr(x,y,keep=None):
    p=[(a,b) for i,(a,b) in enumerate(zip(x,y)) if a is not None and b is not None and (keep is None or keep[i])]
    mx=sum(a for a,_ in p)/len(p); my=sum(b for _,b in p)/len(p)
    sxy=sum((a-mx)*(b-my) for a,b in p); sx=math.sqrt(sum((a-mx)**2 for a,_ in p)); sy=math.sqrt(sum((b-my)**2 for _,b in p))
    return sxy/sx/sy
lag=lambda a,k:[None]*k+a[:len(a)-k] if k else a
def series(nx):
    ch12=[None]*4+[nx[i]/nx[i-4]-1 for i in range(4,n)]
    f12=[nx[i+4]/nx[i]-1 for i in range(n-4)]+[None]*4
    f6=[nx[i+2]/nx[i]-1 for i in range(n-2)]+[None]*2
    return {'ch12':ch12,'fwd12':f12,'fwd6':f6}
dcg=[None]*4+[cg[i]-cg[i-4] for i in range(4,n)]
X={'cg':cg,'dg':dg,'ib':ib,'dcg':dcg}
def allc(nx):
    Y=series(nx); out={}
    for a,x in X.items():
        for L in range(5):
            for b,y in Y.items(): out[(a,L,b)]=corr(lag(x,L),y)
    return out
obs=allc(nx)
table=[('dcg',0,'ch12'),('dg',1,'ch12'),('ib',2,'ch12'),('ib',0,'fwd6'),('cg',0,'ch12'),('cg',0,'fwd12')]
# Null: rebuild NEPSE from its own quarterly returns in shuffled blocks of 4 quarters (keeps
# within-year momentum, breaks the link with the NRB series). Compare each table entry and the
# best of all 60 combinations tried.
ret=[nx[i]/nx[i-1] for i in range(1,n)]
random.seed(1); B=4000; cnt={k:0 for k in table}; cnt_max=0
best_obs=max(abs(v) for v in obs.values())
for _ in range(B):
    blocks=[ret[i:i+4] for i in range(0,len(ret),4)]; random.shuffle(blocks)
    rr=[x for b in blocks for x in b]; s=[nx[0]]
    for q in rr: s.append(s[-1]*q)
    c=allc(s)
    for k in table:
        if abs(c[k])>=abs(obs[k]): cnt[k]+=1
    if max(abs(v) for v in c.values())>=best_obs: cnt_max+=1
for k in table: print(k, round(obs[k],3), 'shuffle_exceedance_frequency=%.3f'%(cnt[k]/B))
print('combinations searched', len(obs), 'maximum absolute correlation', round(best_obs,3), 'frequency max >= observed=%.3f'%(cnt_max/B))
print('Interpretation: Monte Carlo frequencies under this chosen block-shuffle scheme; not conventional p-values or out-of-sample validation.')

# Effect of the correction of 23 December 2026: April 2018 and October 2024 credit and deposit
# growth were estimates between neighbouring quarters; they are now the figures NRB published.
old=dict(cg=list(cg),dg=list(dg)); pos={row['month']:i for i,row in enumerate(r)}
for m,c0,d0 in (('2018-04',19.9,16.5),('2024-10',6.4,11.5)): old['cg'][pos[m]]=c0; old['dg'][pos[m]]=d0
old['dcg']=[None]*4+[old['cg'][i]-old['cg'][i-4] for i in range(4,n)]
Y=series(nx)
for a,L,b in table:
    if a in old: print('with_the_old_estimates',a,L,b,round(corr(lag(old[a],L),Y[b]),3),'now',round(obs[(a,L,b)],3))

# The source note says the published interbank series changes to a BFI population in Oct 2023.
# Split by signal-date population; small segment samples are descriptive only.
for L,b in [(2,'ch12'),(0,'fwd6')]:
    x=lag(ib,L); y=Y[b]
    for label,lo,hi in [('pre_BFI_series',0,32),('BFI_series_from_2023-10',32,n)]:
        keep=[lo<=t<hi for t in range(n)]
        count=sum(1 for i,(u,v) in enumerate(zip(x,y)) if u is not None and v is not None and keep[i])
        print('interbank_population_sensitivity',label,L,b,round(corr(x,y,keep),3),'pairs',count)

# Table 0.1.2: forward tests. A reading at quarter t against NEPSE's change over the next
# h quarters, starting at once (wait 0) or one quarter later (wait 1, a publication allowance).
for name in ('dg','ib'):
    for wait,h in ((0,2),(1,2),(1,4)):
        fwd=[nx[i+wait+h]/nx[i+wait]-1 if i+wait+h<n else None for i in range(n)]
        print('forward',name,'wait_quarters',wait,'horizon_quarters',h,round(corr(X[name],fwd),3),'pairs',sum(v is not None for v in fwd))
jumps=[i for i in range(2,n-2) if ib[i]-ib[i-2]>=1.5]
print('interbank rise >=1.5 points over two quarters:',len(jumps),'cases; NEPSE higher six months later in',sum(nx[i+2]>nx[i] for i in jumps))
rest=[i for i in range(2,n-2) if i not in jumps]
print('all other quarters:',len(rest),'; NEPSE higher six months later in',sum(nx[i+2]>nx[i] for i in rest))
