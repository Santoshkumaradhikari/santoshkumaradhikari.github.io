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
def texts():
 return [x.get('text') for x in elements() if x.get('text')]
def choose(name):
 for attempt in range(3):
  if tap(name): return
 raise AssertionError((name,texts()[:18]))
w,h=map(int,re.findall(r'(\d+)x(\d+)',adb('wm','size'))[-1])

def openurl(address):
 adb('am','force-stop',pkg)
 adb('am','start','-W','-a','android.intent.action.VIEW','-d',address,'-n',pkg+'/.BrowserActivity')
 time.sleep(10)
def verify():
 labels=texts()
 print('LIBRARY',labels[:11],flush=True)
 assert 'Open YouTube Library' in labels,labels[:10]
 assert not any('does not let anyone' in x for x in labels)
 if any('Enable YouTube' in x for x in labels):
  choose('OK')
  print('PASS handled no installed apps',flush=True)
  return
 assert any('Your account stays' in x for x in labels),labels
 assert any(x in labels for x in ['YouTube app','Chrome','Chrome Beta','Samsung Internet','Brave','Firefox','Opera','Edge'])
 choose('Cancel')
 print('PASS installed app chooser and cancel',flush=True)
yt='com.google.android.youtube'
print('LIBRARY package',adb('pm','path',yt),flush=True)
for url in ['https://www.youtube.com/feed/library','https://www.youtube.com/feed/you','https://m.youtube.com/feed/library','https://www.youtube.com/']:
 adb('am','force-stop',yt)
 adb('am','force-stop','com.android.chrome')
 print('LIBRARY testing',url,adb('am','start','-W','-a','android.intent.action.VIEW','-d',url,'-p',yt)[:240],flush=True)
 time.sleep(4)
 print('LIBRARY result',[x for x in adb('dumpsys','activity','activities').splitlines() if 'topResumedActivity' in x][:1],flush=True)
adb('am','force-stop','com.android.chrome')
openurl('https://m.youtube.com/feed/library')
choose('b_menu')
choose('YouTube Library · Sign in')
choose('Chrome')
time.sleep(4)
lines=adb('dumpsys','activity','activities').splitlines()
print('LIBRARY chrome',[x for x in lines if 'topResumedActivity' in x or 'https://www.youtube.com/' in x][:4],flush=True)
assert any('topResumedActivity' in x and 'com.android.chrome' in x for x in lines)
print('PASS Chrome',flush=True)
