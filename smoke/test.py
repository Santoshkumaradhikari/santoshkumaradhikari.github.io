import http.server, threading, time, subprocess, re
from pathlib import Path
pkg='np.com.santoshkumaradhikari.browser'
page="""<!doctype html><meta name=viewport content="width=device-width"><body style="margin:0;background:black">
<video muted playsinline style="width:100%;height:90vh"></video>
<script>
const v=document.querySelector('video'), c=document.createElement('canvas');
c.width=320;c.height=180;
const ctx=c.getContext('2d');
let flag=false,ignored=false;
const original=v.play.bind(v);
v.play=function(){if(flag&&!ignored){ignored=true;log('ignored');return Promise.resolve()}return original()};
setInterval(()=>{ctx.fillStyle='navy';ctx.fillRect(0,0,320,180);ctx.fillStyle='white';ctx.fillText(Date.now(),10,80)},80);
function log(type){fetch('/'+type+'?'+v.currentTime).catch(()=>{})}
document.addEventListener('pause',e=>{if(flag){e.stopImmediatePropagation();log('silentpause')}},true);
document.body.onclick=()=>{if(!v.srcObject)v.srcObject=c.captureStream(10);v.play().catch(()=>log('failed'))};
v.onplaying=()=>log('playing');
setInterval(async()=>{try{
 let r=await fetch('/status?'+(v.paused?'p':'v')+v.currentTime,{cache:'no-store'});
 if(await r.text()==='pause'&&!flag){flag=true;v.pause()}
}catch(e){}},400);
log('ready');
</script></body>"""
events=[]
class Handler(http.server.BaseHTTPRequestHandler):
 def log_message(self,*args): pass
 def do_GET(self):
  events.append(self.path)
  if self.path=='/sample.mp4':
   self.send_response(200)
   self.send_header('Content-Type','video/mp4')
   self.send_header('Content-Disposition','attachment; filename="sample.mp4"')
   self.send_header('Content-Length','4096')
   self.end_headers()
   self.wfile.write(bytes(4096))
   return
  data=(page if self.path=='/' else command).encode()
  self.send_response(200)
  self.send_header('Content-Type','text/html')
  self.send_header('Cache-Control','no-store')
  self.end_headers()
  self.wfile.write(data)
def adb(*args):
 return subprocess.check_output(['adb',*args],text=True,timeout=30)
def waitfor(check, seconds=20):
 end=time.time()+seconds
 while time.time()<end:
  if check():return
  time.sleep(.4)
 raise AssertionError(events[-12:])
def pinned():
 lines=adb('shell','dumpsys','activity','activities').splitlines()
 return any('mode=pinned' in line and pkg in line for line in lines)
command=''
server=http.server.ThreadingHTTPServer(('127.0.0.1',8123),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()
adb('reverse','tcp:8123','tcp:8123')
adb('shell','dumpsys','deviceidle','whitelist','+'+pkg)
w,h=map(int,re.findall(r'(\d+)x(\d+)',adb('shell','wm','size'))[-1])
for mode in ('home','button'):
 print('Testing',mode,flush=True)
 adb('shell','am','force-stop',pkg)
 command=''
 events.clear()
 adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d','http://127.0.0.1:8123/','-n',pkg+'/.BrowserActivity')
 waitfor(lambda:any(x.startswith('/ready') for x in events))
 time.sleep(1)
 adb('shell','input','tap',str(w//2),str(h//2))
 waitfor(lambda:any(x.startswith('/playing') for x in events))
 time.sleep(2)
 if mode=='home':
  adb('shell','input','keyevent','KEYCODE_HOME')
 else:
  adb('shell','uiautomator','dump','/sdcard/ui.xml')
  xml=adb('shell','cat','/sdcard/ui.xml')
  m=re.search('id/b_pip"[^>]+bounds="\\[(\\d+),(\\d+)\\]\\[(\\d+),(\\d+)\\]',xml)
  assert m,'PiP shortcut missing'
  a,b,c,d=map(int,m.groups())
  adb('shell','input','tap',str((a+c)//2),str((b+d)//2))
 waitfor(pinned,12)
 time.sleep(6)
 assert pinned()
 command='pause'
 waitfor(lambda:any(x.startswith('/silentpause') for x in events))
 point=next(i for i,x in enumerate(events) if x.startswith('/silentpause'))
 waitfor(lambda:any(x.startswith('/playing') for x in events[point:]),12)
 time.sleep(3)
 times=[float(x.split('?v')[1]) for x in events[point:] if x.startswith('/status?v')]
 assert any(x.startswith('/ignored') for x in events[point:]),events[point:]
 assert pinned() and len(times)>1 and times[-1]-times[0]>1,events[-10:]
 print(mode,'recovered in pinned window',events[point:point+6],flush=True)
print('Checking download entry using a test attachment',flush=True)
adb('shell','am','force-stop',pkg)
adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d','http://127.0.0.1:8123/sample.mp4','-n',pkg+'/.BrowserActivity')
time.sleep(7)
import xml.etree.ElementTree as ET
def tap(label):
 for n in range(3):
  adb('shell','uiautomator','dump','/sdcard/ui.xml')
  nodes=list(ET.fromstring(adb('shell','cat','/sdcard/ui.xml')).iter('node'))
  for node in nodes:
   data=node.attrib
   if data.get('resource-id','').endswith('/'+label) or label.lower() in [data.get(k,'').lower() for k in ('text','content-desc')]:
    l,t,r,b=map(int,re.findall('[0-9]+',data['bounds']))
    if r>l and b>t:
     adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
     time.sleep(1)
     return
  time.sleep(1)
 raise AssertionError((label,[x.get('text') for x in nodes if x.get('text')][:30],events[-4:]))
tap('b_menu')
tap('Downloads')
tap('Videos')
adb('shell','uiautomator','dump','/sdcard/ui.xml')
xml=adb('shell','cat','/sdcard/ui.xml')
assert 'Video downloads' in xml and 'Saved' in xml and 'sample.mp4' in xml, [n.get('text') for n in ET.fromstring(xml).iter('node') if n.get('text')]
print('PASS sample.mp4 listed as saved under Videos')
