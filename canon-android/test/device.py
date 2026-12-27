#!/usr/bin/env python3
"""Emulator tests. canon: updates the published 1.0.0 to the new app. stream: checks the published Nepal Stream as it is.
Usage: device.py canon old.apk new.apk OUT | device.py stream stream.apk OUT"""
import json, pathlib, re, subprocess, sys, time, urllib.request
WHAT, OUT = sys.argv[1], pathlib.Path(sys.argv[-1]); OUT.mkdir(parents=True, exist_ok=True)
PKG = "np.com.santoshkumaradhikari." + WHAT; ACT = PKG + ("/.MainActivity" if WHAT == "canon" else "/np.stream.WelcomeActivity")
HOST = "https://santoshkumaradhikari.com.np"; BOOK = json.loads(pathlib.Path("investors-canon/app/book.json").read_text()) if WHAT == "canon" else None
results = []
def adb(*a, t=120):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "ADB TIMEOUT"
def sh(c, t=120): return adb("shell", c, t=t)
def note(n, ok, more=""): s = "pass" if ok else "fail"; results.append((n, s)); print(s.upper(), n, more, flush=True)
def shot(n): (OUT / (n + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def pid():
    value = sh("pidof " + PKG).strip().split(" ")[0]
    return value if value.isdigit() else ""
def front(): return bool(re.search(r"(ResumedActivity|mFocusedApp).*" + re.escape(PKG + "/"), sh("dumpsys activity activities")))
def until(f, s):
    end = time.time() + s
    while time.time() < end:
        try:
            v = f()
            if v: return v
        except Exception: pass
        time.sleep(1)
def start(): sh("am start -W -n " + ACT); ok = until(front, 40); time.sleep(4); return bool(ok and pid())
def stop(): sh("input keyevent KEYCODE_HOME"); time.sleep(6); sh("am force-stop " + PKG); time.sleep(2)
def js(code):
    import websocket
    adb("forward", "tcp:9333", "localabstract:webview_devtools_remote_" + pid())
    l = [x for x in json.load(urllib.request.urlopen("http://127.0.0.1:9333/json", timeout=5)) if x.get("type") == "page"]
    w = websocket.create_connection(l[0]["webSocketDebuggerUrl"], timeout=60, suppress_origin=True)
    try:
        w.send(json.dumps({"id": 1, "method": "Runtime.evaluate", "params": {"expression": code, "returnByValue": True, "awaitPromise": True}}))
        while True:
            m = json.loads(w.recv())
            if m.get("id") == 1:
                if "exceptionDetails" in m.get("result", {}): raise RuntimeError(json.dumps(m)[:400])
                return m["result"]["result"].get("value")
    finally: w.close()
def ready(): return until(lambda: js("document.readyState=='complete'&&!!window.CanonApp&&document.body.innerText.length>200&&CanonApp.version()"), 90)
def whole(): return js("(async function(){var b=await (await fetch('book.json')).json(),bad=[];for(var f of b.files){var r=await fetch(f[0]+'?h='+f[1]);var t=await r.arrayBuffer();if(!r.ok||t.byteLength!==f[2])bad.push(f[0])}return b.files.length+' '+b.chapters.length+' '+JSON.stringify(bad)})()")
def taps(seed):
    """1,500 random taps. If Android itself (not the app) stops on the emulator, its reason is printed and the same taps are repeated once."""
    for turn in (1, 2):
        start(); o = sh("monkey -p %s -s %d --throttle 100 --pct-syskeys 0 --pct-appswitch 4 -v 1500" % (PKG, seed), t=420)
        if "Events injected: 1500" in o: return note("1,500 random taps, run %d" % seed, True, "" if turn == 1 else "on the second try; Android itself stopped in the first")
        lines = [l[:230] for l in adb("logcat", "-d", "-b", "crash,main,system").splitlines()]
        why = [i for i, l in enumerate(lines) if re.search(r"FATAL EXCEPTION|Fatal signal|WATCHDOG|System server|am_crash|Abort message", l)]
        print("REASON", *[l for i in why[-4:] for l in lines[i:i + 14]], sep="\n  ", flush=True)
        if "System appears to have crashed" not in o or PKG in adb("logcat", "-b", "crash", "-d"): break
        until(lambda: sh("getprop sys.boot_completed").strip() == "1" and "package:" in sh("pm path " + PKG), 120); time.sleep(20)
    note("1,500 random taps, run %d" % seed, False, o[-300:])
def common():
    sh("cmd uimode night yes"); sh("settings put system font_scale 1.3"); sh("am force-stop " + PKG); note("dark mode and large text", start()); shot("dark-large")
    sh("cmd uimode night no"); sh("settings put system font_scale 1.0"); sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 1"); time.sleep(5); shot("sideways")
    note("turning the phone", bool(pid())); sh("settings put system user_rotation 0"); time.sleep(3)
    sh("input keyevent KEYCODE_HOME"); time.sleep(2); sh("am kill " + PKG); time.sleep(2); note("comes back after Android closed it", start())
    for seed in (11, 23, 47):
        taps(seed)
    events = adb("logcat", "-b", "events", "-d")
    c = adb("logcat", "-b", "crash", "-d")
    if adb("get-state", t=10).strip() != "device" or not events.strip() or any(
            err in output for err in ("ADB TIMEOUT", "adb: error:", "adb: device", "logcat: failed") for output in (events, c)):
        raise RuntimeError("Device disconnected or logcat unavailable; cannot verify crashes or freezes")
    anr = [l for l in events.splitlines() if "am_anr" in l and PKG in l]
    note("no crash and no freeze", PKG not in c and not anr, (c[-4000:] if PKG in c else "") + "\n".join(anr))
def clean(): adb("logcat", "-G", "16M"); adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
def stream():
    note("installs", "Success" in adb("install", "-g", sys.argv[2], t=300)); clean(); note("opens", start()); shot("open"); common()
def canon():
    old, new = sys.argv[2:4]; slug = BOOK["chapters"][3]["s"]
    note("1.0.0 installs", "Success" in adb("install", old, t=300)); start(); note("1.0.0 starts", ready() == 1)
    js("localStorage.setItem('canon-app',JSON.stringify({theme:'dark',size:21,last:'',read:{%s:1},pos:{},marks:[],keep:false}));setTimeout(function(){location.reload()},50)" % json.dumps(slug)); time.sleep(4); ready(); time.sleep(3); stop(); clean()
    o = adb("install", "-r", new, t=300); note("1.0.1 installs over 1.0.0", "Success" in o, o[-200:]); start(); note("1.0.1 starts", ready() == 2); shot("updated")
    s = json.loads(js("localStorage.getItem('canon-app')")); note("chapters read and settings are kept", s["theme"] == "dark" and s["size"] == 21 and slug in s["read"], json.dumps(s)[:300])
    note("the app says changed pages still download", not js("document.body.innerText.indexOf('Verified offline edition')>=0"))
    r = js("fetch('book.json?fresh=1').then(function(r){return r.json()}).then(function(b){return b.chapters.length})"); note("online: the website's newest contents list loads", r and r >= 123, str(r))
    note("nothing loads from another website", js("fetch('https://example.com/',{mode:'no-cors'}).then(function(){return new Promise(function(ok){var i=new Image();i.onload=function(){ok(false)};i.onerror=function(){ok(true)};i.src='https://www.wikipedia.org/static/favicon/wikipedia.ico'})})") is True)
    stop(); sh("cmd connectivity airplane-mode enable"); sh("svc wifi disable"); sh("svc data disable"); time.sleep(5); start(); shot("no-internet"); v = ready()
    if v != 2:
        shot("no-internet-later"); print("STATE pid=%s front=%s" % (pid(), front())); print(sh("cat /proc/net/unix | grep -i devtools"))
        print(*[l[:260] for l in adb("logcat", "-d", "-b", "crash,main,system").splitlines() if re.search(r"canon|chromium|WebView|cr_|AndroidRuntime", l)][-60:], sep="\n", flush=True)
    note("starts with no internet", v == 2); w = whole(); note("offline: every page of the book opens", w and w.endswith(" []") and int(w.split(" ")[1]) >= 123, str(w)[:300])
    shot("offline"); sh("cmd connectivity airplane-mode disable"); sh("svc wifi enable"); sh("svc data enable"); time.sleep(8); stop(); time.sleep(5); common()
try: canon() if WHAT == "canon" else stream()
except Exception as e: note("test run", False, repr(e))
(OUT / "logcat.txt").write_text(adb("logcat", "-d")[-2_000_000:])
(OUT / "results.md").write_text("| Check | Result |\n|---|---|\n" + "".join("| %s | %s |\n" % r for r in results))
sys.exit(any(s == "fail" for _, s in results))
