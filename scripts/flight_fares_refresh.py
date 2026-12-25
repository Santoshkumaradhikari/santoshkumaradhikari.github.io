#!/usr/bin/env python3
"""Collect recently seen fares from the free Travelpayouts (Aviasales) Data API.
These are cached prices other travellers were shown, not live seats. Token comes from TRAVELPAYOUTS_TOKEN only."""
import argparse,datetime as dt,json,os,re,sys,time,urllib.error,urllib.parse,urllib.request
from pathlib import Path
URL='https://api.travelpayouts.com/aviasales/v3/prices_for_dates'
# City codes: LON returns Heathrow, Gatwick, Stansted, Luton and City with the real airport on each fare.
ROUTES=[(c,'KTM') for c in ('MAN','LON','BHX','EDI','GLA')]+[('KTM','MAN'),('KTM','LON')]
MONTHS=10;MAX_ROWS=3000;PER_DATE=3
CODE=re.compile(r'^[A-Z]{3}$')
class AuthError(Exception):pass
def months(today,n=MONTHS):
 y,m=today.year,today.month;out=[]
 for _ in range(n+1):
  out.append(f'{y}-{m:02d}');y,m=(y+1,1) if m==12 else (y,m+1)
 return out
def queries(today):
 ms=months(today)
 for o,d in ROUTES:
  for i in range(MONTHS):
   yield o,d,ms[i],None
   yield o,d,ms[i],ms[i]
   yield o,d,ms[i],ms[i+1]
def stamp(v):
 try:d=dt.datetime.fromisoformat(v)
 except (TypeError,ValueError):return None
 return d if d.tzinfo else None
def whole(v,hi):return v if type(v) is int and 0<=v<=hi else None
def row(x,today,want_return):
 if not isinstance(x,dict):return None
 o,d=x.get('origin_airport'),x.get('destination_airport');dep=stamp(x.get('departure_at'));back=stamp(x.get('return_at')) if x.get('return_at') else None
 p,link,air=x.get('price'),x.get('link'),x.get('airline')
 if not all(isinstance(c,str) and CODE.match(c) for c in (o,d)) or o==d or not dep or dep.date()<today:return None
 if want_return!=bool(back) or (back and back<dep):return None
 if type(p) not in (int,float) or not 0<p<100000 or not isinstance(air,str) or not re.match(r'^[A-Z0-9]{2}$',air):return None
 if not isinstance(link,str) or not re.match(r'^/(search/)?[A-Za-z0-9]+(\?[^\s"<>]*)?$',link) or len(link)>1500:return None
 r=dict(o=o,d=d,dep=dep.isoformat(timespec='minutes'),p=p,a=air,f=str(x.get('flight_number') or '')[:6],s=whole(x.get('transfers'),6),t=whole(x.get('duration_to'),6000) or None,l=link)
 if back:r.update(ret=back.isoformat(timespec='minutes'),sb=whole(x.get('return_transfers'),6),tb=whole(x.get('duration_back'),6000) or None)
 return r
def call(token,o,d,dep,ret):
 q=dict(origin=o,destination=d,departure_at=dep,currency='gbp',one_way='false' if ret else 'true',direct='false',sorting='price',limit=100,page=1)
 if ret:q['return_at']=ret
 req=urllib.request.Request(URL+'?'+urllib.parse.urlencode(q),headers={'X-Access-Token':token,'Accept':'application/json','User-Agent':'NepalFlightFinder/1.0'})
 try:
  with urllib.request.urlopen(req,timeout=20) as r:body=json.loads(r.read(3_000_000))
 except urllib.error.HTTPError as e:
  if e.code in (401,403):raise AuthError(f'Travelpayouts refused the token (HTTP {e.code}).') from None
  raise
 # GBP was asked for; never publish another currency as pounds.
 if body.get('success') is not True or str(body.get('currency','gbp')).lower()!='gbp' or not isinstance(body.get('data'),list):raise ValueError('Unexpected response')
 return body['data']
def collect(fetch,today,pause=0.15):
 best={};bad=total=raw=0
 for o,d,dep,ret in queries(today):
  total+=1
  try:data=fetch(o,d,dep,ret)
  except AuthError:raise
  except Exception as e:
   bad+=1;print('Skipped',o,d,dep,ret or 'one-way',type(e).__name__);continue
  finally:time.sleep(pause)
  raw+=len(data)
  for x in data:
   r=row(x,today,bool(ret))
   if r:
    k=(r['o'],r['d'],r['dep'],r.get('ret'),r['a'],r['f'])
    if k not in best or r['p']<best[k]['p']:best[k]=r
 per={};out=[]
 for r in sorted(best.values(),key=lambda r:r['p']):
  k=(r['o'],r['d'],r['dep'][:10],r.get('ret','')[:10]);per[k]=per.get(k,0)+1
  if per[k]<=PER_DATE:out.append(r)
 print(f'Requests {total}, failed {bad}, fares received {raw}, kept {len(out[:MAX_ROWS])}')
 if bad>total/2:raise RuntimeError('Too many failed requests; keeping the previous prices.')
 return out[:MAX_ROWS]
def main():
 a=argparse.ArgumentParser();a.add_argument('--output',required=True);a=a.parse_args();token=os.environ.get('TRAVELPAYOUTS_TOKEN','').strip()
 if not token:sys.exit('TRAVELPAYOUTS_TOKEN is not set')
 now=dt.datetime.now(dt.timezone.utc)
 rows=collect(lambda *q:call(token,*q),now.date())
 if not rows:sys.exit('No usable fares returned; keeping the previous prices.')
 routes={}
 for r in rows:routes[r['o']+'-'+r['d']]=routes.get(r['o']+'-'+r['d'],0)+1
 print('Fares by route:',routes)
 Path(a.output).write_text(json.dumps(dict(schema=1,kind='cached',currency='GBP',updatedAt=now.isoformat(timespec='seconds').replace('+00:00','Z'),offers=rows),separators=(',',':'))+'\n')
if __name__=='__main__':
 try:main()
 except (AuthError,RuntimeError) as e:sys.exit(str(e))
