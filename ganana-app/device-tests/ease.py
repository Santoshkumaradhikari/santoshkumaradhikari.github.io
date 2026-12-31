#!/usr/bin/env python3
"""Uses Ganana the way a person does and reports what got in the way. ease.py LABEL APK OUTDIR
Search: does the text stay when the keyboard opens, are results shown?  Tabs: do you come back to where you were?
Calendar: does choosing a day keep the grid?  Start: how long, and how much work on the main thread?"""
import json, pathlib, re, subprocess, sys, time
LAB, APK, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True); PKG = "np.com.santoshkumaradhikari.ganana"; R = {"build": LAB}
def adb(*a, t=200):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "TIMEOUT"
def sh(c, t=90): return adb("shell", c, t=t)
def png(n): (OUT / f"ganana-{LAB}-{n}.png").write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def nodes():
    for _ in range(4):
        sh("rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml", 40); x = sh("cat /sdcard/w.xml")
        if "<hierarchy" in x: break
        time.sleep(1)
    o = []
    for m in re.finditer(r"<node ([^>]*?)/?>", x):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', m[1])); b = [int(v) for v in re.findall(r"-?\d+", a.get("bounds", ""))[:4]]
        if len(b) == 4: a["b"] = b; a["t"] = a.get("text") or a.get("content-desc", ""); o.append(a)
    return o
def find(rx, ns=None): return next((n for n in (ns or nodes()) if re.search(rx, n["t"])), None)
def tap(n, wait=2.0): b = n["b"]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(wait)
def go(): sh(f"am start -W -n {PKG}/.MainActivity"); time.sleep(4)
adb("root"); time.sleep(3); adb("wait-for-device"); sh("settings put global hide_error_dialogs 1"); sh("svc power stayon true"); sh("ime list -s")
adb("uninstall", PKG); R["install"] = "Success" in adb("install", "-g", APK, t=300)
uid = (re.search(r"(?:userId|appId)=(\d+)", sh("dumpsys package " + PKG)) or [0, "0"])[1]; sh(f"setprop log.looper.{uid}.main.slow 5")
W, H = [int(v) for v in re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]]
go(); sh("am force-stop " + PKG); time.sleep(2); t = []; work = []
for _ in range(5):
    adb("logcat", "-c"); m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {PKG}/.MainActivity")); t.append(int(m[1]) if m else -1); time.sleep(3)
    work.append(sum(int(x) for x in re.findall(r"Slow dispatch took (\d+)ms main", adb("logcat", "-d", "-s", "Looper")))); sh("am force-stop " + PKG); time.sleep(1.5)
R["start_ms"] = sorted(t); R["start_main_thread_ms"] = sorted(work)
go(); png("home")
# search from Home
tap(find("Find a tool")); png("search-open"); sh("input text emi"); time.sleep(2.5); ns = nodes(); png("search-typed")
box = next((n for n in ns if n.get("class") == "android.widget.EditText"), None)
R["search_text_kept"] = bool(box and box["t"].strip().lower() == "emi"); R["search_box"] = box and box["t"][:40]; R["search_focused"] = bool(box and box.get("focused") == "true"); R["search_results"] = bool(find("Loan EMI", ns)) and not find("Date converter", ns)
sh("input keyevent 4"); time.sleep(1)
# tabs keep their place
sh("am force-stop " + PKG); go()
def tab(name): tap(next(n for n in nodes() if re.match(name + r"(, selected)?$", n["t"]) and n["b"][1] > H * .8))
tab("Tools"); [sh(f"input swipe {W//2} {int(H*.75)} {W//2} {int(H*.3)} 300") for _ in range(3)]; time.sleep(2)
seen = lambda: [n["t"] for n in nodes() if n["t"] and H * .15 < n["b"][1] < H * .8][:8]
a = seen(); tab("Home"); tab("Tools"); b = seen(); R["tab_place_kept"] = a == b and bool(a); png("tools-back")
tab("Tools"); time.sleep(1.5); R["tap_again_goes_up"] = bool(find("Find a tool")) and seen() != b
# calendar: choosing a day
tab("Patro"); adb("logcat", "-c"); day = [n for n in nodes() if re.search(r"\d{4} BS|, \w+ \d+", n["t"]) and n.get("clickable") == "true" and n["b"][3] - n["b"][1] > 100 and n["b"][2] - n["b"][0] < W * .2]
ids = lambda: re.findall(r"LinearLayout\{(\w+) ", sh("dumpsys activity " + PKG + "/.MainActivity"))
i0 = set(ids())
if len(day) > 12: tap(day[10]); tap(day[12])
i1 = set(ids()); R["day_views_kept"] = f"{len(i0 & i1)} of {len(i0)}"; R["day_tap_main_thread_ms"] = sum(int(x) for x in re.findall(r"Slow dispatch took (\d+)ms main", adb("logcat", "-d", "-s", "Looper"))); png("day")
# a tool page
sh("am start -n %s/.ToolActivity --es tool emi" % PKG); time.sleep(3); png("tool"); sh("input keyevent 4")
sh("am start -n %s/.ToolActivity --es tool rashifal" % PKG); time.sleep(3); png("rashi")
c = adb("logcat", "-b", "crash", "-d"); R["crash"] = PKG in c and c[-900:]
print("EASE", json.dumps(R), flush=True)
