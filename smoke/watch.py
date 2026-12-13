import subprocess,time,re,xml.etree.ElementTree as ET
pkg="np.com.santoshkumaradhikari.browser"
def adb(*args):return subprocess.check_output(['adb','shell',*args],text=True,timeout=25)
def elements():
 adb('uiautomator','dump','/sdcard/ui.xml')
 return list(ET.fromstring(adb('cat','/sdcard/ui.xml')).iter('node'))
def tap(key):
 for n in elements():
  if n.get('resource-id','').endswith('/'+key) or n.get('text')==key:
   l,t,r,b=map(int,re.findall('[0-9]+',n.get('bounds')))
   adb('input','tap',str((l+r)//2),str((t+b)//2))
   time.sleep(2)
   return True
 return False
adb('am','force-stop',pkg)
adb('am','start','-W','-a','android.intent.action.VIEW','-d','https://m.youtube.com/watch?v=M7lc1UVf-VE','-n',pkg+'/.BrowserActivity')
time.sleep(14)
print('WATCH page',[(x.get('text') or x.get('content-desc'))[:55] for x in elements() if x.get('text') or x.get('content-desc')][:12])
if not tap('Play'):
 w,h=map(int,re.findall(r'(\d+)x(\d+)',adb('wm','size'))[-1])
 adb('input','tap',str(w//2),str(h//5))
time.sleep(6)
if tap('b_menu') and tap('Try native YouTube playback (experimental)'):
 time.sleep(13)
 print('WATCH native activity', 'NativePlayback' in adb('dumpsys','activity','activities'))
 print('WATCH native session', 'Nepal Browser native video' in adb('dumpsys','media_session'))
else:print('WATCH eligible menu item unavailable')
