import datetime as dt,importlib.util,unittest
from pathlib import Path
s=importlib.util.spec_from_file_location('f',Path(__file__).with_name('flight_fares_refresh.py'));f=importlib.util.module_from_spec(s);s.loader.exec_module(f)
T=dt.date(2026,12,25)
def fare(**k):return {**dict(origin='MAN',destination='KTM',origin_airport='MAN',destination_airport='KTM',price=512,airline='QR',flight_number='28',departure_at='2027-02-23T08:10:00+00:00',return_at='2027-03-16T09:30:00+05:45',transfers=1,return_transfers=1,duration=1700,duration_to=800,duration_back=900,link='/search/MAN2302KTM16031?t=QR1'),**k}
class Tests(unittest.TestCase):
 def test_row(self):
  r=f.row(fare(),T,True);self.assertEqual((r['p'],r['t'],r['sb'],r['ret']),(512,800,1,'2027-03-16T09:30+05:45'))
 def test_rejects(self):
  for k in [dict(price=0),dict(price='5'),dict(departure_at='2026-12-01T08:00:00+00:00'),dict(departure_at='2027-02-23T08:10:00'),dict(return_at='2027-01-01T00:00:00+05:45'),dict(link='https://evil.example/'),dict(link='//evil.example'),dict(airline='<b>'),dict(origin_airport='man')]:self.assertIsNone(f.row(fare(**k),T,True),k)
  self.assertIsNone(f.row(fare(),T,False));self.assertIsNone(f.row(fare(return_at=None),T,True))
 def test_unknown_stays_unknown(self):
  r=f.row(fare(transfers=None,duration_to=0),T,True);self.assertIsNone(r['s']);self.assertIsNone(r['t'])
 def test_months_roll_over(self):self.assertEqual(f.months(T,2),['2026-12','2027-01','2027-02'])
 def test_dedupe_and_cap(self):
  out=f.collect(lambda o,d,a,b,m:([fare(price=p,flight_number=str(n)) for n,p in enumerate((600,500,550,700))]+[fare(price=499,flight_number='1')]) if (o,d,a,b,m)==('MAN','KTM','2027-02','2027-03','default') else [],T,0);self.assertEqual([r['p'] for r in out],[499,550,600])
 def test_mostly_failed_keeps_old(self):
  def boom(*a):raise OSError
  with self.assertRaises(RuntimeError):f.collect(boom,T,0)
 def test_bad_token_stops(self):
  def bad(*a):raise f.AuthError('x')
  with self.assertRaises(f.AuthError):f.collect(bad,T,0)
 def test_market_dates_and_history(self):
  self.assertIn(('MAN','KTM','2027-02','2027-03','us'),list(f.queries(T)));self.assertEqual(len(list(f.queries(T))),780);self.assertNotIn(('MAN','KTM','2027-02','2027-04','us'),list(f.queries(T)))
  self.assertTrue(f.airport_match('LHR','LON'));self.assertFalse(f.airport_match('MAN','LON'))
  row=f.row(fare(),T,True);row['market']='default'
  self.assertFalse(f.matches_query(row,'MAN','KTM','2027-01','2027-03'))
  now=dt.datetime(2026,12,25,tzinfo=dt.timezone.utc);h=f.history({},[row,{**row,'p':400}],now)
  self.assertEqual((len(h),h[0]['p'],h[0]['n']),(1,400,2))
  nxt=f.history({'history':h},[{**row,'p':800}],now+dt.timedelta(days=1))
  self.assertEqual([x['p'] for x in nxt],[400,800])
  self.assertEqual(f.history({'history':nxt},[],now+dt.timedelta(days=80)),[])
unittest.main()

