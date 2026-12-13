import http.server,threading,time,subprocess,re,os,xml.etree.ElementTree as ET
from urllib.parse import quote
pkg='np.com.santoshkumaradhikari.stream'
os.chdir('/tmp')
server=http.server.ThreadingHTTPServer(('127.0.0.1',8214),http.server.SimpleHTTPRequestHandler)
threading.Thread(target=server.serve_forever,daemon=True).start()
def adb(*args):return subprocess.check_output(['adb',*args],text=True,timeout=30)
def ui():
 adb('shell','uiautomator','dump','/sdcard/player.xml')
 return list(ET.fromstring(adb('shell','cat','/sdcard/player.xml')).iter('node'))
def click(x):
 l,t,r,b=map(int,re.findall('[0-9]+',x.get('bounds')))
 adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
def dump():
 nodes=ui()
 print('SCREEN',[(n.get('text') or n.get('content-desc') or n.get('resource-id','').split('/')[-1])[:55] for n in nodes if n.get('text') or n.get('content-desc') or n.get('resource-id')][:40],flush=True)
 return nodes
adb('reverse','tcp:8214','tcp:8214')
print('STREAM_TEST',flush=True)
adb('shell','am','start','-W','-n',pkg+'/np.stream.WelcomeActivity')
time.sleep(6)
dump()
url='cloudstreamplayer://'+quote('http://127.0.0.1:8214/sample.mp4',safe='')+'?name=Test'
print(adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d',url,'-n',pkg+'/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2'),flush=True)
time.sleep(8)
tried=0
for n in range(25):
 nodes=dump()
 button=next((x for x in nodes if x.get('content-desc')=='Google Cast' or x.get('text')=='Cast'),None)
 if button is not None:
  print('CAST_BUTTON',button.attrib,flush=True)
  click(button)
  time.sleep(2)
  chooser=dump()
  if any('player_view' in x.get('resource-id','') for x in chooser):continue
  assert any(any(word in (x.get('text') or '').lower() for word in ['cast to','searching','no devices','nearby devices','select device','looking for devices','cast device','no receivers','choose a device','cast screen','cast to device','no compatible devices']) for x in chooser)
  print('PASS chooser',flush=True)
  break
 def find(key):
  return next((x for x in nodes if x.get('resource-id','').endswith('/'+key) or x.get('text','').lower()==key),None)
 hit=next((find(k) for k in ['skip_btt','wait','next_btt','allow','ok','skip','continue','close','start watching','only this time'] if find(k) is not None),None)
 if hit is not None:click(hit)
 elif tried%4==0:
  print('REOPEN',adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d',url,'-n',pkg+'/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2'),flush=True)
  tried+=1
  time.sleep(2)
 else:
  tried+=1
  dims=adb('shell','wm','size')
  w,h=map(int,re.findall(r'(\d+)x(\d+)',dims)[-1])
  adb('shell','input','tap',str(max(w,h)//3),str(min(w,h)//2))
 time.sleep(.35)
else:raise AssertionError('Cast button not seen')
