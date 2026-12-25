import unittest,datetime as dt,json
from pathlib import Path
import patro_news_refresh as n
NOW=dt.datetime(2026,12,25,12,tzinfo=dt.timezone.utc)
S={'id':'test','home':'https://example.com/','feed':'https://example.com/feed','lang':'ne','kind':'general'}
class TestNews(unittest.TestCase):
 def xml(self,title='खेलकुद समाचार',link='https://example.com/sports/1',d='Fri, 25 Dec 2026 10:00:00 +0000',cat=''):
  return f'<rss><channel><item><title>{title}</title><link>{link}</link><pubDate>{d}</pubDate><category>{cat}</category></item></channel></rss>'.encode()
 def test_headline_only(self):
  a=n.parse_feed(self.xml(),S,NOW,{})[0];self.assertEqual(a['category'],'sports');self.assertEqual(a['published'],'2026-12-25T10:00:00Z');self.assertNotIn('description',a);self.assertEqual(len(a['id']),24)
 def test_stable_first_seen(self):
  a=n.parse_feed(self.xml(),S,NOW,{})[0];b=n.parse_feed(self.xml(),S,NOW+dt.timedelta(minutes=2),{a['id']:a})[0];self.assertEqual(a['firstSeen'],b['firstSeen'])
 def test_unsafe_urls(self):
  for u in ['javascript:alert(1)','https://evil.test/story','https://example.com@evil.test/story','https://example.com:444/story','https://example.com/']:
   self.assertIsNone(n.safe_url(u,S))
 def test_query_cleanup(self):self.assertEqual(n.safe_url('http://www.example.com/s?utm_source=x&id=2',S),'https://www.example.com/s?id=2')
 def test_no_date(self):self.assertIsNone(n.parse_feed(self.xml(d=''),S,NOW,{})[0]['published'])
 def test_future_date(self):self.assertIsNone(n.parse_feed(self.xml(d='Sat, 26 Dec 2026 10:00:00 +0000'),S,NOW,{})[0]['published'])
 def test_invalid_dtd(self):
  with self.assertRaises(ValueError):n.parse_feed(b'<!DOCTYPE rss>'+self.xml(),S,NOW,{})
 def test_bad_link(self):
  with self.assertRaises(ValueError):n.parse_feed(self.xml(link='https://evil.test/1'),S,NOW,{})
 def test_canonical_category(self):self.assertEqual(n.category('new article',[],'https://example.com/a',S),'general')
 def test_sources(self):
  a=json.loads(Path('patro/news/sources.json').read_text());self.assertEqual(len(a),20);self.assertEqual(len(set(x['id'].removesuffix('-en') for x in a)),17);self.assertEqual(len(set(x['id'] for x in a)),20)
 def test_snapshot(self):
  d=json.loads(Path('patro/news/initial.json').read_text());sources={x['id']:x for x in json.loads(Path('patro/news/sources.json').read_text())};self.assertGreaterEqual(sum(s['state']=='ok' for s in d['sources']),11)
  for a in d['items']:
   self.assertIsNotNone(n.safe_url(a['url'],sources[a['source']]));self.assertEqual(set(a),{'id','source','title','url','lang','category','published','firstSeen'})
if __name__=='__main__':unittest.main()
