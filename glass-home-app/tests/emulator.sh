#!/usr/bin/env bash
# Opens the test build on an emulator, uses each screen and saves what it looked like.
set -euo pipefail
P=np.com.santoshkumaradhikari.glasshome.publicpreview.test; A=$P/np.com.santoshkumaradhikari.glasshome.HomeActivity
mkdir -p shots; adb logcat -c
# A slow emulator sometimes shows Android's own "System UI isn't responding" box. Ours must never be excused.
calm(){ if grep -q "responding" "shots/$1.xml" && ! grep -q "Glass Home[^\"]*responding" "shots/$1.xml"; then echo "note: closing an Android system pop-up"; tap "$1" "Wait" || true; sleep 3; return 0; fi; return 1; }
shot(){ local n; snap "$1"; for n in 1 2 3 4 5; do if calm "$1"; then snap "$1"; else break; fi; done; }
snap(){ sleep 2; adb exec-out screencap -p > "shots/$1.png"; adb shell uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1 || true; adb exec-out cat /data/local/tmp/u.xml > "shots/$1.xml"; }
need(){ grep -q "$2" "shots/$1.xml" || { echo "FAIL: '$2' missing on $1"; grep -oE '(text|content-desc)="[^"]+"' "shots/$1.xml" | sort -u | head -60 | tr "\n" " "; echo; adb logcat -d | grep -A25 "FATAL EXCEPTION" || true; exit 1; }; echo "ok: $1 shows $2"; }
centre(){ python3 - "$1" "$2" <<'PY'
import re,sys
for m in re.finditer(r'<node [^>]*>',open(f'shots/{sys.argv[1]}.xml').read()):
    if f'"{sys.argv[2]}"' in m[0]:
        a=list(map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0]).groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2);break
else: sys.exit('no '+sys.argv[2])
PY
}
tap(){ local at; at=$(centre "$1" "$2"); adb shell input tap $at; }
read -r W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')
adb install -r "$1"
adb shell am start -W -n $A; sleep 6
shot home; need home "Nepali date: "; need home "Search apps"; need home "Glass Home settings"
# The home screen must really be filled, and one app dropped on another must make a folder.
python3 - > shots/tiles.txt <<'PY'
import re
for m in re.finditer(r'<node [^>]*>',open('shots/home.xml').read()):
    d=re.search(r'content-desc="([^"]+)"',m[0]);b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0])
    if d and d[1]!='Clock and date' and not d[1].startswith('Nepali') and 'long-clickable="true"' in m[0]: a=list(map(int,b.groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2,d[1],sep='\t')
PY
echo "On Home:"; cat shots/tiles.txt
[ "$(wc -l < shots/tiles.txt)" -ge 4 ] || { echo "FAIL: Home is nearly empty"; exit 1; }
TOP=$(cut -f2 shots/tiles.txt | sort -n | head -1); [ "$TOP" -gt $((H*45/100)) ] || { echo "FAIL: Home icons start too high ($TOP of $H)"; exit 1; }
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
shot home-3; need home-3 "Glass Home settings"
adb shell input swipe $((W*30/100)) $((H*30/100)) $((W*85/100)) $((H*30/100)) 350; shot widgets; need widgets "Add a widget"; need widgets "My website\|santoshkumaradhikari.com.np"; need widgets "Nepal FM Radio"; need widgets "Canon book"
tap widgets "Add a widget"; shot widget-list; need widget-list "Add to the widget page"; need widget-list " · "
W1=$(grep -oE 'text="[^"]* · [^"]*"' shots/widget-list.xml | head -1 | sed 's/^text="//;s/"$//'); echo "Adding widget: $W1"
tap widget-list "$W1"; shot allow
if grep -q '"Create"' shots/allow.xml; then tap allow "Create"; sleep 2; elif grep -q '"CREATE"' shots/allow.xml; then tap allow "CREATE"; sleep 2; fi
adb shell dumpsys appwidget | grep -A12 "^Hosts" | grep -i glasshome | head -2 || true
adb shell am start -n $A; sleep 1; shot widgets-2; need widgets-2 "Nepal FM Radio"
for i in 1 2 3 4 5 6; do shot cal; ! grep -q "Next month" shots/cal.xml || break; adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*35/100)) 600; done; need cal "Nepali calendar, "
tap cal "Next month"; shot cal-next; need cal-next "Tap to return to this month"; tap cal-next "Previous month"
adb shell input swipe $((W/2)) $((H*70/100)) $((W/2)) $((H*50/100)) 600; shot cal-day; DAY=$(grep -oE 'content-desc="[^" ]+, today[^"]*"' shots/cal-day.xml | head -1 | sed 's/^content-desc="//;s/"$//'); echo "Today: $DAY"; tap cal-day "$DAY"; shot day; need day "Nakshatra"; need day "NEXT DAY"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input swipe $((W*85/100)) $((H*20/100)) $((W*20/100)) $((H*20/100)) 350; shot home-3b; need home-3b "Glass Home settings"
adb shell input swipe $((W/2)) $((H*25/100)) $((W/2)) $((H*55/100)) 300; sleep 1; adb shell dumpsys window | grep -m1 -i mCurrentFocus || true; adb shell cmd statusbar collapse; sleep 1
tap home-3 "Glass Home settings"; shot settings; need settings "Nepal Red colour, selected"
tap settings "Himal Blue colour"; shot settings-blue; need settings-blue "Himal Blue colour, selected"
for style in Cards Focus Clean; do
  tap settings-blue "$style" 2>/dev/null || tap settings-blue "$style, selected"; adb shell input keyevent KEYCODE_BACK; shot "home-$style"; need "home-$style" "Search apps"
  tap "home-$style" "Glass Home settings"; shot settings-blue; need settings-blue "$style, selected"
done
for i in 1 2 3 4 5; do adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 700; shot settings-2; ! grep -q "My phone wallpaper" shots/settings-2.xml || break; done; need settings-2 "My phone wallpaper"
tap settings-2 "My phone wallpaper"; shot settings-2; need settings-2 "My phone wallpaper, selected"
if grep -q '"Theme colour"' shots/settings-2.xml; then tap settings-2 "Theme colour"; shot settings-3; need settings-3 "Theme colour, selected"; fi
adb shell input keyevent KEYCODE_BACK; shot home-mine; need home-mine "Search apps"
tap home-mine "Search apps"; sleep 1; adb shell input text cal; shot search; need search "Search installed apps"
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
tap now "Glass Home settings"; sleep 1
for i in 1 2 3 4 5 6 7 8 9 10 11 12; do shot opts; ! grep -q '"A to Z' shots/opts.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 700; done; need opts "Categories"
for kind in Grid List Compact Categories "A to Z"; do
  shot opts; tap opts "$kind"; adb shell input keyevent KEYCODE_BACK; sleep 1; adb shell input swipe $((W/2)) $((H*55/100)) $((W/2)) $((H*15/100)) 300; shot "drawer"; need drawer "All apps"
  if [ "$kind" = Categories ]; then need drawer "Phone basics, "; fi
  adb shell input keyevent KEYCODE_BACK; sleep 1; shot now; tap now "Glass Home settings"; sleep 1
  for i in 1 2 3 4 5 6 7 8 9 10 11 12; do shot opts; ! grep -q '"A to Z' shots/opts.xml || break; adb shell input swipe $((W/2)) $((H*75/100)) $((W/2)) $((H*45/100)) 700; done
  need opts "$kind, selected"
done
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi
adb shell pidof $P; echo "All emulator checks passed"
