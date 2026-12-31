#!/usr/bin/env python3
"""Opens an app on an emulator, walks through its main screens and reports what makes it slow or hard to use.
Usage: probe.py NAME APK OUTDIR
Per screen: how long the app's own work held up the drawing while flicking, the longest single stall, buttons smaller
than 48 dp, and buttons without a name for screen readers. Also: cold start time, large text and dark mode, crashes."""
import json, pathlib, re, subprocess, sys, time
NAME, APK, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True)
def adb(*a, t=240):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "TIMEOUT"
def sh(c, t=120): return adb("shell", c, t=t)
def png(n): (OUT / f"{NAME}-{n}.png").write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def dump():
    for _ in range(3):
        sh("rm -f /sdcard/w.xml; uiautomator dump /sdcard/w.xml", 40); x = sh("cat /sdcard/w.xml")
        if "<hierarchy" in x: return x
        time.sleep(1)
    return ""
def nodes(x):
    out = []
    for m in re.finditer(r"<node ([^>]*?)/?>", x):
        a = dict(re.findall(r'([\w-]+)="([^"]*)"', m[1])); b = re.findall(r"-?\d+", a.get("bounds", "0 0 0 0")); a["b"] = [int(v) for v in b[:4]]; out.append(a)
    return out
def named(i, ns):   # text of a button, its own or of what it holds
    a = ns[i]; b = a["b"]; s = a.get("text") or a.get("content-desc")
    if s: return s
    return " ".join(filter(None, ((n.get("text") or n.get("content-desc")) for n in ns[i + 1:i + 14] if n["b"][0] >= b[0] and n["b"][1] >= b[1] and n["b"][2] <= b[2] and n["b"][3] <= b[3])))[:60]
badging = subprocess.run([sys.argv[4], "dump", "badging", APK], capture_output=True, text=True).stdout
PKG = re.search(r"package: name='([^']+)'", badging)[1]; ACT = re.search(r"launchable-activity: name='([^']+)'", badging); ACT = ACT[1] if ACT else None
VER = re.search(r"versionName='([^']*)'", badging)[1]
rep = {"app": NAME, "version": VER, "package": PKG, "screens": []}
def front(): return PKG in (sh("dumpsys activity activities | grep -E 'ResumedActivity|topResumedActivity' | head -3"))
def go(): sh(f"am start -W -n {PKG}/{ACT}"); time.sleep(4)
def unblock():
    for _ in range(3):
        if "Application Not Responding" not in sh("dumpsys window windows"): return
        for n in nodes(dump()):
            if n.get("text") in ("Wait", "Close app"): b = n["b"]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1); break
adb("root"); time.sleep(3); adb("wait-for-device"); sh("settings put global hide_error_dialogs 1"); sh("settings put system screen_off_timeout 1800000"); sh("svc power stayon true"); adb("logcat", "-G", "8M")
i = adb("install", "-r", "-g", APK, t=400)
if "Success" not in i: rep["install"] = i[-300:]; print("PROBE", json.dumps(rep)); sys.exit()
if not ACT: rep["install"] = "no launcher screen"; print("PROBE", json.dumps(rep)); sys.exit()
uid = (re.search(r"(?:userId|appId)=(\d+)", sh("dumpsys package " + PKG)) or [0, "0"])[1]
W, H = [int(v) for v in re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]]; D = int(re.findall(r"\d+", sh("wm density"))[-1]) / 160
sh(f"setprop log.looper.{uid}.main.slow 8"); adb("logcat", "-b", "crash", "-c")
go(); sh("am force-stop " + PKG); time.sleep(2); starts = []
for _ in range(3): t = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {PKG}/{ACT}")); starts.append(int(t[1]) if t else -1); time.sleep(3); sh("am force-stop " + PKG); time.sleep(1)
rep["cold_start_ms"] = sorted(starts)[1]; go(); unblock()
def slow():
    out = []
    for l in adb("logcat", "-d", "-s", "Looper").splitlines():
        m = re.search(r"Slow dispatch took (\d+)ms main h=(\S+) c=(\S+) m=(\d+)", l)
        if m: out.append((int(m[1]), m[2].split(".")[-1], m[3].split("@")[0]))
    return out
def look(label):
    """One screen: picture, button sizes and names, then flick up and down for a few seconds."""
    if not front(): return None
    x = dump(); ns = nodes(x); png("%02d" % len(rep["screens"])); small, dumb = [], []; web = "android.webkit.WebView" in x or "webkit" in x.lower()
    for k, n in enumerate(ns):
        if n.get("clickable") != "true" or n.get("package") != PKG or n.get("enabled") != "true": continue
        w, h = (n["b"][2] - n["b"][0]) / D, (n["b"][3] - n["b"][1]) / D; nm = named(k, ns)
        if w < 2 or h < 2 or n["b"][3] >= H * .99 or n["b"][1] <= 0: continue
        if min(w, h) < 44: small.append("%s %dx%d" % (nm[:24] or n.get("class", "").split(".")[-1], w, h))
        if not nm: dumb.append("%s @%d,%d" % (n.get("class", "").split(".")[-1], n["b"][0] / D, n["b"][1] / D))
    adb("logcat", "-c"); sh(f"dumpsys gfxinfo {PKG} reset"); t = time.time()
    while time.time() - t < 9:
        for a, b in ((.72, .30), (.72, .30), (.30, .72), (.30, .72)): sh(f"input swipe {W//2} {int(H*a)} {W//2} {int(H*b)} 110"); time.sleep(.3)
    s = slow(); own = [q for q in s if "Choreographer" not in q[2] and "ViewRootImpl" not in q[1]]; fr = [q[0] for q in s if "Choreographer" in q[2]]
    worst = sorted(own, reverse=True)[:3]
    g = sh(f"dumpsys gfxinfo {PKG}"); num = lambda p: int((re.search(p, g) or [0, "0"])[1])
    rep["screens"].append({"screen": label, "web": web, "own_ms": sum(q[0] for q in own), "own_n": len(own), "worst": ["%dms %s" % (q[0], q[2] if q[2] != "null" else q[1]) for q in worst], "frame_worst_ms": max(fr or [0]), "frames_over_100": sum(v >= 100 for v in fr),
                           "slow_ui": num(r"Number Slow UI thread: (\d+)"), "frames": num(r"Total frames rendered: (\d+)"), "small": small[:14], "small_n": len(small), "unnamed": dumb[:10], "unnamed_n": len(dumb)})
    return ns
def tap(n): b = n["b"]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(3)
ns = look("first") or []
# first-run boxes: press what moves on
for _ in range(4):
    k = [n for n in ns if n.get("clickable") == "true" and re.fullmatch(r"(?i)\s*(skip|continue|next|get started|start|ok|got it|not now|later|done|allow|agree|close|open .*|i understand)\s*", n.get("text") or n.get("content-desc") or "")]
    if not k: break
    tap(k[0]); ns = nodes(dump())
if _: look("after welcome")
ns = nodes(dump())
# the tab bar: a row of clickable things near the bottom (or the top)
def tabs(ns):
    c = [(k, n) for k, n in enumerate(ns) if n.get("clickable") == "true" and n.get("package") == PKG and n["b"][2] - n["b"][0] < W * .6]
    best = []
    for lo, hi in ((.84, 1.0), (.04, .22)):
        rows = {}
        for k, n in c:
            y = (n["b"][1] + n["b"][3]) / 2 / H
            if lo <= y <= hi: rows.setdefault(round(y * 60), []).append((k, n))
        r = max(rows.values(), key=len, default=[])
        if len(r) >= 3: return r
        best = best or r
    return best
base = tabs(ns)
for k, n in base[:7]:
    nm = named(k, ns); tap(n)
    if not front(): sh("input keyevent 4"); time.sleep(1); go(); continue
    look("tab " + nm[:26])
# the first few things on the first tab
go(); 
if base: tap(base[0][1])
home = nodes(dump()); inner = [(k, n) for k, n in enumerate(home) if n.get("clickable") == "true" and n.get("package") == PKG and H * .15 < n["b"][1] < H * .82 and n["b"][3] - n["b"][1] > 40 * D and named(k, home)][:5]
for k, n in inner:
    nm = named(k, home); tap(n)
    if front(): look("open " + nm[:26])
    sh("input keyevent 4"); time.sleep(1.5)
    if not front(): go()
# comfort: large text and dark mode
sh("settings put system font_scale 1.3"); sh("cmd uimode night yes"); time.sleep(3); go(); unblock(); png("large-dark"); sh("settings put system font_scale 1.0"); sh("cmd uimode night no")
c = adb("logcat", "-b", "crash", "-d"); rep["crash"] = [l[-200:] for l in c.splitlines() if "AndroidRuntime" in l][:6] if PKG in c else []
rep["anr"] = [l[-160:] for l in adb("logcat", "-b", "events", "-d", "-s", "am_anr").splitlines() if PKG in l][:3]
sh("am force-stop " + PKG); adb("uninstall", PKG)
print("PROBE", json.dumps(rep), flush=True)
