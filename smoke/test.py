import http.server, threading, time, subprocess, re
from pathlib import Path
pkg='np.com.santoshkumaradhikari.browser'
page='OK'
sample=Path('/tmp/sample.mp4').read_bytes()
release=threading.Event()
events=[]
class Handler(http.server.BaseHTTPRequestHandler):
 def log_message(self,*args): pass
 def do_GET(self):
  events.append(self.path)
  if self.path=='/sample.mp4':
   self.send_response(200)
   self.send_header('Content-Type','video/mp4')
   self.send_header('Content-Disposition','attachment; filename="sample.mp4"')
   self.send_header('Content-Length',str(len(sample)))
   self.end_headers()
   try:
    step=len(sample)//100
    for index in range(0,len(sample),step):
     self.wfile.write(sample[index:index+step])
     self.wfile.flush()
     if index<step*80:release.wait(.95)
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
adb('shell','am','start','-W','-a','android.intent.action.VIEW','-d','http://127.0.0.1:8123/sample.mp4','-n',pkg+'/.BrowserActivity')
time.sleep(7)
import xml.etree.ElementTree as ET
def tap(label):
 for n in range(6):
  adb('shell','uiautomator','dump','/sdcard/ui.xml')
  nodes=list(ET.fromstring(adb('shell','cat','/sdcard/ui.xml')).iter('node'))
  if any("Launcher isn't responding" in x.get('text','') for x in nodes):
   for x in nodes:
    if x.get('text')=='Close app':
     l,t,r,b=map(int,re.findall('[0-9]+',x.get('bounds')))
     adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
   time.sleep(2)
   continue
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
 for attempt in range(5):
  adb('shell','uiautomator','dump','/sdcard/ui.xml')
  nodes=list(ET.fromstring(adb('shell','cat','/sdcard/ui.xml')).iter('node'))
  texts=[n.get('text') for n in nodes if n.get('text')]
  if not any("Launcher isn't responding" in x for x in texts): return texts
  for x in nodes:
   if x.get('text')=='Close app':
    l,t,r,b=map(int,re.findall('[0-9]+',x.get('bounds')))
    adb('shell','input','tap',str((l+r)//2),str((t+b)//2))
  time.sleep(2)
 raise AssertionError(texts)
first=screen()
print('Progress',first,flush=True)
assert 'sample.mp4' in first and any('Downloading' in t and '%' in t for t in first)
time.sleep(3)
second=screen()
print('Progress',second,flush=True)
assert first!=second and any(' / ' in t for t in second)
release.set()
waitfor(lambda:any('Saved' in t for t in screen()),25)
print('Saved',screen(),flush=True)
tap('sample.mp4')
time.sleep(3)
assert 'NativePlayback' in adb('shell','dumpsys','activity','activities')
sessions=adb('shell','dumpsys','media_session')
print([x for x in sessions.splitlines() if 'PlaybackState' in x or 'Nepal Browser' in x][:10],flush=True)
assert 'Nepal Browser native video' in sessions and re.search('state=(?:PLAYING|3)',sessions,re.I)
print('PASS local native playback',flush=True)
for control,expected in [('Subtitles (CC)','eng'),('Audio','nep'),('Quality','320 × 180')]:
 for attempt in range(5):
  adb('shell','input','tap',str(w//2),str(h//2))
  time.sleep(.2)
  adb('shell','uiautomator','dump','/sdcard/ui.xml')
  nodes=list(ET.fromstring(adb('shell','cat','/sdcard/ui.xml')).iter('node'))
  print('TRACK nodes',[(n.get('text'),n.get('bounds')) for n in nodes if n.get('text') or n.get('clickable')=='true'][:10],flush=True)
  x=next((x for x in nodes if x.get('text')=='Tracks'),None)
  if x is None: continue
  l,t,r,b=map(int,re.findall('[0-9]+',x.get('bounds')))
  tx,ty=str((l+r)//2),str((t+b)//2)
  adb('shell','input','tap',tx,ty)
  time.sleep(.4)
  if 'Subtitles (CC)' in screen():break
  adb('shell','input','tap',str(w//2),str(h//2))
  time.sleep(.35)
  adb('shell','input','tap',tx,ty)
  time.sleep(.55)
  if 'Subtitles (CC)' in screen():break
  adb('shell','input','tap',tx,ty)
  time.sleep(.4)
  if 'Subtitles (CC)' in screen():break
 else:raise AssertionError('no track selector')
 tap(control)
 choices=screen()
 print('TRACK',control,choices[:12],flush=True)
 assert 'Automatic' in choices,choices
 matches=[x for x in choices if expected in x or (control=='Subtitles (CC)' and x=='en') or (control=='Audio' and x.startswith('ne '))]
 assert matches, choices
 tap(matches[0])
 if control=='Subtitles (CC)':
  time.sleep(5)
  assert 'Nepal caption check' in screen(),screen()
  print('PASS caption rendered',flush=True)
adb('shell','input','keyevent','KEYCODE_HOME')
time.sleep(4)
assert pinned(),'native player did not enter PiP'
sessions=adb('shell','dumpsys','media_session')
assert 'Nepal Browser native video' in sessions and re.search('state=(?:PLAYING|3)',sessions,re.I)
print('PASS native player in PiP',flush=True)
adb('shell','am','force-stop',pkg)
server.shutdown()
server.server_close()
