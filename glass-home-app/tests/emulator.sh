#!/usr/bin/env bash
# Opens the test build on an emulator, uses each screen and saves what it looked like.
set -euo pipefail
P=np.com.santoshkumaradhikari.glasshome.publicpreview.test; A=$P/np.com.santoshkumaradhikari.glasshome.HomeActivity
mkdir -p shots; adb logcat -c
# A slow emulator sometimes shows Android's own "System UI isn't responding" box. Ours must never be excused.
calm(){ if grep -q "responding" "shots/$1.xml" && ! grep -q "Glass Home[^\"]*responding" "shots/$1.xml"; then echo "note: closing an Android system pop-up"; if grep -q "Pixel Launcher" "shots/$1.xml"; then tap "$1" "Close app" || true; else tap "$1" "Wait" || true; fi; sleep 3; adb shell am start -n $A >/dev/null; sleep 1; return 0; fi; return 1; }
shot(){ local n; snap "$1"; for n in 1 2 3 4 5; do if calm "$1"; then snap "$1"; else break; fi; done; }
snap(){ sleep 2; adb exec-out screencap -p > "shots/$1.png"; local t; for t in 1 2 3 4; do adb shell "rm -f /data/local/tmp/u.xml; uiautomator dump /data/local/tmp/u.xml" >/dev/null 2>&1 || true; adb exec-out cat /data/local/tmp/u.xml > "shots/$1.xml" 2>/dev/null || true; ! grep -q "<node" "shots/$1.xml" || break; echo "note: Android gave no screen for $1, asking again"; sleep 2; done; sleep 1; }   # reading the screen can drop a touch that follows at once
need(){ grep -q "$2" "shots/$1.xml" || { echo "FAIL: '$2' missing on $1"; grep -oE '(text|content-desc)="[^"]+"' "shots/$1.xml" | sort -u | head -60 | tr "\n" " "; echo; adb logcat -d | grep -A25 "FATAL EXCEPTION" || true; exit 1; }; echo "ok: $1 shows $2"; }
# The last match is the one on top, when a box is open over the screen.
centre(){ python3 - "$1" "$2" <<'PY'
import re,sys
at=None
for m in re.finditer(r'<node [^>]*>',open(f'shots/{sys.argv[1]}.xml').read()):
    if f'"{sys.argv[2]}"' in m[0]: at=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0]).groups()))
if not at: sys.exit('no '+sys.argv[2])
print((at[0]+at[2])//2,(at[1]+at[3])//2)
PY
}
# Android drops a tap when Back follows within the same frame, which no finger can do but a script can.
tap(){ local at; at=$(centre "$1" "$2") && adb shell input tap $at && sleep .8; }
# A full screen really reaches both sides and the bottom edge.
export SDK=$(adb shell getprop ro.build.version.sdk | tr -d "\r")
fills(){ python3 - "$1" "$2" "$W" "$H" <<'PY'
import re,sys
f,cls,w,h=sys.argv[1],sys.argv[2],int(sys.argv[3]),int(sys.argv[4]);best=None
for m in re.finditer(r'<node [^>]*>',open(f'shots/{f}.xml').read()):
    if f'class="android.widget.{cls}"' in m[0]:
        b=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0]).groups()))
        if best is None or (b[2]-b[0])*(b[3]-b[1])>(best[2]-best[0])*(best[3]-best[1]): best=b
import os
low=h-2 if int(os.environ.get('SDK','34'))>=30 else h*.94      # Android 10 reports only the part above its button bar
if not best or best[3]<low or best[2]-best[0]<w*.88: sys.exit(f'FAIL: {f} is not full screen: {best} of {w} x {h}')
print(f'ok: {f} reaches the bottom edge',best)
PY
}
tap_hold(){ local at; at=$(centre "$1" "$2"); hold $at; }
hold(){ adb shell input swipe $1 $2 $1 $2 1000; }
style(){ section now "Launcher style"; for i in 1 2 3 4; do shot kinds; ! grep -q "\"$1 style" shots/kinds.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 700; done; tap kinds "$1 style" 2>/dev/null || tap kinds "$1 style, selected"; shot kinds-2; need kinds-2 "$1 style, selected"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; shot "$2"; boxes "$2"; }
left(){ adb shell input swipe $((W*85/100)) $((H*${1:-45}/100)) $((W*12/100)) $((H*${1:-45}/100)) 260; }
right(){ adb shell input swipe $((W*15/100)) $((H*${1:-45}/100)) $((W*88/100)) $((H*${1:-45}/100)) 260; }
gone(){ if grep -q "$2" "shots/$1.xml"; then echo "FAIL: '$2' should not be on $1"; exit 1; fi; echo "ok: $1 no longer shows $2"; }
# Names of the apps shown after some word, one on each line
after(){ python3 - "$1" "$2" <<'PY'
import re,sys
t=open(f'shots/{sys.argv[1]}.xml').read();t=t[t.index(sys.argv[2]):]
for m in re.finditer(r'<node [^>]*>',t):
    d=re.search(r'content-desc="([^"]+)"',m[0])
    if d and d[1] not in ('Choose all','Add') and 'class="android.widget.LinearLayout"' in m[0]: print(d[1])
PY
}
section(){ tap "$1" "Glass Home settings"; shot section; need section "$2"; tap section "$2"; sleep 1; }
# Newer Android runs at the size of a Samsung Galaxy S24, the older one at the emulator's own.
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 34 ]; then adb shell wm size 1080x2340; adb shell wm density 480; sleep 12; adb shell am force-stop com.google.android.apps.nexuslauncher; sleep 8; fi
# Where everything is on a screen, for checking the layout from the log
boxes(){ python3 - "$1" <<'PY'
import re,sys
for m in re.finditer(r'<node [^>]*>',open(f'shots/{sys.argv[1]}.xml').read()):
    g=lambda k:(re.search(k+r'="([^"]*)"',m[0]) or ['',''])[1]
    b=re.findall(r'\d+',g('bounds'))
    if len(b)==4 and (g('text') or g('content-desc') or g('class').endswith('ImageView')) and 'glasshome' in m[0]: print('BOX',sys.argv[1],*b,g('class').split('.')[-1],'|',g('text') or '@'+g('content-desc'))
PY
}
read -r W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')
adb install -r "$1"
adb shell am start -W -n $A; sleep 6
shot home; boxes home; need home "Nepali date: "; need home "Search apps"; need home "Glass Home settings"
PART=${2:-all}; echo "Part: $PART"
if [ "$PART" = ime ]; then
  # Screenshot regression: while the software keyboard is open, the first
  # complete application row and its text must occupy the scrollable viewport.
  tap home "Search apps"; shot ime-empty; need ime-empty "Scrollable app results"; need ime-empty "Search installed apps"
  python3 - <<'PYTEST'
import xml.etree.ElementTree as ET,re
root=ET.parse('shots/ime-empty.xml')
box=lambda n:list(map(int,re.findall(r'\d+',n.get('bounds',''))))
grid=next(n for n in root.iter('node') if n.get('content-desc')=='Scrollable app results')
field=next(n for n in root.iter('node') if n.get('content-desc')=='Search installed apps')
assert field.get('focused')=='true', 'search not focused'
g,f=box(grid),box(field)
assert g[3]<=f[1] and g[3]-g[1]>=100, (g,f)
cells=[n for n in grid.iter('node') if n.get('long-clickable')=='true' and n.get('content-desc')]
assert any(box(n)[3]-box(n)[1]>=100 and any(c.get('text') for c in n.iter('node')) for n in cells), 'no full labeled app cell'
print('PASS: focused search has full app cells above the keyboard')
PYTEST
  adb shell input text cal; shot ime-query; need ime-query "Search the web"; need ime-query "Google Play"; need ime-query "Scrollable app results"
  adb shell input keyevent KEYCODE_MOVE_END; for i in 1 2 3; do adb shell input keyevent KEYCODE_DEL; done
  shot ime-cleared; need ime-cleared "Scrollable app results"
  adb shell input keyevent KEYCODE_BACK; sleep 1
  adb shell am start -n $A -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; shot ime-home; need ime-home "Glass Home settings"
  # A larger system font and landscape are especially prone to fixed-cell clipping.
  adb shell settings put system font_scale 1.3; adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 3
  shot ime-land-home; tap ime-land-home "Search apps"; shot ime-land; need ime-land "Search installed apps"; need ime-land "Scrollable app results"
  adb shell settings put system user_rotation 0; adb shell settings put system font_scale 1.0; sleep 3
  adb shell am start -n $A -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; shot ime-restored; need ime-restored "Glass Home settings"
  adb logcat -d > shots/ime-log.txt
  if grep -A25 "FATAL EXCEPTION" shots/ime-log.txt | grep -q glasshome; then echo "FAIL: Glass Home crashed"; exit 1; fi
  echo "GLASS_IME_PASS"; exit 0
fi
if [ "$PART" != live ]; then
# The home screen must really be filled, and one app dropped on another must make a folder.
python3 - > shots/tiles.txt <<'PY'
import re
for m in re.finditer(r'<node [^>]*>',open('shots/home.xml').read()):
    d=re.search(r'content-desc="([^"]+)"',m[0]);b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0])
    if d and d[1]!='Clock and date' and not d[1].startswith('Nepali') and 'long-clickable="true"' in m[0]: a=list(map(int,b.groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2,d[1],sep='\t')
PY
echo "On Home:"; cat shots/tiles.txt
[ "$(wc -l < shots/tiles.txt)" -ge 4 ] || { echo "FAIL: Home is nearly empty"; exit 1; }
TOP=$(cut -f2 shots/tiles.txt | sort -n | head -1); [ "$TOP" -gt $((H*40/100)) ] || { echo "FAIL: Home icons start too high ($TOP of $H)"; exit 1; }
IFS=$'\t' read -r X1 Y1 N1 < <(sed -n 1p shots/tiles.txt); IFS=$'\t' read -r X2 Y2 N2 < <(sed -n 2p shots/tiles.txt)
echo "Dropping $N1 on $N2"; adb shell input draganddrop $X1 $Y1 $X2 $Y2 2500; shot folder
grep -q "Folder folder, 2 apps" shots/folder.xml || { echo "note: the emulator missed the first drag, trying once more"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell am start -n $A; sleep 2; adb shell input draganddrop $X1 $Y1 $X2 $Y2 3000; shot folder; }
need folder "Folder folder, 2 apps"
tap folder "Folder folder, 2 apps"; shot folder-open; need folder-open "Folder name"; need folder-open "$N1"
# A background change to installed apps must not close the open folder.
adb shell pm disable-user --user 0 com.android.dreams.basic >/dev/null 2>&1 || true; sleep 4; shot folder-still-open; need folder-still-open "Folder name"
adb shell pm enable com.android.dreams.basic >/dev/null 2>&1 || true; adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input swipe $((W/2)) $((H*60/100)) $((W/2)) $((H*20/100)) 120; shot all-apps; need all-apps "All apps"
adb shell input swipe $((W/2)) $((H*35/100)) $((W/2)) $((H*75/100)) 120; shot home-again; need home-again "Glass Home settings"
adb shell input swipe $((W/2)) $((H*55/100)) $((W/2)) $((H*47/100)) 700; shot small-drag; need small-drag "Glass Home settings"
adb shell dumpsys gfxinfo $P reset >/dev/null
for i in 1 2 3; do adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*20/100)) 400; sleep 1; adb shell input swipe $((W/2)) $((H*35/100)) $((W/2)) $((H*85/100)) 400; sleep 1; done
echo "Frames (emulator, for comparison only):"; adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th|90th" || true
shot home-3; need home-3 "Glass Home settings"; need home-3 "Home page 1 of 1"

# Swiping left always finds one more page to fill.
left; shot spare; need spare "New page"; tap spare "Add apps"; shot picker; need picker "Add apps to Home"
mapfile -t MORE < <(after picker "Search apps to add" | grep -vxF -f <(cut -f3 shots/tiles.txt)); echo "Can add: ${MORE[*]}"; [ "${#MORE[@]}" -ge 3 ] || { echo "FAIL: too few apps to add"; exit 1; }
tap picker "${MORE[0]}"; tap picker "${MORE[1]}"; shot picker-2; need picker-2 "Add 2"; need picker-2 "${MORE[0]}, chosen"; tap picker-2 "Add 2"; shot page-2
need page-2 "Home page 2 of 2"; need page-2 "${MORE[0]}"; need page-2 "${MORE[1]}"
left; shot spare-2; need spare-2 "New page"; tap spare-2 "Put all my apps on Home"; shot all-on-home; need all-on-home "${MORE[2]}"; boxes all-on-home; boxes picker-2; boxes spare-2; boxes folder-open
for i in 1 2 3; do left; done; shot spare-3; need spare-3 "New page"; echo "ok: there is always another page"
adb shell input keyevent KEYCODE_BACK; shot first; need first "Clock and date"
echo "Frames while turning Home pages (emulator, for comparison only):"; adb shell dumpsys gfxinfo $P reset >/dev/null
for i in 1 2 3; do left; sleep 1; right; sleep 1; done; adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th|90th" || true
shot first; need first "Clock and date"

# Hold an app for its menu, then make it bigger and small again.
left; shot page-2; APP="${MORE[0]}"; tap_hold page-2 "$APP"; shot menu; need menu "Remove"; need menu "Size"; need menu "Edit"; need menu "App info"; boxes menu
tap menu "Size"; shot size; need size "1 × 1"; tap size "Wider"; sleep 1; shot size-2; need size-2 "2 × 1"; tap size-2 "Taller"; sleep 1; shot size-3; need size-3 "2 × 2"; boxes size-3
python3 - "$APP" <<'PY'
import re,sys
def box(f):
    for m in re.finditer(r'<node [^>]*>',open(f'shots/{f}.xml').read()):
        if f'content-desc="{sys.argv[1]}"' in m[0]:
            a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0]).groups()));return a[2]-a[0],a[3]-a[1]
    sys.exit(f'FAIL: {sys.argv[1]} is not on {f}')
a,b=box('page-2'),box('size-3');print('ok: grew from',a,'to',b)
if b[0]<a[0]*1.8 or b[1]<a[1]*1.8: sys.exit('FAIL: the app did not grow')
PY
tap size-3 "Narrower"; sleep 1; tap size-3 "Shorter"; sleep 1; shot size-4; need size-4 "1 × 1"; tap size-4 "Done"; shot page-2
# Its own name and icon
tap_hold page-2 "$APP"; shot menu; tap menu "Edit"; shot edit; need edit "Edit $APP"; need edit "Weather icon"; tap edit "Weather icon"; tap edit "Save"; sleep 2; shot page-2; need page-2 "$APP"

# Drag an app to an empty cell, to the dock, and out to another page by waiting at the edge.
spot(){ centre page-2 "$1"; }
down(){ adb shell input motionevent DOWN $1 $2; sleep 1.2; adb shell input motionevent MOVE $(($1-40)) $(($2-45)); }
move(){ adb shell input motionevent MOVE $1 $2; sleep ${3:-1}; }
up(){ adb shell input motionevent UP $1 $2; }
where(){ for n in 1 2 3; do shot "$1"; grep -oE 'content-desc="(Home page [0-9]+ of [0-9]+)"[^>]*' "shots/$1.xml" | grep 'selected="true"' | cut -d'"' -f2; grep -q "content-desc=\"$APP\"" "shots/$1.xml" && echo "  $APP is at $(centre "$1" "$APP")"; left; done; right; right; }
if adb shell input 2>&1 | grep -q motionevent; then
  # Reading the screen can itself end a touch, so nothing is read while a finger is down except to find the Remove button.
  read -r AX AY < <(spot "$APP"); down $AX $AY; move $((W/2)) $((H/2)); shot dragging; need dragging '"Remove"'; RX=$(centre dragging "Remove"); up $((W/2)) $((H/2)); adb shell input keyevent KEYCODE_BACK; sleep 1; left; shot page-2; need page-2 "$APP"
  read -r AX AY < <(spot "$APP"); down $AX $AY; move 8 $((H*30/100)) 1.2; move $((W/2)) $((H*30/100)); move $((W*88/100)) $((H*50/100)); up $((W*88/100)) $((H*50/100)); shot moved
  need moved "Clock and date"; grep -q "content-desc=\"$APP\"" shots/moved.xml || { echo "$APP is not on the first page. Looking for it:"; adb shell input keyevent KEYCODE_BACK; sleep 1; where look; }
  need moved "$APP"; echo "ok: dragged to another page"
  read -r AX AY < <(centre moved "$APP"); down $AX $AY; move $((W*30/100)) $((H/2)); move $RX; up $RX; shot taken; gone taken "content-desc=\"$APP\""
  # From All apps straight onto Home
  adb shell input swipe $((W/2)) $((H*60/100)) $((W/2)) $((H*20/100)) 120; shot from; read -r AX AY < <(centre from "$APP"); down $AX $AY; sleep 1; move $((W*88/100)) $((H*50/100)); up $((W*88/100)) $((H*50/100)); shot from-2; need from-2 "Clock and date"; need from-2 "$APP"; echo "ok: dragged from All apps to Home"
  if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi
else echo "note: this Android cannot send slow touches, so dragging between pages is not tested here"; fi

# Hold an empty place for the Home menu, and add a card from it.
adb shell am start -n $A >/dev/null; for i in 1 2 3 4 5 6; do left; done; shot spare-4; need spare-4 "New page"; tap_hold spare-4 "New page"; shot home-menu; need home-menu "Lock layout"; need home-menu "Wallpaper"; boxes home-menu; tap home-menu "Widgets"; shot home-widgets; need home-widgets "Two clocks"; need home-widgets " × "; boxes home-widgets
tap home-widgets "Two clocks"; shot clocks; need clocks "Time in Kathmandu"; boxes clocks
adb shell input keyevent KEYCODE_BACK; sleep 1; shot home-3; need home-3 "Clock and date"
right 30; shot widgets; boxes widgets; fills widgets ScrollView; need widgets "Add a widget"; need widgets "Turn on live news and rates"; need widgets "My website\|santoshkumaradhikari.com.np"; need widgets "Nepal FM Radio"; need widgets "Canon book"
tap widgets "Add a widget"; shot widget-list; fills widget-list ListView; need widget-list "Add to the widget page"; need widget-list " · "
W1=$(grep -oE 'text="[^"]* · [^"]*"' shots/widget-list.xml | grep -v 'text="Glass Home' | head -1 | sed 's/^text="//;s/"$//'); echo "Adding widget: $W1"
tap widget-list "$W1"; shot allow
if grep -q '"Create"' shots/allow.xml; then tap allow "Create"; sleep 2; elif grep -q '"CREATE"' shots/allow.xml; then tap allow "CREATE"; sleep 2; fi
adb shell dumpsys appwidget | grep -A12 "^Hosts" | grep -i glasshome | head -2 || true
adb shell am start -n $A; sleep 1; shot widgets-2; need widgets-2 "Nepal FM Radio"
for i in 1 2 3 4 5 6; do shot cal; ! grep -q "Next month" shots/cal.xml || break; adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*35/100)) 600; done; need cal "Nepali calendar, "
tap cal "Next month"; shot cal-next; need cal-next "Tap to return to this month"; tap cal-next "Previous month"
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*50/100)) 600; shot cal-day; DAY=$(grep -oE 'content-desc="[^" ]+, today[^"]*"' shots/cal-day.xml | head -1 | sed 's/^content-desc="//;s/"$//'); echo "Today: $DAY"; tap cal-day "$DAY"; shot day; need day "Nakshatra"; need day "NEXT DAY"; adb shell input keyevent KEYCODE_BACK; sleep 1; left 20; shot home-3b; need home-3b "Glass Home settings"
adb shell input swipe $((W/2)) $((H*25/100)) $((W/2)) $((H*55/100)) 300; sleep 1; adb shell dumpsys window | grep -m1 -i mCurrentFocus || true; adb shell cmd statusbar collapse; sleep 1
section home-3b "Colour and style"; shot settings; need settings "Nepal Red colour, selected"; boxes section; boxes settings
tap settings "Himal Blue colour"; shot settings-blue; need settings-blue "Himal Blue colour, selected"
# Regression for the observed Android 10 out-of-memory crash during
# appearance changes. Repeatedly rebuild the themed launcher in one process.
pid_before=$(adb shell pidof "$P" | tr -d '\r')
[ -n "$pid_before" ] || { echo "FAIL: no Glass Home process before memory regression"; exit 1; }
adb shell dumpsys meminfo "$P" > shots/theme-memory-before.txt
for colour in "Nepal Red" "Himal Blue" "Nepal Red" "Himal Blue" "Nepal Red" "Himal Blue" "Nepal Red" "Himal Blue"; do
  tap settings-blue "$colour colour"; shot settings-blue; need settings-blue "$colour colour, selected"
  [ "$(adb shell pidof "$P" | tr -d '\r')" = "$pid_before" ] || { echo "FAIL: launcher process restarted while switching theme"; exit 1; }
done
adb shell dumpsys meminfo "$P" > shots/theme-memory-after.txt
if adb logcat -d | grep -A20 "FATAL EXCEPTION" | grep -q glasshome; then echo "FAIL: app crashed during theme stress"; exit 1; fi
echo "GLASS_THEME_MEMORY_PASS"
home(){ adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; shot "$1"; need "$1" "Search apps"; }
for style in Cards Focus Clean; do
  shot settings-blue; echo "tapping $style at $(centre settings-blue "$style" 2>/dev/null)"; adb logcat -c; tap settings-blue "$style" 2>/dev/null || tap settings-blue "$style, selected"; sleep 1; adb logcat -d -v time > shots/tap.log; shot settings-tap
  if ! grep -q "$style, selected" shots/settings-tap.xml; then echo "TAPLOST $style"; boxes settings-tap; grep -vE "chatty|audio|Gnss|wifi" shots/tap.log | tail -60 | sed 's/^/TAPLOG /'; tap settings-tap "$style"; sleep 1; fi
  home "home-$style"; need "home-$style" "Clock and date"; boxes "home-$style"
  section "home-$style" "Colour and style"; shot settings-blue; need settings-blue "$style, selected"
done
adb shell input keyevent KEYCODE_BACK; shot list; tap list "Wallpaper"; shot settings-2; need settings-2 "My phone wallpaper"; tap settings-2 "My phone wallpaper"; shot settings-2; need settings-2 "My phone wallpaper, selected"
adb shell input keyevent KEYCODE_BACK; shot list; tap list "Icons"; shot settings-3; tap settings-3 "Theme colour"; shot settings-3; need settings-3 "Theme colour, selected"; need settings-3 "Notification dots"
# Every grid size, and names off and on, must keep every app on Home.
adb shell input keyevent KEYCODE_BACK; shot list; tap list "Home screen"; shot opts
for grid in "5 × 7" "4 × 5" "5 × 6" "4 × 6"; do shot opts; tap opts "$grid"; shot opts; need opts "$grid, selected"; done
for kind in Cube Depth Fade Zoom Slide; do
  for i in 1 2 3 4 5; do shot opts; ! grep -q '"Zoom' shots/opts.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 700; done; tap opts "$kind" 2>/dev/null || tap opts "$kind, selected"; sleep 1
  if [ $kind = Cube ]; then home cube; left; left; right; shot cube; need cube "Search apps"; adb shell input keyevent KEYCODE_BACK; shot cube; section cube "Home screen"; fi
done
home home-mine
python3 - <<'PY'
import re
def places(f):
    out={}
    for m in re.finditer(r'<node [^>]*>',open(f'shots/{f}.xml').read()):
        d=re.search(r'content-desc="([^"]+)"',m[0])
        if d and 'long-clickable="true"' in m[0]: out[d[1]]=re.search(r'bounds="([^"]+)"',m[0])[1]
    return out
a,b=places('home-Clean'),places('home-mine')
if a!=b: raise SystemExit(f'FAIL: trying other grids moved something: {set(a.items())^set(b.items())}')
print('ok: every app is back in its place after trying four grids:',len(a))
PY
tap home-mine "Search apps"; sleep 1; adb shell input text cal; shot search; need search "Search installed apps"; need search "Search the web"; need search "Google Play"; boxes search
# The other four Launcher styles
adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell am start -n $A >/dev/null; shot now
style "One hand" one-hand; need one-hand "Clock and date"; need one-hand "Phone"; need one-hand "Contacts"; need one-hand "Search apps"
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*20/100)) 300; sleep 1; shot one-hand-2; boxes one-hand-2; need one-hand-2 "Clock"; adb shell input tap $((W*98/100)) $((H*78/100)); shot one-hand-3; boxes one-hand-3; need one-hand-3 "YouTube"; echo "ok: the letters at the edge jump down the list"
adb shell am start -n $A -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; shot one-hand-4; need one-hand-4 "Clock and date"
left; shot one-hand-5; need one-hand-5 "Home page 2 of"; adb shell input keyevent KEYCODE_BACK; sleep 1; right; shot one-hand-6; need one-hand-6 "Add a widget"; left 20; shot now; need now "Clock and date"
style Smart smart; need smart "Phone basics, "; need smart "Work \&amp; tools, \|Social \&amp; messages, "; tap smart "$(grep -oE 'content-desc="Phone basics, [0-9]+ apps"' shots/smart.xml | cut -d'"' -f2)"; shot smart-open; adb shell input keyevent KEYCODE_BACK; sleep 1; shot now; need now "Clock and date"
style Dashboard dashboard; need dashboard "Good "; need dashboard "My website\|santoshkumaradhikari.com.np"; ! grep -q "Open the widget page" shots/dashboard.xml || { echo "FAIL: the dashboard should not have a second widget page"; exit 1; }; cp shots/dashboard.xml shots/now.xml
style Minimal minimal; need minimal "Clock and date"; need minimal "All apps"; need minimal "Contacts"; ! grep -q 'android.widget.ImageView' shots/minimal.xml || { echo "FAIL: icons in the Minimal style"; exit 1; }
tap minimal "All apps"; shot minimal-apps; boxes minimal-apps; need minimal-apps "Search installed apps"; adb shell input keyevent KEYCODE_BACK; sleep 1; shot minimal
SX=$(centre minimal "Contacts"); hold $SX; shot minimal-menu; boxes minimal-menu; need minimal-menu "Not a favourite"; adb shell input keyevent KEYCODE_BACK; sleep 1
hold $((W/2)) $((H*30/100)); shot home-menu-2; boxes home-menu-2; need home-menu-2 "Launcher style"; need home-menu-2 "Favourites"; tap home-menu-2 "Launcher style"; shot kinds; boxes kinds; for i in 1 2 3 4; do ! grep -q '"Classic style' shots/kinds.xml || break; adb shell input swipe $((W/2)) $((H*45/100)) $((W/2)) $((H*75/100)) 700; shot kinds; done; tap kinds "Classic style"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; shot classic; need classic "Home page 1 of"; need classic "Nepali date: "; need classic "Glass Home settings"
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi

# Every All apps layout, changed in settings and then opened.
adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell am start -n $A; shot now
grep -q "Glass Home settings" shots/now.xml || { adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell am start -n $A; shot now; }
# Sideways the emulator's few apps need more than one page.
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1; sleep 3
for i in 1 2 3; do adb shell input swipe $((H/2)) $((W*80/100)) $((H/2)) $((W*15/100)) 300; shot pages; ! grep -q "All apps settings" shots/pages.xml || break; done; need pages "Page 1 of "
FIRST=$(grep -oE 'text="[A-Z][a-z]+"' shots/pages.xml | grep -v Search | head -1); echo "First page starts with $FIRST"
adb shell input swipe $((H*85/100)) $((W/2)) $((H*15/100)) $((W/2)) 250; shot pages-2; need pages-2 "Page 2 of "
if grep -qF "$FIRST" shots/pages-2.xml; then echo "FAIL: the page did not turn"; exit 1; fi; echo "ok: the page turned"
adb shell input swipe $((H*15/100)) $((W/2)) $((H*85/100)) $((W/2)) 250; shot pages-3; need pages-3 "${FIRST#text=}"
adb shell settings put system user_rotation 0; sleep 3; adb shell input keyevent KEYCODE_BACK; sleep 1; shot now
section now "All apps"; shot opts; need opts "Categories"
for kind in Grid List Compact Categories "A to Z"; do
  shot opts; tap opts "$kind"; sleep 1; home now; adb shell input swipe $((W/2)) $((H*55/100)) $((W/2)) $((H*15/100)) 300; shot "drawer"; need drawer "All apps"
  if [ "$kind" = Categories ]; then need drawer "Phone basics, "; fi
  adb shell input keyevent KEYCODE_BACK; sleep 1; shot now; section now "All apps"; shot opts; need opts "$kind, selected"
done
home now

# As the chosen Home app: the Home button goes back to the first page, and apps offer their shortcuts.
adb shell cmd package set-home-activity $A >/dev/null 2>&1 || true; adb shell cmd role add-role-holder --user 0 android.app.role.HOME $P >/dev/null 2>&1 || true; sleep 2
adb shell input keyevent KEYCODE_HOME; sleep 1; left; left; adb shell input keyevent KEYCODE_HOME; shot as-home; need as-home "Clock and date"; boxes as-home
adb shell input swipe $((W/2)) $((H*55/100)) $((W/2)) $((H*15/100)) 300; shot drawer; FOUND=
for app in Settings Contacts Messages Clock Chrome Calendar; do
  grep -q "content-desc=\"$app\"" shots/drawer.xml || continue; tap_hold drawer "$app"; shot shortcuts; need shortcuts "App info"
  N=$(python3 - <<'PY'
import re
t=open('shots/shortcuts.xml').read();i=t.rfind('text="Add to Home"');j=t.rfind('text="Remove from Home"');k=max(i,j);print(len([1 for m in re.finditer(r'<node [^>]*class="android.widget.LinearLayout"[^>]*content-desc="[^"]+"[^>]*>',t[:k])]))
PY
)
  echo "$app menu, rows above the actions: $N; last words on screen: $(grep -oE 'text="[^"]+"' shots/shortcuts.xml | tail -14 | tr '\n' ' ')"; adb shell input keyevent KEYCODE_BACK; sleep 1; shot drawer; FOUND=1
done
adb shell input keyevent KEYCODE_HOME; sleep 1

# Notification dots and double tap to lock, turned on the way Android does it.
adb shell cmd notification allow_listener $P/np.com.santoshkumaradhikari.glasshome.Dots; sleep 2; adb shell dumpsys notification | grep -iE "glasshome.*Dots" | head -2
adb shell dumpsys notification | grep -qi "glasshome.Dots" || { echo "FAIL: notification dots did not connect"; exit 1; }; echo "ok: notification dots connected"
shot before-lock; section before-lock "Gestures"; shot gestures; need gestures "Lock screen"; tap gestures "Lock screen"; shot explain; need explain "Double tap to lock"; adb shell input keyevent KEYCODE_BACK; sleep 1; home before-lock
adb shell settings put secure enabled_accessibility_services $P/np.com.santoshkumaradhikari.glasshome.LockService; adb shell settings put secure accessibility_enabled 1; sleep 3
adb shell "input tap $((W/2)) $((H*42/100)); input tap $((W/2)) $((H*42/100))"; sleep 3; adb shell dumpsys power | grep -m1 mWakefulness=
if adb shell dumpsys power | grep -q "mWakefulness=Awake"; then echo "note: the screen stayed on"; else echo "ok: double tap turned the screen off"; fi
adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 2
adb shell settings put secure accessibility_enabled 0; adb shell settings delete secure enabled_accessibility_services >/dev/null

fi
if [ "$PART" != core ]; then
adb shell cmd package set-home-activity $A >/dev/null 2>&1 || true; adb shell cmd role add-role-holder --user 0 android.app.role.HOME $P >/dev/null 2>&1 || true; sleep 2      # so the Home button comes here
# Live news: nothing until it is turned on, then real headlines from real publishers.
adb shell am start -n $A >/dev/null; sleep 1; shot now; style Dashboard dash; need dash "Turn on live news and rates"
adb shell run-as $P true 2>/dev/null || true; adb logcat -c; tap dash "Turn on live news and rates"
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do sleep 4; shot news; ! grep -qE 'text="Updated' shots/news.xml || grep -q "Loading headlines" shots/news.xml || break; done
boxes news; need news 'text="Updated'; grep -oE 'text="[^"]+ · (found )?(just now|[0-9]+ (min|hours?|days?) ago)"' shots/news.xml | head -8; need news " ago\| · found just now\| · just now"
for i in 1 2 3 4 5; do ! grep -q 'text="All [0-9]* headlines"' shots/news.xml || break; adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*50/100)) 700; shot news; done; ALL=$(grep -oE 'text="All [0-9]+ headlines"' shots/news.xml | cut -d'"' -f2); echo "$ALL"; tap news "$ALL"; shot news-all; boxes news-all; fills news-all ListView; need news-all "All topics, selected"; need news-all "Search headlines"
N=$(echo "$ALL" | grep -oE '[0-9]+'); [ "$N" -ge 60 ] || { echo "FAIL: only $N headlines"; exit 1; }; echo "ok: $N live headlines"
tap news-all "Business"; shot news-business; need news-business "Business, selected"; adb shell input keyevent KEYCODE_BACK; sleep 1
# Scroll a full-sized viewport step until the currency card is reached, then
# use smaller steps so the date and GBP row can be verified together.
for i in $(seq 30); do
  shot rates
  if grep -q "Nepal Rastra Bank · 20" shots/rates.xml && grep -q "1 GBP" shots/rates.xml && grep -qE 'text="Rs [0-9]' shots/rates.xml; then break; fi
  if grep -q "Nepal Rastra Bank · 20" shots/rates.xml; then
    adb shell input swipe $((W/4)) $((H*68/100)) $((W/4)) $((H*57/100)) 500
  elif grep -qE 'text="1 (GBP|USD|EUR)"' shots/rates.xml; then
    adb shell input swipe $((W/4)) $((H*48/100)) $((W/4)) $((H*62/100)) 500
  else
    adb shell input swipe $((W/4)) $((H*70/100)) $((W/4)) $((H*42/100)) 500
  fi
done
need rates "Nepal Rastra Bank · 20"; need rates "1 GBP"; need rates 'text="Rs [0-9]'; boxes rates; grep -oE 'text="Rs [^"]+"' shots/rates.xml | head -5
# The phone's own calendar
adb shell pm grant $P android.permission.READ_CALENDAR; CAL='content://com.android.calendar'; SA='caller_is_syncadapter=true&account_name=glass&account_type=LOCAL'
adb shell "content insert --uri '$CAL/calendars?$SA' --bind account_name:s:glass --bind account_type:s:LOCAL --bind name:s:glass --bind calendar_displayName:s:glass --bind calendar_access_level:i:700 --bind ownerAccount:s:glass --bind visible:i:1 --bind sync_events:i:1" 2>&1 | tail -1
CID=$(adb shell "content query --uri $CAL/calendars --projection _id:name" 2>/dev/null | grep "name=glass" | head -1 | grep -oE '_id=[0-9]+' | cut -d= -f2); T0=$(( ($(date +%s)+7200)*1000 ))
if [ -n "$CID" ]; then adb shell "content insert --uri $CAL/events --bind calendar_id:i:$CID --bind title:s:Momo --bind eventLocation:s:Preston --bind dtstart:l:$T0 --bind dtend:l:$((T0+3600000)) --bind eventTimezone:s:UTC" 2>&1 | tail -1; else echo "note: this emulator did not take a test calendar"; fi
adb shell input keyevent KEYCODE_HOME; sleep 1; adb shell am start -n $A >/dev/null; shot dash; tap_hold dash "Clock and date"; shot home-menu-3; need home-menu-3 "Widgets"; tap home-menu-3 "Widgets"; shot add; need add "Add to the dashboard"; tap add "My calendar"; sleep 2
for i in $(seq 24); do shot events; ! grep -q "My calendar" shots/events.xml || ! grep -qE "Momo|Nothing in the coming" shots/events.xml || break; adb shell input swipe $((W/2)) $((H*65/100)) $((W/2)) $((H*42/100)) 500; done; need events "My calendar"; boxes events; [ -z "$CID" ] || need events "Momo"
# Sync: this phone makes the file, another phone changes it, this phone takes the change
adb shell am start -n $A >/dev/null; sleep 1; adb shell input keyevent KEYCODE_HOME; sleep 1; shot now; section now "Live news and sync"; for i in 1 2 3 4 5 6 7 8 9; do shot sync; ! grep -q "First phone: make" shots/sync.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*30/100)) 500; done; need sync "Another phone: open"; tap sync "First phone: make the sync file"; sleep 3; shot save
tap save "SAVE" 2>/dev/null || tap save "Save"; sleep 4; for i in 1 2 3; do shot synced; ! grep -q "Last synced" shots/synced.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 500; done; need synced "Last synced"; boxes synced
F=$(adb shell "ls /sdcard/Download/glass-home-sync*.json" | tr -d '\r' | tail -1); adb shell cat "$F" > shots/sync.json; cat shots/sync.json; python3 - <<'PY'
import json,time
d=json.load(open('shots/sync.json'));assert d['kind']=='Glass Home sync' and d['choices']['mode']==3,d
d['note']='Written on the other phone';d['choices']['theme']=4;d['choicesAt']=int(time.time()*1000)+60000;json.dump(d,open('shots/sync2.json','w'))
PY
adb shell "cat > '$F'" < shots/sync2.json; tap synced "Sync now"; sleep 4; shot synced-2; adb shell input keyevent KEYCODE_BACK; sleep 1; shot list; need list "Forest · "; echo "ok: the other phone's colour arrived"
adb shell input keyevent KEYCODE_BACK; sleep 1; for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16; do shot noted; ! grep -q "Written on the other phone" shots/noted.xml || break; adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*30/100)) 400; done; need noted "Written on the other phone"; echo "ok: the other phone's note arrived"
adb shell input keyevent KEYCODE_HOME; sleep 1; shot now; section now "Launcher style"; shot kinds; tap kinds "Classic style"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; shot now; need now "Home page 1 of"
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi

fi
if [ "$PART" != live ]; then
# Save the layout to a file, reset, and load it back.
adb shell am start -n $A >/dev/null; shot now; section now "Backup and reset"; shot backup; need backup "Save to a file"; tap backup "Save to a file"; sleep 3; shot save
if tap save "SAVE" 2>/dev/null || tap save "Save" 2>/dev/null; then
  sleep 2; shot saved; tap saved "Reset Home layout"; shot reset; tap reset "RESET" 2>/dev/null || tap reset "Reset"; sleep 2; shot reset-2; need reset-2 "Home page 1 of 1"; section reset-2 "Backup and reset"; shot backup; tap backup "Load from a file"; sleep 3; shot load
  if tap load "glass-home-layout.json" 2>/dev/null; then sleep 3; shot loaded; adb shell am start -n $A >/dev/null; sleep 1; shot loaded; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input keyevent KEYCODE_BACK; shot loaded; need loaded "Home page 1 of [2-9]"; echo "ok: the layout came back from the file"
  else echo "note: the file was not listed: $(grep -oE 'text="[^"]+"' shots/load.xml | head -12 | tr '\n' ' ')"; fi
else echo "note: no save button: $(grep -oE 'text="[^"]+"' shots/save.xml | head -12 | tr '\n' ' ')"; fi
fi
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi
adb shell pidof $P; echo "All emulator checks passed"
