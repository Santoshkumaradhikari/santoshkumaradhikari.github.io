import subprocess,time,re,xml.etree.ElementTree as ET
pkg="np.com.santoshkumaradhikari.browser"
def adb(*args):return subprocess.check_output(['adb','shell',*args],text=True,timeout=25)
def elements():
 for attempt in range(5):
  try:
   adb('rm','-f','/sdcard/ui.xml')
   adb('uiautomator','dump','/sdcard/ui.xml')
   nodes=list(ET.fromstring(adb('cat','/sdcard/ui.xml')).iter('node'))
   if nodes:return nodes
  except (ET.ParseError,subprocess.SubprocessError):pass
  time.sleep(2)
 raise AssertionError('UI not available')
def tap(key):
 for n in elements():
  if n.get('resource-id','').endswith('/'+key) or n.get('text','').lower()==key.lower():
   l,t,r,b=map(int,re.findall('[0-9]+',n.get('bounds')))
   print("WATCH tap",key,l,t,r,b,flush=True)
   if b<=t or r<=l or t>=h-70:
    adb('input','swipe',str(w//2),str(3*h//4),str(w//2),str(h//3),'380')
    time.sleep(1)
    return False
   adb('input','tap',str((l+r)//2),str((t+b)//2))
   time.sleep(2)
   return True
 return False
adb('am','force-stop',pkg)
adb('am','start','-W','-a','android.intent.action.VIEW','-d','https://m.youtube.com/watch?v=M7lc1UVf-VE','-n',pkg+'/.BrowserActivity')
time.sleep(14)
print('WATCH page',[(x.get('text') or x.get('content-desc'))[:55] for x in elements() if x.get('text') or x.get('content-desc')][:12])
def texts():
 return [x.get('text') for x in elements() if x.get('text')]
def choose(name):
 for attempt in range(3):
  if tap(name): return
 raise AssertionError((name,texts()[:18]))
w,h=map(int,re.findall(r'(\d+)x(\d+)',adb('wm','size'))[-1])
choose('b_menu')
choose('Play a YouTube link')
snapshot=texts()
print('WATCH dialog',snapshot[:8],flush=True)
assert any('YouTube video link' in text for text in snapshot),snapshot[:8]
field=next(n for n in elements() if n.get('class')=='android.widget.EditText')
l,t,r,b=map(int,re.findall('[0-9]+',field.get('bounds')))
adb('input','tap',str((l+r)//2),str((t+b)//2))
time.sleep(1)
adb('input','text','M7lc1UVf-VE')
time.sleep(1)
print('WATCH entered',texts()[:8],flush=True)
choose('OPEN PLAYER')
time.sleep(21)
assert 'WatchPlayer' in adb('dumpsys','activity','activities')
print('WATCH embedded',texts()[:10],flush=True)
if not tap('Play'): adb('input','tap',str(w//2),str(h//2))
time.sleep(7)
states=texts()
print('WATCH state',states[:12],flush=True)
if 'Playing' in states:
 choose('PIP')
 time.sleep(5)
 lines=adb('dumpsys','activity','activities').splitlines()
 print('WATCH pinned',any('mode=pinned' in line and pkg in line for line in lines),flush=True)
else:
 adb('input','keyevent','KEYCODE_BACK')
 time.sleep(2)
 assert 'WatchPlayer' not in adb('dumpsys','activity','activities')
 print('PASS return to original tab',flush=True)
