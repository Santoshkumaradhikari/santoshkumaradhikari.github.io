#!/usr/bin/env python3
"""Collect recently seen fares from the free Travelpayouts (Aviasales) Data API.
These are cached prices other travellers were shown, not live seats. Token comes from TRAVELPAYOUTS_TOKEN only."""
import argparse,datetime as dt,json,os,re,sys,time,urllib.error,urllib.parse,urllib.request
from pathlib import Path
URL='https://api.travelpayouts.com/aviasales/v3/prices_for_dates'
# City codes: LON returns Heathrow, Gatwick, Stansted, Luton and City with the real airport on each fare.
UK=('MAN','LON','BHX','EDI','GLA','LPL','NCL','BRS','BFS','EMA')
ROUTES=[(c,'KTM') for c in UK]+[('KTM',c) for c in UK]
ENGLISH_ROUTES={('MAN','KTM'),('KTM','MAN'),('LON','KTM'),('KTM','LON'),('BHX','KTM'),('KTM','BHX')}
LONDON={'LHR','LGW','STN','LTN','LCY','SEN'}
MONTHS=10;MAX_ROWS=3000;PER_DATE=3;HISTORY_DAYS=60;HISTORY_ROWS=8000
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
  # The default market is retained. The documented US English market may have different offers.
  for market in ('default','us') if (o,d) in ENGLISH_ROUTES else ('default',):
   for i in range(MONTHS):
    yield o,d,ms[i],None,market
    yield o,d,ms[i],ms[i],market
    yield o,d,ms[i],ms[i+1],market
    # The initial expanded run returned HTTP errors for two-month-ahead return windows. Keep same/next-month cache queries; longer trips use live search.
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
def call(token,o,d,dep,ret,market):
 q=dict(origin=o,destination=d,departure_at=dep,currency='gbp',one_way='false' if ret else 'true',direct='false',sorting='price',limit=100,page=1)
 if ret:q['return_at']=ret
 if market!='default':q['market']=market
 req=urllib.request.Request(URL+'?'+urllib.parse.urlencode(q),headers={'X-Access-Token':token,'Accept':'application/json','User-Agent':'NepalFlightFinder/1.0'})
 try:
  with urllib.request.urlopen(req,timeout=20) as r:body=json.loads(r.read(3_000_000))
 except urllib.error.HTTPError as e:
  if e.code in (401,403):raise AuthError(f'Travelpayouts refused the token (HTTP {e.code}).') from None
  raise
 # GBP was asked for; never publish another currency as pounds.
 if body.get('success') is not True or str(body.get('currency','gbp')).lower()!='gbp' or not isinstance(body.get('data'),list):raise ValueError('Unexpected response')
 return body['data']
def airport_match(actual,query):return actual==query or query=='LON' and actual in LONDON
def matches_query(r,o,d,dep,ret):
 return airport_match(r['o'],o) and airport_match(r['d'],d) and r['dep'][:7]==dep and (not ret or r.get('ret','')[:7]==ret)
def collect(fetch,today,pause=0.15,stats=None):
 best={};bad=total=raw=0;coverage={}
 for o,d,dep,ret,market in queries(today):
  total+=1;key=o+'-'+d+'|'+market;cov=coverage.setdefault(key,dict(requested=0,successful=0,usable=0));cov['requested']+=1
  try:data=fetch(o,d,dep,ret,market)
  except AuthError:raise
  except Exception as e:
   bad+=1;print('Skipped',o,d,dep,ret or 'one-way',type(e).__name__);continue
  finally:time.sleep(pause)
  raw+=len(data);cov['successful']+=1
  for x in data:
   r=row(x,today,bool(ret))
   if r and matches_query(r,o,d,dep,ret) and str(x.get('currency','gbp')).lower()=='gbp':
    r['market']=market;cov['usable']+=1
    k=(r['o'],r['d'],r['dep'],r.get('ret'),r['a'],r['f'],market)
    if k not in best or r['p']<best[k]['p']:best[k]=r
 per={};out=[]
 for r in sorted(best.values(),key=lambda r:r['p']):
  k=(r['o'],r['d'],r['dep'][:10],r.get('ret','')[:10],r['market']);per[k]=per.get(k,0)+1
  if per[k]<=PER_DATE:out.append(r)
 print(f'Requests {total}, failed {bad}, fares received {raw}, kept {len(out[:MAX_ROWS])}')
 if bad>total/2:raise RuntimeError('Too many failed requests; keeping the previous prices.')
 if stats is not None:stats.update(requests=total,failed=bad,coverage=coverage)
 return out[:MAX_ROWS]
def history(previous,rows,now):
 today=now.date();cut=today-dt.timedelta(days=HISTORY_DAYS-1);old={}
 # Only retain valid historic observations. Old feed did not identify market; default was used.
 def add(h):
  try:
   day=dt.date.fromisoformat(h['day']);dep=dt.date.fromisoformat(h['dep']);back=dt.date.fromisoformat(h['ret']) if h['ret'] else None
   if not cut<=day<=today or dep<day or back and back<dep:return
   if not all(CODE.fullmatch(h[k]) for k in ('o','d')) or h['o']==h['d'] or h['market'] not in ('default','us'):return
   price=h['p'];count=h['n']
   if type(price) not in (int,float) or not 0<price<100000 or type(count) is not int or not 0<count<=MAX_ROWS:return
   key=(h['day'],h['o'],h['d'],h['dep'],h['ret'],h['market'])
   # Replace same-day observations with freshest snapshot, not a synthetic running minimum.
   old[key]={k:h[k] for k in ('day','o','d','dep','ret','market','p','n')}
  except (KeyError,TypeError,ValueError):pass
 for h in previous.get('history',[])[:HISTORY_ROWS]:add(h)
 def observations(offers,day):
  group={}
  for q in offers:
   try:
    k=(q['o'],q['d'],q['dep'][:10],q.get('ret','')[:10],q.get('market','default'))
    if not (type(q['p']) in (int,float) and 0<q['p']<100000):continue
    if k not in group:group[k]=[q['p'],1]
    else:group[k][0]=min(group[k][0],q['p']);group[k][1]+=1
   except (KeyError,TypeError):continue
  for (o,d,dep,ret,market),(price,n) in group.items():add(dict(day=day,o=o,d=d,dep=dep,ret=ret,market=market,p=price,n=n))
 if previous.get('kind')=='cached' and not previous.get('history') and isinstance(previous.get('updatedAt'),str):
  observations(previous.get('offers',[])[:MAX_ROWS],previous['updatedAt'][:10])
 observations(rows,today.isoformat())
 return sorted(old.values(),key=lambda h:(h['day'],h['o'],h['d'],h['dep'],h['ret'],h['market']))[-HISTORY_ROWS:]
def main():
 a=argparse.ArgumentParser();a.add_argument('--output',required=True);a.add_argument('--previous');a=a.parse_args();token=os.environ.get('TRAVELPAYOUTS_TOKEN','').strip()
 if not token:sys.exit('TRAVELPAYOUTS_TOKEN is not set')
 now=dt.datetime.now(dt.timezone.utc)
 stats={};rows=collect(lambda *q:call(token,*q),now.date(),stats=stats)
 if not rows:sys.exit('No usable fares returned; keeping the previous prices.')
 routes={}
 for r in rows:routes[r['o']+'-'+r['d']]=routes.get(r['o']+'-'+r['d'],0)+1
 print('Fares by route:',routes)
 previous={}
 if a.previous and Path(a.previous).exists():
  previous=json.loads(Path(a.previous).read_text())
 else:
  # Existing public feed is the source-of-truth for prior observations. Never discard
  # its history on a transient read failure. No API credential is sent to GitHub.
  try:
   req=urllib.request.Request('https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/flight-fares-data/latest.json',headers={'Accept':'application/json','User-Agent':'NepalFlightFinder/1.0'})
   with urllib.request.urlopen(req,timeout=20) as response:previous=json.loads(response.read(2_000_000))
  except urllib.error.HTTPError as e:
   if e.code!=404:raise
 if not isinstance(previous,dict):raise ValueError('Previous fare feed is invalid')
 data=dict(schema=1,kind='cached',currency='GBP',updatedAt=now.isoformat(timespec='seconds').replace('+00:00','Z'),offers=rows,history=history(previous,rows,now),quality=stats)
 # The Android viewer uses a 2 MB cap; maintain a safety margin.
 while len(json.dumps(data,separators=(',',':')).encode())>1_800_000 and data['history']:data['history']=data['history'][500:]
 payload=json.dumps(data,separators=(',',':'));assert len(payload.encode())<=1_800_000,'Feed exceeds client limits'
 Path(a.output).write_text(payload+'\n')
if __name__=='__main__':
 try:main()
 except (AuthError,RuntimeError) as e:sys.exit(str(e))

