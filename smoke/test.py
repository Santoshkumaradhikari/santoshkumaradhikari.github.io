import http.server, threading, time, subprocess, re
from pathlib import Path
pkg='np.com.santoshkumaradhikari.browser'
page='OK'
sample=bytes(65536)
release=threading.Event()
events=[]
class Handler(http.server.BaseHTTPRequestHandler):
 def log_message(self,*args): pass
 def do_GET(self):
  events.append(self.path)
  if self.path=='/retry.mp4':
   if events.count(self.path)==2:
    self.send_error(404)
    return
   self.protocol_version='HTTP/1.1'
   self.send_response(200)
   self.send_header('Content-Type','video/mp4')
   self.send_header('Content-Disposition','attachment; filename="retry.mp4"')
   self.send_header('Transfer-Encoding','chunked')
   self.end_headers()
   try:
    for i in range(100):
     self.wfile.write(b'10000\r\n'+sample+b'\r\n')
     self.wfile.flush()
     time.sleep(.6)
    self.wfile.write(b'0\r\n\r\n')
   except (BrokenPipeError,ConnectionResetError):pass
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
print('Checking download entry using a test attachment',flush=True)
adb('shell','am','force-stop',pkg)
adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d','http://127.0.0.1:8123/retry.mp4','-n',pkg+'/.BrowserActivity')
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
def screen():
 adb('shell','uiautomator','dump','/sdcard/ui.xml')
 return [n.get('text') for n in ET.fromstring(adb('shell','cat','/sdcard/ui.xml')).iter('node') if n.get('text')]
print('Failed row',screen(),flush=True)
assert any('404' in t for t in screen()),events
tap('retry.mp4')
tap('Retry')
tap('Retry')
time.sleep(5)
print('Unknown size',screen(),flush=True)
assert any('Size unknown' in t for t in screen())
tap('Active')
tap('retry.mp4')
tap('Cancel download')
tap('Cancel download')
time.sleep(2)
assert 'retry.mp4' not in screen()
print('PASS 404, retry, no length and cancellation',flush=True)
