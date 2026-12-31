#!/usr/bin/env python3
"""Updates the real 1.6.0 to 1.6.2 on an emulator, both signed with one throwaway key. Usage: upgrade.py old.apk new.apk outdir

It talks to the app's page the way Chrome's inspector does (allowed on test systems only), so it checks what a person would keep and see.
"""
import json, pathlib, re, subprocess, sys, time, urllib.request
import websocket

OLD, NEW, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True)
PKG = "np.com.santoshkumaradhikari.radio"; ACT = PKG + "/.MainActivity"; HOST = "santoshkumaradhikari.com.np"
results = []
HTTP = ["http://kalika-stream.softnep.com:7740/;", "http://streaming.softnep.net:8047/;", "http://216.55.141.189:8134/;", "http://live.itech.host:9012/stream"]

def plain(v):
    """The stations that only have an http stream."""
    for i, u in enumerate(HTTP):
        js("NRPApp.playStation(%s,0)" % json.dumps("\t".join(["http-%d" % i, "HTTP %d" % i, "Test", "12", "72", "HT", u])))
        s = until(lambda: (lambda x: x if x.split("|")[1] == "http-%d" % i and x[0] in "24" else None)(js("NRPApp.state()")), 25)
        note("%s plays %s" % (v, u), "pass" if s and s[0] == "2" else "unclear", str(s))
        js("NRPApp.stop()"); time.sleep(2)

def adb(*a, t=120):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "ADB TIMEOUT"
def sh(*a, t=120): return adb("shell", *a, t=t)
def note(name, ok, more=""):
    s = ok if isinstance(ok, str) else "pass" if ok else "fail"
    results.append((name, s, more)); print(s.upper(), name, more, flush=True)
def shot(n): (OUT / (n + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def pid(): return sh("pidof", PKG).strip().split(" ")[0]

def page(wait=40):
    end = time.time() + wait
    while time.time() < end:
        try:
            adb("forward", "tcp:9333", "localabstract:webview_devtools_remote_" + pid())
            l = json.load(urllib.request.urlopen("http://127.0.0.1:9333/json", timeout=5))
            l = [x for x in l if x.get("type") == "page"]
            if l: return l[0]
        except (OSError, ValueError): pass
        time.sleep(1)
    raise RuntimeError("the app's page did not appear")

def js(code):
    w = websocket.create_connection(page()["webSocketDebuggerUrl"], timeout=30, suppress_origin=True)
    try:
        w.send(json.dumps({"id": 1, "method": "Runtime.evaluate", "params": {"expression": code, "returnByValue": True, "awaitPromise": True}}))
        while True:
            m = json.loads(w.recv())
            if m.get("id") == 1:
                r = m.get("result", {})
                if "exceptionDetails" in r: raise RuntimeError(json.dumps(r["exceptionDetails"])[:300])
                return r.get("result", {}).get("value")
    finally: w.close()

def until(f, s):
    end = time.time() + s
    while time.time() < end:
        try:
            v = f()
            if v: return v
        except Exception: pass
        time.sleep(1)
    return None

def start(): sh("am", "start", "-W", "-n", ACT); time.sleep(3)
def ready(): return until(lambda: js("document.readyState=='complete' && !!window.NRPApp && NRPApp.version()"), 60)
def signer(): return sh("dumpsys", "package", PKG)
RADIO = "document.getElementById('fRadio').contentWindow"

def main():
    adb("install", "-r", "-g", OLD, t=300); adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
    start(); note("1.6.0 starts", ready() == "1.6.0")
    plain("1.6.0")
    keep = {"nfm-theme": "dark", "patro-lang": "ne", "nfm-test-fav": json.dumps(["a", "b"]), "patro-my": json.dumps([{"t": "Birthday", "y": 2083, "m": 9, "d": 20, "k": "bs"}])}
    js("".join("localStorage.setItem(%s,%s);" % (json.dumps(k), json.dumps(v)) for k, v in keep.items()))
    js("NRPApp.setBool('nepal_time',true);NRPApp.setMyDays(localStorage.getItem('patro-my'))")
    before = js("location.origin")
    # The fault, shown on the old version: a look-alike address opens inside the app.
    js("setTimeout(function(){location.href='https://evil%s/x'},50)" % HOST); time.sleep(6)
    try: gone = page(8)["url"]
    except RuntimeError: gone = "?"
    print("1.6.0 after a look-alike link:", gone, flush=True)
    sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(8); sh("am", "force-stop", PKG)

    out = adb("install", "-r", "-g", NEW, t=300); note("1.6.2 installs over 1.6.0", "Success" in out, out.strip()[-200:] if "Success" not in out else "")
    start(); note("1.6.2 starts", ready() == "1.6.2"); shot("after-update")
    now = js("JSON.stringify([location.origin," + ",".join("localStorage.getItem(%s)" % json.dumps(k) for k in keep) + "])")
    note("favourites, saved days, theme and language are kept", json.loads(now) == [before, *keep.values()], now)
    note("settings in the app are kept", js("NRPApp.getBool('nepal_time',false)===true && NRPApp.getMyDays().indexOf('Birthday')>0"))

    n = until(lambda: js(RADIO + ".eval('ST.length')"), 40) or 0
    note("the station list is there", n > 200, str(n))
    js("setTimeout(function(){location.href='https://evil%s/x'},50)" % HOST); time.sleep(5)
    note("a look-alike address does not open in the app", js("location.host") == HOST, page()["url"])
    js("setTimeout(function(){location.href='http://%s/app/'},50)" % HOST); time.sleep(6); ready()
    note("an http address is changed to https", js("location.href").startswith("https://" + HOST + "/app/"), js("location.href"))
    js("var f=document.createElement('iframe');f.id='x1';f.src='https://example.com/';document.body.appendChild(f);1"); time.sleep(5)
    # A cross-site frame cannot be read; the empty replacement answer has no bridge to use. The request itself must have been answered here.
    log = js("performance.getEntriesByName('https://example.com/').map(function(e){return e.transferSize+':'+e.duration}).join()")
    print("frame of another site:", log, flush=True)
    note("bad input from a page is refused", js("NRPApp.setBool('zz_bad',true);NRPApp.playStation('junk',0);NRPApp.playStation('',-5);NRPApp.setVolume(NaN);NRPApp.setMyDays('not json');"
         "NRPApp.pinWidget('zz')===false && NRPApp.getBool('zz_bad',false)===false && NRPApp.getMyDays().indexOf('Birthday')>0") and bool(pid()))

    plain("1.6.2")
    until(lambda: js(RADIO + ".eval('ST.length')"), 40)
    played = None
    for i in range(12):
        js(RADIO + ".eval('NRPApp.playStation(nativeLine(ST[%d]),0)')" % i)
        s = until(lambda: (lambda v: v if v[0] in "24" else None)(js("NRPApp.state()")), 25)
        print("station", i, s, flush=True)
        if s and s[0] == "2": played = i; break
    if played is None: note("a station plays", "unclear", "no station of 12 answered this emulator")
    else:
        note("a station plays", True, "station %d" % played)
        js(RADIO + ".eval('NRPApp.setStations(ST.map(nativeLine).join(String.fromCharCode(10)))')")   # the page always sends its list before it plays
        sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(12)
        note("it keeps playing in the background", js("NRPApp.state()")[0] == "2")
        sh("cmd", "media_session", "dispatch", "next"); time.sleep(4)
        note("Next from the headset works", js("NRPApp.state()").split("|")[1] != js(RADIO + ".eval('ST[%d].id')" % played), js("NRPApp.state()"))
        start(); js("NRPApp.stop()"); note("Stop works", until(lambda: js("NRPApp.state()")[0] == "0", 10))

    sh("svc", "wifi", "disable"); sh("svc", "data", "disable"); time.sleep(4); sh("am", "force-stop", PKG); start()
    v = ready(); n = until(lambda: js(RADIO + ".eval('ST.length')"), 40) or 0
    note("opens without internet", v == "1.6.2" and n > 200, str(n)); shot("offline")
    sh("svc", "wifi", "enable"); sh("svc", "data", "enable"); time.sleep(5)

    out = sh("monkey", "-p", PKG, "-s", "7", "--throttle", "100", "--pct-syskeys", "0", "-v", "1500", t=420)
    note("1,500 random taps", "Events injected: 1500" in out, "" if "Events injected: 1500" in out else out[-3000:])
    events = adb("logcat", "-b", "events", "-d")
    c = adb("logcat", "-b", "crash", "-d")
    if adb("get-state", t=10).strip() != "device" or not events.strip() or any(
            err in output for err in ("ADB TIMEOUT", "adb: error:", "adb: device", "logcat: failed") for output in (events, c)):
        raise RuntimeError("Device disconnected or logcat unavailable; cannot verify crashes or freezes")
    anr = [l for l in events.splitlines() if "am_anr" in l and PKG in l]
    note("no crash and no freeze", PKG not in c and not anr, (c[-1500:] if PKG in c else "") + "".join(anr))

try: main()
except Exception as e:
    note("test run", False, repr(e)); shot("error")
    print("\n".join("LOG " + l[:240] for l in adb("logcat", "-d").splitlines() if re.search("AndroidRuntime|chromium|RadioPatro|" + re.escape(PKG), l))[-6000:])
(OUT / "results.md").write_text("| Check | Result |\n|---|---|\n" + "".join("| %s | %s |\n" % (a, b) for a, b, _ in results))
# A small station can be off the air: it counts against the update only if the old version could play it a few minutes earlier.
was_off = {a.split(" plays ")[1] for a, s, _ in results if a.startswith("1.6.0 plays") and s != "pass"}
def fine(a, s): return s == "pass" or a.startswith("1.6.0 plays") or (a.startswith("1.6.2 plays") and a.split(" plays ")[1] in was_off)
some = any(a.startswith("1.6.2 plays") and s == "pass" for a, s, _ in results)
sys.exit(not some or any(not fine(a, s) for a, s, _ in results))
