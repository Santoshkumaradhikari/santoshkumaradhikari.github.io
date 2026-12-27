#!/usr/bin/env bash
# Opens the test build on an emulator, uses each screen and saves what it looked like.
set -euo pipefail
P=np.com.santoshkumaradhikari.glasshome.publicpreview.test; A=$P/np.com.santoshkumaradhikari.glasshome.HomeActivity
mkdir -p shots; adb logcat -c
shot(){ sleep 2; adb exec-out screencap -p > "shots/$1.png"; adb shell uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1 || true; adb exec-out cat /data/local/tmp/u.xml > "shots/$1.xml"; }
need(){ grep -q "$2" "shots/$1.xml" || { echo "FAIL: '$2' missing on $1"; tail -c 1500 "shots/$1.xml"; adb logcat -d | grep -A25 "FATAL EXCEPTION" || true; exit 1; }; echo "ok: $1 shows $2"; }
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
shot home; need home "Search apps"; need home "Glass Home settings"
# The home screen must really be filled, and one app dropped on another must make a folder.
python3 - > shots/tiles.txt <<'PY'
import re
for m in re.finditer(r'<node [^>]*>',open('shots/home.xml').read()):
    d=re.search(r'content-desc="([^"]+)"',m[0]);b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',m[0])
    if d and 'long-clickable="true"' in m[0]: a=list(map(int,b.groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2,d[1],sep='\t')
PY
echo "On Home:"; cat shots/tiles.txt
[ "$(wc -l < shots/tiles.txt)" -ge 4 ] || { echo "FAIL: Home is nearly empty"; exit 1; }
TOP=$(cut -f2 shots/tiles.txt | sort -n | head -1); [ "$TOP" -gt $((H*45/100)) ] || { echo "FAIL: Home icons start too high ($TOP of $H)"; exit 1; }
IFS=$'\t' read -r X1 Y1 N1 < <(sed -n 1p shots/tiles.txt); IFS=$'\t' read -r X2 Y2 N2 < <(sed -n 2p shots/tiles.txt)
echo "Dropping $N1 on $N2"; adb shell input draganddrop $X1 $Y1 $X2 $Y2 2500; shot folder; need folder "Folder folder, 2 apps"
tap folder "Folder folder, 2 apps"; shot folder-open; need folder-open "Folder name"; need folder-open "$N1"
# A background change to installed apps must not close the open folder.
adb shell pm disable-user --user 0 com.android.dreams.basic >/dev/null 2>&1 || true; sleep 4; shot folder-still-open; need folder-still-open "Folder name"
adb shell pm enable com.android.dreams.basic >/dev/null 2>&1 || true; adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input swipe $((W/2)) $((H*60/100)) $((W/2)) $((H*20/100)) 120; shot all-apps; need all-apps "All apps"
adb shell input swipe $((W/2)) $((H*35/100)) $((W/2)) $((H*75/100)) 120; shot home-again; need home-again "Glass Home settings"
tap home-again "Glass Home settings"; shot settings; need settings "Lake wallpaper"
tap settings "Lake wallpaper"; adb shell input keyevent KEYCODE_BACK; shot home-lake; need home-lake "Search apps"
tap home-lake "Search apps"; sleep 1; adb shell input text cal; shot search; need search "Search installed apps"
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi
adb shell pidof $P; echo "All emulator checks passed"
