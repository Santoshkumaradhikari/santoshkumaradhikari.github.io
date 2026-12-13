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
 assert any(x in labels for x in ['YouTube app · Tap You','YouTube app','Chrome','Chrome Beta','Samsung Internet','Brave','Firefox','Opera','Edge'])
 choose('Cancel')
 print('PASS installed app chooser and cancel',flush=True)
openurl('https://m.youtube.com/feed/library')
choose('b_menu')
choose('YouTube Library · Sign in')
verify()
openurl('https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fm.youtube.com%2Ffeed%2Flibrary')
verify()
print('PASS library sign-in redirect',flush=True)

for label,expected in [('YouTube app · Tap You','com.google.android.youtube'),('Chrome','com.android.chrome')]:
 openurl('https://m.youtube.com/feed/library')
 choose('b_menu')
 choose('YouTube Library · Sign in')
 labels=texts()
 print('LIBRARY destinations',labels,flush=True)
 if not any(x.startswith(label) for x in labels):
  print('LIBRARY no launcher for',label,flush=True)
  continue
 choose(next(x for x in labels if x.startswith(label)))
 time.sleep(5)
 state=adb('dumpsys','activity','activities')
 current=[line for line in state.splitlines() if 'topResumedActivity' in line or 'mResumedActivity' in line]
 print('LIBRARY foreground',current[:1],flush=True)
 if any('GrantPermissionsActivity' in line for line in current):
  visible=[line for line in state.splitlines() if ('Hist  #' in line or 'mLastPausedActivity' in line) and expected+'/' in line]
  print('LIBRARY app below permission UI',visible[:2],flush=True)
  assert visible and any(('YouTube' if 'youtube' in expected else 'Chrome') in x for x in texts()),current
  adb('am','force-stop',expected)
 else:assert any(expected in line for line in current),current
 print('PASS handoff to '+label,flush=True)
