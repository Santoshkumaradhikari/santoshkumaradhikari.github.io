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
adb shell input swipe $((W/2)) $((H*60/100)) $((W/2)) $((H*20/100)) 120; shot all-apps; need all-apps "All apps"
adb shell input swipe $((W/2)) $((H*35/100)) $((W/2)) $((H*75/100)) 120; shot home-again; need home-again "Glass Home settings"
tap home-again "Glass Home settings"; shot settings; need settings "Lake wallpaper"
tap settings "Lake wallpaper"; adb shell input keyevent KEYCODE_BACK; shot home-lake; need home-lake "Search apps"
tap home-lake "Search apps"; sleep 1; adb shell input text cal; shot search; need search "Search installed apps"
if adb logcat -d | grep -A25 "FATAL EXCEPTION" | grep -A25 glasshome; then echo "FAIL: the app crashed"; exit 1; fi
adb shell pidof $P; echo "All emulator checks passed"
