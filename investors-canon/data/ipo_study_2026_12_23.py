"""IPO listing study. Rules: ipo-study-rules-2026-12-23.txt. Usage: python3 ipo_study_2026_12_23.py <nepse-data/data/company-wise> <out.csv>"""
import csv,glob,math,os,random,re,statistics as st,sys
D,OUT=sys.argv[1:3]; BOND={'NIFRAGED','SHINED','SCBD'}; PROM={'HIDCLP','NIMBPO'}
def load(f):
    r=[]
    for x in csv.DictReader(open(f)):
        try: c,q=float(x['close']),float(x['traded_quantity'] or 0)
        except ValueError: continue
        if math.isfinite(c) and c>0: r.append((x['published_date'],c,x['per_change'],q if math.isfinite(q) else 0))
    return r
raw={os.path.basename(f)[:-4]:load(f) for f in sorted(glob.glob(D+'/*.csv'))}
raw={s:r for s,r in raw.items() if r and not re.search(r'\d',s) and s not in BOND|PROM and not s.endswith('PO') and r[0][1]>=30}
idx={}                                  # growth of Rs 1, chained from per_change
for s,r in raw.items():
    v=1.0; a=[]
    for i,(d,c,p,q) in enumerate(r):
        try: p=float(p)
        except ValueError: p=0.0
        if not math.isfinite(p): p=0.0      # a missing change counts as no change
        if i: v*=1+p/100
        a.append((d,v,p))
    idx[s]=a
pos={s:{d:i for i,(d,_,_) in enumerate(a)} for s,a in idx.items()}
def bench(d0,d1):
    out=[]
    for s,a in idx.items():
        i,j=pos[s].get(d0),pos[s].get(d1)
        if i is not None and j is not None and i>=250: out.append(a[j][1]/a[i][1]-1)
    return st.median(out) if len(out)>=30 else None
H=(20,60,120,250); rows=[]
for s,r in raw.items():
    if r[0][0]<'2022-01-01' or r[0][3]>1000: continue
    a=idx[s]; k=1
    while k<len(a) and a[k][2]>=(15 if a[k][0]>='2026-04-20' else 10)-0.7: k+=1
    if k>=len(a): continue
    row={'symbol':s,'first_day':r[0][0],'first_close':r[0][1],'circuit_days':k-1,'buy_day':a[k][0],'buy_close':r[k][1]}
    for h in H:
        ok=k+h<len(a); ret=a[k+h][1]/a[k][1]-1 if ok else None; b=bench(a[k][0],a[k+h][0]) if ok else None
        row[f'ret{h}_pct']=round(ret*100,1) if ok else ''; row[f'excess{h}_pct']=round((ret-b)*100,1) if ok and b is not None else ''
    rows.append(row)
rows.sort(key=lambda x:x['first_day'])
with open(OUT,'w',newline='') as f:
    f.write('# Rules: ipo-study-rules-2026-12-23.txt. Script: ipo_study_2026_12_23.py. Returns after the buying day, percent, adjusted for bonus and rights; no dividends, costs or tax.\n')
    w=csv.DictWriter(f,rows[0].keys(),lineterminator='\n'); w.writeheader(); w.writerows(rows)
print('listings',len(rows),rows[0]['first_day'],rows[-1]['first_day'])
cd=[x['circuit_days'] for x in rows]; print('circuit days: median',st.median(cd),'max',max(cd),'none',cd.count(0))
random.seed(20261223)
def rep(sel,name):
    for h in H:
        z=[(x[f'ret{h}_pct'],x[f'excess{h}_pct'],x['first_day'][:4]+'Q'+str((int(x['first_day'][5:7])-1)//3+1)) for x in sel if x[f'excess{h}_pct']!='']
        if len(z)<8: print(name,h,'too few:',len(z)); continue
        q={}; [q.setdefault(c,[]).append(b) for _,b,c in z]; ks=list(q); m=sorted(st.median([v for k in random.choices(ks,k=len(ks)) for v in q[k]]) for _ in range(5000))
        print(f"{name} {h:>3} days: n={len(z)} quarters={len(ks)} median {st.median([a for a,_,_ in z]):.1f}% lost money {sum(a<0 for a,_,_ in z)}/{len(z)} | excess median {st.median([b for _,b,_ in z]):.1f} [{m[250]:.1f}, {m[4749]:.1f}] beat {sum(b>0 for _,b,_ in z)}/{len(z)}")
rep(rows,'all')
rep([x for x in rows if x['circuit_days']>=3],'run of 3+')
rep([x for x in rows if x['circuit_days']<3],'run under 3')
