#!/usr/bin/env python3
"""Refresh only headline/link/metadata from explicitly selected publisher RSS/Atom feeds.
No article scraping or full summaries, thumbnails, ads, user preferences, cookies or credentials."""
import argparse, concurrent.futures, datetime as dt, email.utils, hashlib, html, json, re, urllib.parse, urllib.request, xml.etree.ElementTree as ET
from html.parser import HTMLParser
from pathlib import Path
MAX_BYTES=2_500_000
MAX_PER_SOURCE=42
MAX_HISTORY_PER_SOURCE=85
AGE=dt.timedelta(days=5)
TAG_RE=re.compile(r'\s+')
CAT=[
 ('politics',r'politic|government|parliament|election|राजनीति|सरकार|संसद|निर्वाचन|मन्त्री|दल'),
 ('business',r'econom|business|money|financ|market|share|trade|capital|bank|अर्थ|बिजनेस|व्यापार|बजार|सेयर|बैंक|वित्त'),
 ('sports',r'sport|football|cricket|volleyball|खेलकुद|क्रिकेट|फुटबल|भलिबल'),
 ('world',r'world|international|global|विदेश|विश्व|अन्तर्राष्ट्रिय'),
 ('local',r'province|provincial|district|municipal|local|प्रदेश|स्थानीय|जिल्ला|पालिका'),
 ('health',r'health|medical|medicine|स्वास्थ्य|चिकित्सा|अस्पताल'),
 ('education',r'education|school|university|शिक्षा|विद्यालय|विश्वविद्यालय'),
 ('technology',r'tech|science|digital|प्रविधि|विज्ञान|डिजिटल|सूचना प्रविधि'),
 ('culture',r'culture|heritage|festival|\barts?\b|entertainment|lifestyle|संस्कृति|चाडपर्व|जात्रा|मनोरञ्जन|कला|सिनेमा'),
 ('travel',r'tourism|travel|destinations|aviation|पर्यटन|यात्रा|हवाई'),
 ('environment',r'environment|climate|weather|disaster|वातावरण|जलवायु|मौसम|विपद्'),
 ('society',r'society|community|crime|समाज|समुदाय|अपराध'),
]
class Plain(HTMLParser):
 def __init__(self):super().__init__(convert_charrefs=True);self.p=[]
 def handle_data(self,d):self.p.append(d)
def plain(v, limit=220):
 if not v:return ''
 p=Plain()
 try:p.feed(html.unescape(v));return TAG_RE.sub(' ',' '.join(p.p)).strip()[:limit]
 except Exception:return ''
def local(e):return e.tag.rsplit('}',1)[-1]
def field(e,*names):
 for child in e:
  if local(child) in names and child.text:return child.text.strip()
 return ''
def hostkey(url):
 try:
  h=urllib.parse.urlparse(url).hostname or ''
  return h.lower().removeprefix('www.')
 except ValueError:return ''
def allowed_hosts(source):return {hostkey(source['home']),hostkey(source['feed'])}
def safe_url(u, source):
 try:
  p=urllib.parse.urlparse(u.strip())
  if p.scheme not in ('http','https') or not p.hostname or p.username or p.password or p.port not in (None,443,80) or hostkey(u) not in allowed_hosts(source) or not p.path or p.path=='/' or len(u)>1500:return None
  q=urllib.parse.parse_qsl(p.query,keep_blank_values=True)
  q=[(k,v) for k,v in q if not k.lower().startswith('utm_') and k.lower() not in ('fbclid','gclid')]
  return urllib.parse.urlunparse(('https',p.hostname.lower(),p.path,'',urllib.parse.urlencode(q),''))
 except (ValueError,AttributeError):return None
def date(v,now):
 if not v:return None
 try:
  d=email.utils.parsedate_to_datetime(v)
 except (ValueError,TypeError):
  try:d=dt.datetime.fromisoformat(v.replace('Z','+00:00'))
  except (ValueError,TypeError):return None
 if not d or d.tzinfo is None:return None
 d=d.astimezone(dt.timezone.utc)
 if d>now+dt.timedelta(minutes=20) or d.year<2000:return None
 return iso(d)
def iso(x):return x.astimezone(dt.timezone.utc).isoformat(timespec='seconds').replace('+00:00','Z')
def category(title, raw, url, source):
 # Metadata and URL path first. Headline matches only where metadata is generic.
 path=urllib.parse.unquote(urllib.parse.urlsplit(url).path.lower()).replace('-',' ')
 text=' '.join(raw).lower()+' '+path
 for field in (text,title.lower()):
  for key,pattern in CAT:
   if re.search(pattern,field,re.I):return key
 return 'business' if source.get('kind')=='business' else 'general'
def parse_feed(blob,source,now,previous):
 if b'<!DOCTYPE' in blob.upper() or b'<!ENTITY' in blob.upper():raise ValueError('DTD not accepted')
 root=ET.fromstring(blob.lstrip(b'\xef\xbb\xbf \r\n\t'))
 if local(root) not in ('rss','feed','RDF'):raise ValueError('Not RSS/Atom')
 items=[e for e in root.iter() if local(e) in ('item','entry')]
 if not items:raise ValueError('Empty feed')
 out=[];seen=set()
 for e in items[:MAX_PER_SOURCE*3]:
  t=plain(field(e,'title'))
  link=field(e,'link')
  if not link:
   link=next((c.attrib.get('href','') for c in e if local(c)=='link' and c.attrib.get('rel','alternate')=='alternate'),'')
  url=safe_url(link,source)
  if not t or not url:continue
  key=hashlib.sha256((source['id']+'|'+url).encode()).hexdigest()[:24]
  if key in seen:continue
  seen.add(key)
  if len(out)>=MAX_PER_SOURCE:break
  raw=[plain(c.text or c.attrib.get('term',''),65) for c in e if local(c)=='category'][:10]
  published=date(field(e,'pubDate','published','updated','date'),now)
  if published and dt.datetime.fromisoformat(published.replace('Z','+00:00'))<now-AGE:continue
  old=previous.get(key,{})
  first=old.get('firstSeen') or iso(now)
  out.append(dict(id=key,source=source['id'],title=t,url=url,lang=source['lang'],category=category(t,raw,url,source),published=published,firstSeen=first))
 if not out:raise ValueError('No supported recent links in feed')
 return out
class Redirect(urllib.request.HTTPRedirectHandler):
 def __init__(self,source):self.hosts=allowed_hosts(source)
 def redirect_request(self,req,fp,code,msg,headers,newurl):
  if urllib.parse.urlsplit(newurl).scheme!='https' or hostkey(newurl) not in self.hosts:raise ValueError('Feed redirect refused')
  return super().redirect_request(req,fp,code,msg,headers,newurl)
def retain_history(current,previous,source,now):
 # Retain recently observed headline metadata after it leaves the publisher feed.
 # This is bounded catch-up history, not a claim that every article was collected.
 newest={x['id']:x for x in current}
 cutoff=iso(now-AGE)
 older=[x for x in previous.values() if x.get('source')==source['id']
        and isinstance(x.get('firstSeen'),str) and x['firstSeen']>=cutoff
        and (not x.get('published') or x['published']>=cutoff)]
 older.sort(key=lambda x:(x['firstSeen'],x['id']),reverse=True)
 for x in older:
  if len(newest)>=MAX_HISTORY_PER_SOURCE:break
  newest.setdefault(x['id'],x)
 return list(newest.values())
def fetch(source,now,previous,prior_status):
 try:
  if urllib.parse.urlsplit(source['feed']).scheme!='https':raise ValueError('HTTPS required')
  req=urllib.request.Request(source['feed'],headers={'User-Agent':'NepaliPatroFeedReader/1.0 (+https://santoshkumaradhikari.com.np/patro/news/)','Accept':'application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9'})
  opener=urllib.request.build_opener(Redirect(source))
  with opener.open(req,timeout=18) as r:
   b=r.read(MAX_BYTES+1)
   if len(b)>MAX_BYTES:raise ValueError('Feed size limit')
  items=parse_feed(b,source,now,previous)
  items=retain_history(items,previous,source,now)
  return items,dict(id=source['id'],state='ok',checkedAt=iso(now),lastSuccess=iso(now),count=len(items))
 except Exception as e:
  items=retain_history([],previous,source,now)
  return items,dict(id=source['id'],state='stale' if items else 'unavailable',checkedAt=iso(now),lastSuccess=prior_status.get(source['id'],{}).get('lastSuccess'),count=len(items),reason=type(e).__name__)
def run(sources,prior):
 now=dt.datetime.now(dt.timezone.utc);prev={x['id']:x for x in prior.get('items',[]) if isinstance(x,dict) and 'id'in x}
 prior_status={x['id']:x for x in prior.get('sources',[]) if isinstance(x,dict) and 'id'in x}
 with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
  result=list(ex.map(lambda s:fetch(s,now,prev,prior_status),sources))
 items=[x for a,b in result for x in a];items.sort(key=lambda x:(x['published'] or x['firstSeen'],x['id']),reverse=True)
 statuses=[b for a,b in result];return dict(schema=1,updatedAt=iso(now),sources=statuses,items=items)
def main():
 p=argparse.ArgumentParser();p.add_argument('--sources',default='patro/news/sources.json');p.add_argument('--previous');p.add_argument('--output',required=True);a=p.parse_args()
 sources=json.loads(Path(a.sources).read_text());old=json.loads(Path(a.previous).read_text()) if a.previous and Path(a.previous).exists() else {}
 out=run(sources,old);Path(a.output).write_text(json.dumps(out,ensure_ascii=False,separators=(',',':'))+'\n')
 print('Feeds',len(out['sources']),'OK',sum(x['state']=='ok' for x in out['sources']),'items',len(out['items']))
 for s in out['sources']:print(s['id'],s['state'],s['count'])
if __name__=='__main__':main()
