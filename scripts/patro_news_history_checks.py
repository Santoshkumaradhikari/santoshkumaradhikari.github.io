import datetime as dt
from patro_news_refresh import retain_history, iso, MAX_HISTORY_PER_SOURCE
now=dt.datetime(2026,12,28,tzinfo=dt.timezone.utc)
source={'id':'one'}
def article(i,days=0,s='one'):
 return {'id':str(i),'source':s,'firstSeen':iso(now-dt.timedelta(days=days)),'published':None,'title':'Headline'}
fresh=[article(0)]
prior={str(i):article(i) for i in range(200)}
prior['old']=article('old',6);prior['other']=article('other',0,'two')
out=retain_history(fresh,prior,source,now)
assert len(out)==MAX_HISTORY_PER_SOURCE
assert out[0]==fresh[0]
assert len({x['id'] for x in out})==len(out)
assert not {'old','other'}&{x['id'] for x in out}
assert retain_history([],{'one':article(1),'old':article(2,6)},source,now)==[article(1)]
assert len(retain_history([article(1)],{'one':article(1)},source,now))==1
print('6 catch-up history checks passed')
