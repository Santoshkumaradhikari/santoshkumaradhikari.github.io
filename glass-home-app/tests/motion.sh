#!/usr/bin/env bash
# Same-emulator diagnostic, with OS animations enabled. Not a physical-device FPS claim.
set -euo pipefail
P=np.com.santoshkumaradhikari.glasshome.publicpreview.test
A=$P/np.com.santoshkumaradhikari.glasshome.HomeActivity
mkdir -p shots
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$k" 1
  test "$(adb shell settings get global "$k" | tr -d '\r')" = 1
done
read -r W H < <(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')
open_home(){ adb shell am start -W -n "$A" -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null; sleep 1; }
up(){ adb shell input swipe $((W/2)) $((H*68/100)) $((W/2)) $((H*20/100)) 320; }
down(){ adb shell input swipe $((W/2)) $((H*29/100)) $((W/2)) $((H*79/100)) 320; }
left(){ adb shell input swipe $((W*83/100)) $((H*42/100)) $((W*16/100)) $((H*42/100)) 260; }
right(){ adb shell input swipe $((W*16/100)) $((H*42/100)) $((W*83/100)) $((H*42/100)) 260; }
capture(){ local n="$1"; sleep 1; adb shell uiautomator dump /data/local/tmp/motion.xml >/dev/null; adb exec-out cat /data/local/tmp/motion.xml > "shots/$n.xml"; adb exec-out screencap -p > "shots/$n.png"; }
need(){ grep -Fq "$2" "shots/$1.xml" || { echo "Missing $2 in $1"; return 1; }; }
tap_label(){ local xy; xy=$(python3 - "$1" "$2" <<'PY'
import sys,re,xml.etree.ElementTree as X
r=X.parse('shots/'+sys.argv[1]+'.xml')
for n in r.iter('node'):
    if n.get('content-desc')==sys.argv[2] or n.get('text')==sys.argv[2]:
        a=list(map(int,re.findall(r'\d+',n.get('bounds',''))))
        if len(a)==4 and a[2]>a[0] and a[3]>a[1]:
            print((a[0]+a[2])//2,(a[1]+a[3])//2);break
else: sys.exit('no visible '+sys.argv[2])
PY
); adb shell input tap $xy; }
trial(){
 local name="$1" apk="$2"
 adb uninstall "$P" >/dev/null 2>&1 || true  # Only disposable emulator, never a user's device.
 adb install "$apk" >/dev/null
 adb logcat -c
 open_home; sleep 6
 capture "$name-home"; need "$name-home" "Glass Home settings"
 up; capture "$name-drawer"; need "$name-drawer" "All apps"
 down; capture "$name-return"; need "$name-return" "Glass Home settings"
 left; capture "$name-next"; need "$name-next" "New page"
 right; capture "$name-first"; need "$name-first" "Glass Home settings"
 # Warmed, identical sequences, no instrumentation reading the tree mid-gesture.
 adb shell dumpsys gfxinfo "$P" reset >/dev/null
 for i in $(seq 1 10); do up; sleep .45; down; sleep .45; left; sleep .45; right; sleep .45; done
 adb shell dumpsys gfxinfo "$P" > "shots/$name-gfx.txt"
 adb shell dumpsys gfxinfo "$P" framestats > "shots/$name-frames.txt"
 grep -E 'Total frames rendered|Janky frames:|50th percentile|90th percentile|95th percentile|99th percentile' "shots/$name-gfx.txt"
 capture "$name-rapid"; need "$name-rapid" "Glass Home settings"
 # App launch and animated return via a real installed Android Settings activity.
 up; capture "$name-launch-drawer"; need "$name-launch-drawer" "All apps"
 tap_label "$name-launch-drawer" "Search installed apps"; sleep .6; adb shell input text Settings
 capture "$name-search"; need "$name-search" 'content-desc="Settings"'
 tap_label "$name-search" Settings; sleep 2
 adb shell dumpsys activity activities > "shots/$name-activity.txt"
 grep -E 'mResumedActivity|topResumedActivity' "shots/$name-activity.txt" | grep -q 'com.android.settings'
 open_home; capture "$name-after-launch"; need "$name-after-launch" "Glass Home settings"
 adb logcat -d > "shots/$name-log.txt"
 if grep -A20 'FATAL EXCEPTION' "shots/$name-log.txt" | grep -q "$P"; then return 1; fi
 echo "GLASS_MOTION_PASS $name"
}
# Reference APK is checksum-pinned to the previously validated archive.
curl -fsSL 'https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/0f41348d05f6cf1894b15c3ebe11569ec27cec87/glass-home/Glass-Home-0.9.1-test.apk' -o baseline.apk
echo '22115e0c6165509900a229d91c28010788a44135fe1770cb19c54022deaa8168  baseline.apk' | sha256sum -c -
# Baseline failures are logged, not papered over or used to excuse candidate failures.
set +e
(set -e; trial baseline baseline.apk)
reference_status=$?
set -e
if [ "$reference_status" -ne 0 ]; then echo "Baseline diagnostic failed; comparison is incomplete."; fi
trial candidate "$1"
python3 - <<'PY'
from pathlib import Path
import re
for n in ['baseline','candidate']:
 p=Path('shots/'+n+'-gfx.txt')
 if not p.exists(): print(n, 'no frame data');continue
 t=p.read_text()
 a=re.search(r'Total frames rendered:\s*(\d+)',t)
 if n=='candidate' and (not a or int(a[1])<10):raise SystemExit('Candidate frame data missing')
 print(n, 'frames:',a[1] if a else 'unknown')
 for label in ['Janky frames','90th percentile','95th percentile','99th percentile']:
  a=re.search(re.escape(label)+r':\s*([^\n]+)',t)
  print(label,a[1] if a else 'not reported')
PY
