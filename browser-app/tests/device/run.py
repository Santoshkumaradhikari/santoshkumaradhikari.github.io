#!/usr/bin/env python3
"""Drives the real app on an Android emulator, through adb. Usage: run.py app.apk outdir

The pages come from this script and report their own sizes, so nothing has to be read off the screen:
1. A Shorts-style player goes to the floating window and back; the video must be exactly as before.
2. Turning the phone and back. 3. Many tabs, a low-memory signal, and a restart: the last page comes back.
4. Leaving a playing video and opening the app again at once, many times: the app must be back in front each time.
5. Random taps. Any crash of the app fails the run.
6. Privacy (0.5.1): what a page can read, Tor routing through a recording proxy, what private tabs leave on the phone,
   the private-tab lock, downloads over broken connections, and a small ad-blocking measurement.
"""
import hashlib, http.server, json, os, pathlib, random, re, shlex, socket, subprocess, sys, threading, time, urllib.request
from xml.sax.saxutils import escape

APK, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
LAB = os.environ.get("NB_LAB") == "1"
BASE = "np.com.santoshkumaradhikari.browser.gecko"
PKG = BASE + (".lab" if LAB else "")
ACT = PKG + "/" + BASE + ".GeckoBrowserActivity"
PORT, HOST = 8123, "http://10.0.2.2:8123"
OUT.mkdir(parents=True, exist_ok=True)
sizes, seen, results, referers = [], [], [], []
FILES, PAGES = {}, {}
lock = threading.Lock()

PLAYER = """<!doctype html><html><head><meta name=viewport content="width=device-width,initial-scale=1"><title>Player KIND</title><style>
html,body{margin:0;height:100%;background:#000;overflow:hidden}#reel{position:relative;height:100vh;overflow:hidden}
#shorts-player{position:relative;overflow:hidden;width:100%}#shorts-player video{position:absolute}</style></head><body>
<ytm-reel-item-renderer is-active id=reel><div id=shorts-player class=html5-video-player><video muted loop playsinline></video></div></ytm-reel-item-renderer>
<script>
const box=document.getElementById("shorts-player"),v=document.querySelector("video"),KIND_="KIND";let last=0,t;
function size(){const w=innerWidth,h=innerHeight,s=Math.max(w/v.videoWidth,h/v.videoHeight)||1,W=Math.round(v.videoWidth*s),H=Math.round(v.videoHeight*s);
v.style.width=W+"px";v.style.height=H+"px";v.style.left=Math.round((w-W)/2)+"px";v.style.top=Math.round((h-H)/2)+"px";
box.style.height=(KIND_==="reads"?Math.min(h,v.getBoundingClientRect().height):h)+"px";}
addEventListener("resize",()=>{if(KIND_==="keeps"&&last&&innerWidth>=last)return;last=innerWidth;clearTimeout(t);t=setTimeout(size,30);});
const c=document.createElement("canvas");c.width=180;c.height=320;const g=c.getContext("2d");let n=0;
setInterval(()=>{g.fillStyle="hsl("+(n+=3)%360+" 60% 45%)";g.fillRect(0,0,180,320);g.fillStyle="#fff";g.font="60px sans-serif";g.fillText("TOP",20,60);g.fillText("END",20,310)},40);
v.srcObject=c.captureStream(25);v.onloadedmetadata=()=>{last=innerWidth;size();v.play()};
setInterval(()=>{const r=v.getBoundingClientRect(),b=box.getBoundingClientRect();
fetch("/size",{method:"POST",body:JSON.stringify({kind:KIND_,win:[innerWidth,innerHeight],video:[r.left,r.top,r.width,r.height].map(Math.round),box:Math.round(b.height),playing:!v.paused})}).catch(()=>{})},400);
</script></body></html>"""


class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def send(self, body, kind="text/html; charset=utf-8"):
        b = body.encode()
        self.send_response(200); self.send_header("content-type", kind); self.send_header("content-length", str(len(b)))
        self.send_header("cache-control", "no-store"); self.end_headers()
        try: self.wfile.write(b)
        except OSError: pass
    def do_GET(self):
        with lock:
            seen.append(self.path)
            referers.append((self.path, self.headers.get("referer")))
        if self.path == "/synthetic-fullscreen.webm":
            data=(OUT/"fullscreen-fixture.webm").read_bytes()
            self.send_response(200); self.send_header("Content-Type","video/webm")
            self.send_header("Content-Length",str(len(data))); self.end_headers()
            try: self.wfile.write(data)
            except OSError: pass
            return
        if self.path.startswith("/file/"): return self.file()
        if self.path in PAGES or self.path.split("?")[0] in PAGES: return self.send(PAGES[self.path.split("?")[0]].replace("TAG", re.sub(r"\W", "", self.path.split("?")[-1])))
        if self.path.startswith("/player/"): self.send(PLAYER.replace("KIND", re.sub(r"\W", "", self.path[8:])))
        elif self.path.startswith("/style.css"): self.send("body{background:#eef}", "text/css")
        elif self.path.startswith("/photo.png"): self.send("<svg xmlns='http://www.w3.org/2000/svg' width='40' height='40'><rect width='40' height='40' fill='green'/></svg>", "image/svg+xml")
        else: self.send("<!doctype html><title>Page %s</title><meta name=viewport content='width=device-width'><link rel=stylesheet href='/style.css?%s'><img src='/photo.png?%s'><h1>%s</h1><p>%s</p><a href='/tab/link'>link</a><input><video controls></video>" % (self.path[-3:], self.path[5:], self.path[5:], re.sub(r"[^\w/]", "", self.path), "text " * 3000))
    def file(self):
        """A download with a strong ETag and ranges, whose connections are cut or slowed as planned."""
        name = self.path.split("/")[2]
        data, plan = FILES[name]["data"], FILES[name]
        with lock:
            plan["asked"].append(self.headers.get("range"))
            plan.setdefault("requests",[]).append([self.headers.get("range"),self.headers.get("if-range")])
            cut = plan["cuts"].pop(0) if plan["cuts"] else None
        m = re.match(r"bytes=(\d+)-(\d*)", self.headers.get("range") or "")
        part = bool(m) and self.headers.get("if-range") == '"v1"'
        a = int(m.group(1)) if part else 0
        b = int(m.group(2)) if part and m.group(2) else len(data) - 1
        self.send_response(206 if part else 200)
        for k, v in (("content-type", "application/octet-stream"), ("etag", '"v1"'), ("accept-ranges", "bytes"), ("content-length", str(b + 1 - a)),
                     ("content-disposition", 'attachment; filename="%s"' % plan.get("filename",name)), ("connection", "close")): self.send_header(k, v)
        if part: self.send_header("content-range", "bytes %d-%d/%d" % (a, b, len(data)))
        self.end_headers()
        self.close_connection = True
        end = min(b + 1, a + cut) if cut else b + 1
        try:
            for i in range(a, end, 65536):
                stop=min(end,i+65536)
                if "staged" in plan and not plan["release"].is_set():
                    boundary=plan["staged"]
                    if stop>=boundary:
                        if i<boundary:self.wfile.write(data[i:boundary])
                        with lock: plan["sent"]=max(plan.get("sent",0),min(stop,boundary))
                        plan["at_gate"].set()
                        if not plan["release"].wait(180):return
                        if stop>max(i,boundary):self.wfile.write(data[max(i,boundary):stop])
                    else:
                        self.wfile.write(data[i:stop])
                        with lock: plan["sent"]=max(plan.get("sent",0),stop)
                else:self.wfile.write(data[i:stop])
                if plan["slow"]: time.sleep(plan["slow"])
        except OSError: pass
    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("content-length", 0)))
        try:
            with lock: sizes.append((time.time(), json.loads(body)))
        except ValueError: pass
        self.send("ok", "text/plain")


def adb(*a, check=False, timeout=90):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=timeout, errors="replace")
    except subprocess.TimeoutExpired as e:
        def decode(v): return v.decode(errors="replace") if isinstance(v,bytes) else (v or "")
        detail = decode(e.stdout) + decode(e.stderr) + "\nADB TIMEOUT: " + " ".join(a)
        if check: raise RuntimeError(detail)
        return detail
    if check and r.returncode: raise SystemExit("adb " + " ".join(a) + ": " + r.stdout + r.stderr)
    return r.stdout + r.stderr

def shell(*a, **k): return adb("shell", *a, **k)
def shot(name):
    try: (OUT / (name + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
    except subprocess.TimeoutExpired: pass
def alive(): return bool(shell("pidof", PKG).strip())
def crashes():
    t = adb("logcat", "-b", "crash", "-d")
    return [x for x in re.findall(r"Process: (\S+?),? ", t) + re.findall(r">>> (\S+) <<<", t) if x.split(":")[0] == PKG], t
EXITS = {}
def exits():
    """Android's own record of why each process of the app ended. Read before the app's data is cleared, because that clears the record."""
    if int(shell("getprop", "ro.build.version.sdk").strip() or 0) < 30: return []
    new = []
    for part in re.split(r"ApplicationExitInfo #\d+:", shell("dumpsys", "activity", "exit-info", PKG))[1:]:
        f = {k: (m.group(1).strip() if (m := re.search(r, part)) else "") for k, r in {"at": r"timestamp=(\S+ \S+)", "pid": r"pid=(\d+)", "process": r" process=(\S+)",
             "reason": r" reason=(\d+ \([^)]*\))", "sub": r"subreason=(\d+ \([^)]*\))", "why": r"description=(.*?)(?: state=|\n)", "status": r"status=(\d+)"}.items()}
        if (key := f["at"] + f["pid"]) not in EXITS: EXITS[key] = f; new.append(f)
    return new
def died(): return [f for f in EXITS.values() if f["process"].split(":")[0] == PKG and re.match(r"(4|5|6|7) ", f["reason"])]
def note(name, state, more=""):
    results.append({"check": name, "result": state, "detail": more}); print(state.upper(), name, more, flush=True)
def open_(path): shell("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", HOST + path, "-n", ACT)
def front(): shell("am", "start", "-W", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", ACT)
def latest(kind, since):
    with lock: l = [s for t, s in sizes if t > since and s["kind"] == kind]
    return l[-1] if l else None
def until(fn, seconds, every=0.5):
    end = time.time() + seconds
    while time.time() < end:
        v = fn()
        if v: return v
        time.sleep(every)
    return None
def settled(kind, seconds, ok=lambda s: True):
    """The size once two reports in a row are the same."""
    began = time.time()
    def two():
        with lock: l = [s for t, s in sizes if t > began and s["kind"] == kind]
        return l[-1] if len(l) > 2 and l[-1] == l[-2] and ok(l[-1]) else None
    return until(two, seconds)


def network():
    """The emulator's own network comes up some seconds after Android says it has started."""
    def there():
        if "/probe" in seen: return True
        shell("printf 'GET /probe HTTP/1.0\\r\\n\\r\\n' | toybox nc -w 3 10.0.2.2 %d" % PORT, timeout=15)
        return "/probe" in seen or "1 received" in shell("ping", "-c", "1", "-W", "2", "10.0.2.2", timeout=15)
    ok = until(there, 90, 1)
    print("network", "ready" if ok else "not seen", flush=True)

def why(name=None):
    """What to read in the job's log when a start fails; with a name, the whole log of that moment is kept too."""
    if name:
        (OUT / ("log-%s.txt" % name)).write_text(adb("logcat", "-d")[-900_000:] + "\n===== activities\n" + shell("dumpsys", "activity", "activities")[-60000:]
                                                 + "\n===== events\n" + adb("logcat", "-b", "events", "-d")[-60000:] + "\n===== asked\n" + "\n".join(seen[-40:]))
    keep = [l for l in adb("logcat", "-d").splitlines() if re.search(r"NepalBrowser|Gecko|ActivityTaskManager|AndroidRuntime|Exception|" + re.escape(PKG), l)]
    print("pages asked for:", seen[-10:], "| running:", alive(), flush=True)
    print("\n".join("LOG " + l[:300] for l in keep[-90:]), flush=True)

def local_fixture_config():
    if not LAB: return
    # Only the debug emulator fixture uses cleartext localhost. The blocking level stays Lab's own (Maximum).
    xml = '<?xml version="1.0" encoding="utf-8"?><map><boolean name="https_only" value="false" /><int name="level" value="3" /><boolean name="lab_init" value="true" /></map>'
    cmd = "mkdir -p shared_prefs && printf %s " + shlex.quote(xml) + " > shared_prefs/nb.xml"
    shell("run-as " + PKG + " sh -c " + shlex.quote(cmd), check=True)

def clean_starts():
    """A new installation that is opened by a link from another app, right after the emulator started and three more times."""
    good = []
    for n in range(8):
        if n:
            exits(); shell("pm", "clear", PKG); time.sleep(3); adb("logcat", "-c")
        # Clearing the app also takes this permission away. Without it Android's own question covers the first video,
        # and a covered app does not go to the floating window.
        shell("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
        local_fixture_config()
        path = "/tab/start%d" % n
        began = time.time()
        open_(path)
        ok = bool(until(lambda: path in seen, 100)) and alive()
        # The page's own style and picture must arrive too: the block lists are still loading at this moment.
        parts = ["/style.css?" + path[5:], "/photo.png?" + path[5:]]
        whole = ok and bool(until(lambda: all(p in seen for p in parts), 30))
        if ok and not whole: print("missing parts:", [p for p in parts if p not in seen], flush=True)
        ok = whole
        good.append(ok); print("clean start", n, ok, "%.0f s" % (time.time() - began), [f for f in exits() if f["process"] == PKG and "clear data" not in f["why"]], flush=True)
        if not ok: why("start-%d" % n)
        time.sleep(6); shot("first-start-%d" % n)
    note("a new installation opens a link", "pass" if all(good) else "unclear" if all(good[1:]) else "fail", str(good))
    # Do not reinstall the identical package here: that stops its process just as the first video is opened.
    # The four fresh-install/start paths above still ran.

def floating():
    for kind in ("plain", "reads", "keeps"):
        open_("/player/" + kind)
        before = settled(kind, 60, lambda s: s["playing"] and s["video"][3] > 100)
        if not before: note("floating " + kind, "fail", "the page did not play: " + json.dumps(latest(kind, 0))); shot("fail-" + kind); why(); continue
        time.sleep(3)
        shot(kind + "-1-before")
        shell("input", "keyevent", "KEYCODE_HOME")
        small = until(lambda: (lambda s: s if s and s["win"][0] < before["win"][0] * .8 else None)(latest(kind, time.time() - 1.5)), 15)
        time.sleep(2); shot(kind + "-2-floating")
        if not small: note("floating " + kind, "unclear", "this emulator did not open a floating window")
        front()
        after = settled(kind, 30, lambda s: s["win"] == before["win"])
        time.sleep(2); after = latest(kind, time.time() - 3) or after
        shot(kind + "-3-after")
        same = after and after["win"] == before["win"] and after["video"] == before["video"] and after["box"] == before["box"]
        note("back from floating " + kind, "pass" if same else "fail", json.dumps({"before": before, "after": after}))

def rotate():
    open_("/player/plain")
    before = settled("plain", 40, lambda s: s["video"][3] > 100)
    shell("settings", "put", "system", "accelerometer_rotation", "0")
    shell("settings", "put", "system", "user_rotation", "1"); time.sleep(5); shot("rotated")
    shell("settings", "put", "system", "user_rotation", "0")
    after = settled("plain", 30, lambda s: before and s["win"] == before["win"])
    note("turning the phone", "pass" if before and after and after["video"] == before["video"] else "fail", json.dumps([before, after]))

def many_tabs():
    for i in range(24):
        open_("/tab/%d" % i); time.sleep(1.2)
        if not alive(): note("many tabs", "fail", "stopped at tab %d" % i); return
    time.sleep(6)
    shell("am", "send-trim-memory", PKG, "RUNNING_CRITICAL"); time.sleep(4)
    ok = alive()
    open_("/tab/after")
    loaded = until(lambda: any(p == "/tab/after" for p in seen), 20)
    note("24 tabs and low memory", "pass" if ok and loaded and alive() else "fail")
    time.sleep(4); shell("input", "keyevent", "KEYCODE_HOME"); time.sleep(3)
    shell("am", "force-stop", PKG)
    with lock: seen.clear()
    front()
    back = until(lambda: any(p == "/tab/after" for p in seen), 40)
    time.sleep(3); shot("restarted")
    note("the last page comes back after a restart", "pass" if back else "fail", ", ".join(seen[:5]))

def focus_matches(dump, package):
    """Match InputDispatcher's actual focused window on old and new Android."""
    modern = re.search(r"(?m)^ *FocusedWindows:[ \t]*\n((?:[ \t]+displayId=[^\n]*\n?)+)", dump)
    if modern:
        return bool(re.search(r"(?<![\w.])" + re.escape(package) + r"/", modern.group(1)))
    # Android 8 InputDispatcher.cpp dumpDispatchStateLocked prints singular
    # FocusedWindow: name='...'. Do NOT use FocusedApplication or the list of windows.
    legacy = re.search(r"(?m)^ *FocusedWindow: name='([^'\n]*)'[ \t]*$", dump)
    return bool(legacy and re.search(r"(?<![\w.])" + re.escape(package) + r"/", legacy.group(1)))


def focused():
    """The window that Android really gives taps to, not merely a resumed activity."""
    return focus_matches(shell("dumpsys", "input"), PKG)


def test_focus_parser():
    package = "np.example.browser"
    name = "Window{123 u0 " + package + "/.Activity}"
    old = "  FocusedWindow: name='" + name + "'\n"
    new = "  FocusedWindows:\n    displayId=0, name='" + name + "'\n"
    assert focus_matches(old, package) and focus_matches(new, package)
    assert not focus_matches("  FocusedApplication: name='" + name + "'\n", package)
    assert not focus_matches("  FocusedWindow: name='<null>'\n" + "  Windows:\n    " + name, package)
    overlay = "  FocusedWindow: name='Window{abc u0 com.android.systemui/.Dialog}'\n"
    assert not focus_matches(overlay + old.replace("FocusedWindow:", "Windows:"), package)
    assert not focus_matches(new.replace(package, "other." + package), package)
    print("PASS actual focused window parser: Android 8 and modern", flush=True)

def is_small(): return "mode=pinned" in shell("dumpsys", "activity", "activities")
def system_log():
    """What Android's own window code said, for the job's log."""
    keep = [l for l in adb("logcat", "-d").splitlines()
            if re.search(r"WindowManagerShell|WM Shell|Pip|ShellTransition|Transition|WindowRefresh|NepalWindow|not come back|Hide layer|InputDispatcher|ANR in", l)]
    once, last = [], ""
    for l in keep:                          # "Hide layer" is written for every picture
        text = l[33:]
        if text != last or "Hide layer" not in text: once.append(l)
        last = text
    print("\n".join("LOG " + l[:260] for l in once[-90:]), flush=True)
    ours = [l for l in adb("logcat", "-b", "events", "-d").splitlines()
            if re.search(r"wm_(on_\w+_called|enter_pip|new_intent|create_activity|stop_activity)|input_focus", l) and (PKG in l or "WindowRefresh" in l or "null window" in l)]
    print("\n".join("EVENT " + l[:220] for l in ours[-40:]), flush=True)
def stuck():
    """Android names the app as the open one, full size, and still gives it no taps."""
    return "topResumedActivity=" in (t := shell("dumpsys", "activity", "activities")) and bool(re.search(r"topResumedActivity=.*" + re.escape(PKG) + "/", t)) and not focused() and not is_small()
def refreshes():
    return sum("wm_create_activity" in l and "WindowRefresh" in l for l in adb("logcat", "-b", "events", "-d").splitlines())

def quick_return():
    """The app is opened while Android is still making its floating window. Android 14 can then lose the app's picture."""
    open_("/player/plain")
    if not settled("plain", 60, lambda s: s["playing"]): note("opening the app at once after leaving", "fail", "the page did not play"); return
    start = "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n " + ACT
    lost, tries, was = [], 0, refreshes()
    for turn in range(int(os.environ.get("NB_RETURNS", "3"))):
        for wait in (0, .2, .4, .6, .8, 1.0, 1.3, 1.7):
            tries += 1
            shell("(sleep %s; %s) >/dev/null 2>&1 & input keyevent KEYCODE_HOME; wait" % (wait, start))
            time.sleep(1)
            if not until(focused, 12):
                # The app was opened before Home arrived: it is a floating window or behind the home screen, as it should be.
                black = stuck()
                if not black: front()
                if black or not until(lambda: focused() and not is_small(), 12):
                    lost.append(wait); shot("lost-window-%d" % len(lost))
                    if len(lost) <= 3: system_log()
                    shell("am", "force-stop", PKG); time.sleep(2); open_("/player/plain")
            if not until(lambda: (latest("plain", time.time() - 2) or {}).get("playing"), 15): open_("/player/plain"); time.sleep(4)
    anrs = [l for l in adb("logcat", "-b", "events", "-d").splitlines() if "am_anr" in l and PKG in l]
    note("opening the app at once after leaving", "fail" if lost or anrs or not alive() else "pass",
         "%d times; lost %s; window brought back by the app %d times %s" % (tries, lost, refreshes() - was, anrs))
    if not lost: system_log()                # how it was brought back

def random_taps():
    for seed in (11, 23, 47):
        front(); time.sleep(3)
        out = shell("monkey", "-p", PKG, "-s", str(seed), "--throttle", "100", "--pct-syskeys", "0", "--pct-appswitch", "4",
                    "--ignore-timeouts", "--ignore-security-exceptions", "-v", "1500", timeout=420)
        (OUT / ("monkey-%d.txt" % seed)).write_text(out[-20000:])
        eventlog = adb("logcat", "-b", "events", "-d")
        anrs = [l for l in eventlog.splitlines() if "am_anr" in l and PKG in l]
        bad = "// CRASH: " + PKG in out or "Events injected: 1500" not in out or ("ANR in " + PKG) in out or bool(anrs)
        note("1,500 random taps, run %d" % seed, "fail" if bad else "pass",
             ("\n".join(l for l in out.splitlines() if l.startswith("// ") or "ADB TIMEOUT" in l)[-1300:]
             + "\n" + "\n".join(anrs)[-800:]) if bad else "")
        print("windows brought back by the app so far:", refreshes(), flush=True)
        if bad:
            system_log()
            (OUT / ("monkey-%d-input.txt" % seed)).write_text(shell("dumpsys", "input")[-200000:])
            (OUT / ("monkey-%d-focus.txt" % seed)).write_text(shell("dumpsys","window","windows")[-200000:])
            (OUT / ("monkey-%d-anr.txt" % seed)).write_text(shell("dumpsys","activity","lastanr")[-300000:])
            (OUT / ("monkey-%d-events.txt" % seed)).write_text(eventlog[-500000:])
        shot("monkey-%d" % seed)



# ================= privacy (0.5.1) =================

PORT2, SOCKS = 8124, 9050
PAGES["/probe"] = """<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>Probe</title><body><canvas id=c width=200 height=40></canvas><script>
(async()=>{const r={kind:"probe:TAG"},put=(k,f)=>{try{r[k]=f()}catch(e){r[k]="error "+e}};
put("cores",()=>navigator.hardwareConcurrency);put("zone",()=>Intl.DateTimeFormat().resolvedOptions().timeZone);put("offset",()=>new Date(2026,6,1).getTimezoneOffset());
put("screen",()=>[screen.width,screen.height]);put("win",()=>[innerWidth,innerHeight]);put("memory",()=>"deviceMemory" in navigator);
put("wasm",()=>typeof WebAssembly);put("gpc",()=>navigator.globalPrivacyControl===true);put("audio",()=>typeof AudioContext);put("rtc",()=>typeof RTCPeerConnection);
put("agent",()=>navigator.userAgent);put("languages",()=>navigator.languages.join());
put("gpu",()=>{const g=document.createElement("canvas").getContext("webgl");if(!g)return null;const e=g.getExtension("WEBGL_debug_renderer_info");return g.getParameter(e?e.UNMASKED_RENDERER_WEBGL:g.RENDERER)});
const hash=()=>{const c=document.getElementById("c"),g=c.getContext("2d");g.clearRect(0,0,200,40);g.fillStyle="#f60";g.fillRect(5,5,60,20);g.fillStyle="#069";g.font="16px sans-serif";g.fillText("Nepal 1,2.3",4,22);let h=0;for(const x of c.toDataURL())h=(h*31+x.charCodeAt(0))|0;return h};
put("canvas",()=>[hash(),hash()]);put("pixels",()=>document.getElementById("c").getContext("2d").getImageData(0,0,200,40).data.length);
put("glpixels",()=>{const c=document.createElement("canvas");c.width=c.height=8;const g=c.getContext("webgl");if(!g)return null;g.clearColor(1,.5,0,1);g.clear(g.COLOR_BUFFER_BIT);const d=new Uint8Array(256);g.readPixels(0,0,8,8,g.RGBA,g.UNSIGNED_BYTE,d);return [d[0],d[1],d[3]]});
try{const o=new OfflineAudioContext(1,2000,44100),s=o.createOscillator();s.connect(o.destination);s.start();const d=(await o.startRendering()).getChannelData(0);r.sound=[d.length,d.some(x=>x!==0)]}catch(e){r.sound="error "+e}
r.addresses=[];try{const pc=new RTCPeerConnection();pc.createDataChannel("x");pc.onicecandidate=e=>{if(e.candidate)r.addresses.push(e.candidate.candidate)};await pc.setLocalDescription(await pc.createOffer());await new Promise(k=>setTimeout(k,3000));pc.close()}catch(e){}
const i=new Image();i.referrerPolicy="unsafe-url";i.src="http://10.0.2.2:8124/referrer?TAG";await new Promise(k=>setTimeout(k,1500));
await fetch("/size",{method:"POST",body:JSON.stringify(r)})})()</script>"""
PAGES["/consent"] = """<!doctype html><title>Consent</title><div style="position:fixed;bottom:0"><button id="onetrust-accept-btn-handler" onclick="say('accept')">Accept</button><button id="onetrust-reject-all-handler" onclick="say('reject')">Reject all</button></div>
<script>function say(x){fetch("/size",{method:"POST",body:JSON.stringify({kind:"consent:TAG",answer:x})})}</script>"""
PAGES["/keep"] = """<!doctype html><title>TAG</title><h1>TAG</h1><script>
document.cookie="mark=TAG;max-age=9999999";localStorage.mark="TAG";sessionStorage.mark="TAG";
const o=indexedDB.open("TAG",1);o.onupgradeneeded=()=>o.result.createObjectStore("s");o.onsuccess=()=>{const t=o.result.transaction("s","readwrite");t.objectStore("s").put("TAG","k");t.oncomplete=done;t.onerror=done};o.onerror=done;
let sent=0;function done(){if(sent++)return;fetch("/size",{method:"POST",body:JSON.stringify({kind:"keep:TAG",cookie:document.cookie})})}setTimeout(done,4000)</script>"""

TORPAGE = """<!doctype html><title>Tor page</title><img src="http://third.example/pic"><img src="http://10.0.2.2:8123/direct-MARK"><script>
(async()=>{const r={kind:"tor",rtc:typeof RTCPeerConnection,addresses:[]};try{fetch("http://second.example/f",{mode:"no-cors"}).catch(()=>{});navigator.sendBeacon("http://beacon.example/b","x");new WebSocket("ws://sock.example/ws")}catch(e){}
try{const pc=new RTCPeerConnection();pc.createDataChannel("x");pc.onicecandidate=e=>{if(e.candidate)r.addresses.push(e.candidate.candidate)};await pc.setLocalDescription(await pc.createOffer())}catch(e){r.refused=String(e)}
await new Promise(k=>setTimeout(k,3000));await fetch("/report",{method:"POST",body:JSON.stringify(r)})})()</script>"""

class Proxy:
    """A SOCKS5 server that answers everything itself and writes down who asked for what, and how."""
    def __init__(self, mark):
        self.mark, self.asked, self.reports, self.open = mark, [], [], True
        self.s = socket.socket(); self.s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.s.bind(("127.0.0.1", SOCKS)); self.s.listen(50)
        threading.Thread(target=self.loop, daemon=True).start()
    def loop(self):
        while self.open:
            try: c, _ = self.s.accept()
            except OSError: return
            threading.Thread(target=self.serve, args=(c,), daemon=True).start()
    def serve(self, c):
        f = c.makefile("rb"); c.settimeout(20)
        try:
            ver, n = f.read(2); ways = f.read(n); user = ""
            if 2 in ways:
                c.sendall(b"\x05\x02"); f.read(1); user = f.read(f.read(1)[0]).decode(); f.read(f.read(1)[0]); c.sendall(b"\x01\x00")
            else: c.sendall(b"\x05\x00")
            _, cmd, _, kind = f.read(4)
            host = f.read(f.read(1)[0]).decode() if kind == 3 else socket.inet_ntoa(f.read(4)) if kind == 1 else "ipv6:" + f.read(16).hex()
            port = int.from_bytes(f.read(2), "big")
            with lock: self.asked.append({"user": user, "host": host, "port": port, "name": kind == 3})
            c.sendall(b"\x05\x00\x00\x01\x7f\x00\x00\x01\x00\x01")
            while True:
                line = f.readline().decode("latin-1").split()
                if len(line) < 2: return
                size = 0
                while (h := f.readline()) not in (b"\r\n", b"\n", b""):
                    if h.lower().startswith(b"content-length:"): size = int(h.split(b":")[1])
                body = f.read(size) if size else b""
                if line[1] == "/report":
                    with lock: self.reports.append(json.loads(body))
                page = TORPAGE.replace("MARK", self.mark).encode() if line[1].startswith("/torpage") else b"ok"
                c.sendall(b"HTTP/1.1 200 OK\r\ncontent-type: text/html\r\ncache-control: no-store\r\ncontent-length: %d\r\n\r\n" % len(page) + page)
        except (OSError, ValueError, IndexError, TypeError): pass
        finally: c.close()
    def close(self):
        self.open = False
        try: self.s.shutdown(socket.SHUT_RDWR)
        except OSError: pass
        self.s.close()

def configure(**settings):
    """A new installation with these settings already chosen."""
    exits(); shell("pm", "clear", PKG); time.sleep(2)
    for p in ("POST_NOTIFICATIONS", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"): shell("pm", "grant", PKG, "android.permission." + p)
    base = {"https_only": False, "https_first": False, "gecko_migrated": True, "daily_update": False, "level": 1}
    if LAB: base.update(lab_init=True, level=3)
    base.update(settings)
    rows = "".join('<boolean name="%s" value="%s" />' % (k, str(v).lower()) if isinstance(v, bool) else '<int name="%s" value="%d" />' % (k, v) if isinstance(v, int)
                   else '<string name="%s">%s</string>' % (k, escape(v)) for k, v in base.items())
    xml = '<?xml version="1.0" encoding="utf-8"?><map>' + rows + "</map>"
    shell("run-as " + PKG + " sh -c " + shlex.quote("mkdir -p shared_prefs && printf %s " + shlex.quote(xml) + " > shared_prefs/nb.xml"), check=True)

def link(url): shell("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", shlex.quote(url), "-n", ACT)
def screen():
    for _ in range(4):
        x = adb("exec-out", "uiautomator", "dump", "/dev/tty", timeout=40)
        if "<hierarchy" in x: return x
        time.sleep(1.5)
    return ""
def tap(words, seconds=15):
    def there():
        for node in re.findall(r"<node [^>]*>", screen()):
            t = re.search(r' text="([^"]*)"', node); d = re.search(r'content-desc="([^"]*)"', node); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
            if b and any(re.fullmatch(words, x.group(1), re.I) for x in (t, d) if x and x.group(1)):
                x1, y1, x2, y2 = map(int, b.groups()); return (x1 + x2) // 2, (y1 + y2) // 2
        return None
    at = until(there, seconds, 1)
    if at: shell("input", "tap", *map(str, at)); time.sleep(1)
    return bool(at)
def clear_launcher_dialog():
    # System Pixel Launcher ANRs demonstrably overlaid our healthy app in
    # CI. Never dismiss a browser crash dialog or a credential prompt.
    xml=screen()
    if "Pixel Launcher isn" in xml and "responding" in xml:
        shot("system-launcher-anr-"+str(int(time.time())))
        if tap("Close app",8): front(); time.sleep(3)
        return True
    return False
def info(name, value): results.append({"check": name, "result": "info", "detail": value}); print("INFO", name, value, flush=True)
def probe(tag):
    link(HOST + "/probe?" + tag); return until(lambda: latest("probe:" + tag, 0), 45)

def readings():
    """What a page can read, with the recommended settings and with the strongest ones."""
    shell("cmd", "alarm", "set-timezone", "Asia/Kathmandu"); time.sleep(1)
    configure()
    front(); time.sleep(12)
    a = probe("standard")
    if not a: note("a page's readings", "fail", "the page did not report"); why(); return
    info("readings, recommended settings", json.dumps(a))
    ref = [r for p, r in referers if p == "/referrer?standard"]
    note("other sites do not learn the page you came from", "pass" if ref and ref[-1] in (None, "", HOST + "/") else "fail", str(ref))
    wrong = {k: v for k, v in a.items() if isinstance(v, str) and v.startswith("error")}
    note("canvas, WebGL and audio still work for pages", "pass" if not wrong and a["pixels"] == 32000 and a["glpixels"] and a["glpixels"][0] > 240 and a["sound"][1] else "fail", json.dumps([wrong, a["pixels"], a["glpixels"], a["sound"]]))
    note("two equal drawings read the same", "pass" if isinstance(a["canvas"], list) and a["canvas"][0] == a["canvas"][1] else "fail", str(a["canvas"]))
    own = [x for x in a["addresses"] if re.search(r" (10|192|172|fe80|fd)[.:0-9a-f]", x)]
    note("video calls do not show the phone's own address", "pass" if not own else "fail", str(a["addresses"]))
    note("the Do Not Sell signal is sent; memory size is not", "pass" if a["gpc"] is True and a["memory"] is False else "fail")
    link(HOST + "/consent?one"); got = until(lambda: latest("consent:one", 0), 30)
    note("a cookie notice is answered with Reject", "pass" if got and got["answer"] == "reject" else "fail", str(got))
    configure(cookie_reject=False); front(); time.sleep(10)
    link(HOST + "/consent?two"); note("the cookie switch turns it off", "pass" if not until(lambda: latest("consent:two", 0), 12) else "fail")
    configure(strict_privacy=True, extreme_fingerprint=True, hardware_lockdown=True, safer_js=True, utc_time=True, screen_guard=True, letterbox=True, webrtc_policy="disable_non_proxied_udp")
    front(); time.sleep(14)
    shell("am", "force-stop", PKG); front(); time.sleep(14)          # engine parts are chosen when a page process starts
    b = probe("extreme")
    if not b: note("readings with the strongest settings", "fail", "the page did not report"); why(); return
    info("readings, strongest settings", json.dumps(b))
    note("time zone hidden", "pass" if a["offset"] == -345 and b["offset"] == 0 and b["zone"] != a["zone"] else "fail", str([a["zone"], a["offset"], b["zone"], b["offset"]]))
    note("hardware lockdown: no WebGL, no web audio", "pass" if b["gpu"] is None and b["audio"] == "undefined" and a["gpu"] else "fail", str([a["gpu"], a["audio"], b["gpu"], b["audio"]]))
    note("hardened engine: no WebAssembly", "pass" if a["wasm"] == "object" and b["wasm"] == "undefined" else "fail", str([a["wasm"], b["wasm"]]))
    note("page size rounded, screen size hidden", "pass" if b["win"][0] % 50 == 0 and b["win"][1] % 100 == 0 and b["screen"] != a["screen"] else "fail", str([a["screen"], a["win"], b["screen"], b["win"]]))

def files_with(mark):
    out = shell("run-as " + PKG + " sh -c " + shlex.quote("grep -rl " + mark + " . 2>/dev/null"))
    return [l for l in out.split() if l.startswith("./")]

def traces():
    """A page marks everything it can. After closing, nothing of a private tab may be on the phone; a regular tab shows the search works."""
    for private in (False, True):
        mark = "Mark" + hashlib.sha256(os.urandom(8)).hexdigest()[:16]
        configure(private_default=private); front(); time.sleep(10)
        link(HOST + "/keep?" + mark)
        done = until(lambda: latest("keep:" + mark, 0), 40)
        time.sleep(6); shell("input", "keyevent", "KEYCODE_HOME"); time.sleep(4)
        shell("am", "force-stop", PKG); time.sleep(1); front(); time.sleep(12)
        left = files_with(mark)
        again = mark in screen()
        if private: note("private tabs leave nothing on the phone", "pass" if done and not left and not again else "fail", "loaded %s, files %s, reopened %s" % (bool(done), left, again))
        else: note("the search does find a regular tab", "pass" if done and left else "fail", str(left[:12]))

def tor():
    mark = "T" + hashlib.sha256(os.urandom(8)).hexdigest()[:10]
    shell("true"); adb("reverse", "tcp:%d" % SOCKS, "tcp:%d" % SOCKS)
    configure(tor_private=True, private_default=True)
    p = Proxy(mark)
    try:
        front(); time.sleep(14)
        for site in ("one", "two"):
            link("http://www.%s.example/torpage" % site)
            until(lambda: len(p.reports) >= (1 if site == "one" else 2), 40)
        time.sleep(5)
        hosts = {x["host"]: x for x in p.asked}
        info("Tor test, connections at the proxy", json.dumps(p.asked)[:3000])
        want = {"www.one.example", "www.two.example", "third.example", "second.example", "beacon.example"}
        note("private tabs go through the Tor proxy, names included", "pass" if want <= set(hosts) and all(hosts[h]["name"] for h in want) else "fail", str(sorted(hosts)))
        direct = [s for s in seen if s.startswith("/direct-" + mark)]
        note("no direct connection from a Tor tab", "pass" if not direct and "10.0.2.2" in hosts else "fail", str([direct, "10.0.2.2" in hosts]))
        users = {h: hosts[h]["user"] for h in ("www.one.example", "www.two.example") if h in hosts}
        note("each site has its own Tor route", "pass" if len(set(users.values())) == 2 and all(users.values()) else "fail", str(users))
        note("no video-call addresses in a Tor tab", "pass" if p.reports and all(not r["addresses"] for r in p.reports) else "fail", json.dumps(p.reports)[:600])
    finally:
        if len(p.reports) < 2: shot("tor"); why("tor")
        p.close(); adb("reverse", "--remove", "tcp:%d" % SOCKS)
    time.sleep(2)
    link(HOST + "/closed-" + mark); link("http://10.0.2.2:%d/closed2-%s" % (PORT2, mark)); time.sleep(20)
    note("Tor gone: nothing loads, nothing goes out directly", "pass" if not [s for s in seen if mark in s and "closed" in s] and alive() else "fail", str([s for s in seen if mark in s]))
    configure(); front(); time.sleep(8); link(HOST + "/open-" + mark)
    note("the same address does load without Tor", "pass" if until(lambda: "/open-" + mark in seen, 30) else "fail")

def private_lock():
    # Synthetic emulator screen PIN only, never user credentials.
    shell("locksettings","set-pin","1234"); time.sleep(1)
    trace=[]
    def top():
        m=re.search(r"topResumedActivity=.*",shell("dumpsys","activity","activities"))
        return m.group(0).strip() if m else ""
    def credential(t):
        return "com.android.settings" in t and ("Credential" in t or "password." in t)
    def app_top(): return PKG+"/" in top()
    def cover():
        t=top(); xml=screen() if PKG+"/" in t else ""
        (OUT / ("lock-cover-"+str(len(trace))+".xml")).write_text(xml)
        trace.append({"top":t[-180:],"cover":"Private tabs are locked" in xml,
                      "unlock":bool(re.search(r'text="Unlock"',xml))})
        return "Private tabs are locked" in xml and "Private fixture marker" not in xml
    def cancel_and_cover():
        for i in range(7):
            t=top()
            if PKG+"/" in t and cover():
                time.sleep(2)
                if cover(): return True
            elif credential(t):
                shell("input","keyevent","KEYCODE_BACK"); time.sleep(2)
            else: time.sleep(2)
        return False
    try:
        configure(private_lock=True,private_default=True,pip=False,strict_privacy=True,strict_notice_shown=True)
        private_page="""<!doctype html><html><head><meta name=viewport content="width=device-width,initial-scale=1"><title>Private fixture marker</title>
        <style>body{margin:0}button{position:fixed;top:4vh;left:4%;width:92%;height:42vh;font-size:24px}</style></head>
        <body><button id="marker">Private fixture marker</button><script>
        let marker=document.getElementById('marker');
        const post=(kind,fields)=>fetch('/size',{method:'POST',body:JSON.stringify({kind,path:location.pathname,...fields})}).catch(()=>{});
        marker.addEventListener('click',e=>post('private-tap',{trusted:e.isTrusted}));
        document.addEventListener('keydown',e=>post('private-key',{trusted:e.isTrusted}));
        setInterval(()=>{let r=marker.getBoundingClientRect();post('private-ready:'+location.pathname,{visible:!document.hidden&&r.width>0&&r.height>0,box:[r.left,r.top,r.width,r.height]})},500);
        </script></body></html>"""
        PAGES["/tab/locked"]=private_page
        PAGES["/tab/after-authenticated"]=private_page
        def fixture_tap(path, label):
            import xml.etree.ElementTree as ET
            began=time.time()
            ready=until(lambda:(lambda z:z if z and z.get("visible") else None)(latest("private-ready:"+path,began)),25)
            actual_focus=bool(until(focused,15))
            bounds=None
            last_xml=""
            for attempt in range(3):
                if not ready or not actual_focus or not app_top(): break
                last_xml=screen()
                (OUT/("lock-"+label+"-"+str(attempt)+".xml")).write_text(last_xml)
                try:
                    tree=ET.fromstring(last_xml.split("</hierarchy>")[0]+"</hierarchy>")
                    for node in tree.iter("node"):
                        if node.get("text")=="Private fixture marker" and node.get("class","").endswith("Button") and node.get("clickable")=="true" and node.get("enabled")=="true":
                            match=re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",node.get("bounds",""))
                            if match:
                                x1,y1,x2,y2=map(int,match.groups())
                                if x2>x1 and y2>y1: bounds=((x1+x2)//2,(y1+y2)//2); break
                except ET.ParseError: pass
                if bounds is None: continue
                touched=time.time()
                shell("input","tap",*map(str,bounds))
                got=until(lambda:(lambda z:z if z and z.get("trusted") and z.get("path")==path else None)(latest("private-tap",touched)),10)
                if got:
                    trace.append(dict(stage=label,ready=ready,focused=actual_focus,bounds=bounds,trusted=True)); return bounds,True
            trace.append(dict(stage=label,ready=ready,focused=actual_focus,bounds=bounds,trusted=False))
            return bounds,False
        front(); time.sleep(8)
        open_("/tab/locked")
        loaded=bool(until(lambda:"/tab/locked" in seen,30))
        initial_bounds,initial_tap=fixture_tap("/tab/locked","before-lock")
        loaded=loaded and initial_tap
        shell("input","keyevent","KEYCODE_HOME"); time.sleep(9); front()
        asked=bool(until(lambda:credential(top()),25))
        trace.append({"initial_auth":top()[-180:]}); shot("lock-question")
        covered=cancel_and_cover()
        # A real tap at the synthetic underlying document button must not
        # reach the private page while the native lock cover is visible.
        display=re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)",shell("wm","size"))
        w,h=map(int,display[-1])
        blocked_since=time.time()
        x,y=initial_bounds or (w//2,round(h*.28))
        shell("input","tap",str(x),str(y)); time.sleep(3)
        shell("input","keyevent","KEYCODE_A"); time.sleep(1)
        blocked=covered and not latest("private-tap",blocked_since) and not latest("private-key",blocked_since) and cover()
        shell("input","keyevent","KEYCODE_HOME"); time.sleep(1); front(); time.sleep(2)
        again=cancel_and_cover()
        # An externally delivered deep link must not reveal its page while locked.
        open_("/tab/after-authenticated"); time.sleep(4)
        deep_link_covered=cancel_and_cover()
        deep_since=time.time()
        shell("input","tap",str(x),str(y)); time.sleep(3)
        deep_link_blocked=deep_link_covered and not latest("private-tap",deep_since) and cover() and "/tab/after-authenticated" not in seen
        shell("am","start","-W","-a","android.intent.action.SEND","-t","text/plain","--es","android.intent.extra.TEXT","https://example.invalid/locked-share","-n",ACT)
        time.sleep(2)
        shared_xml=screen()
        share_blocked=cover() and "Open shared link?" not in shared_xml and "Search shared text?" not in shared_xml
        deep_link_blocked=deep_link_blocked and share_blocked
        # The cover must exist before we initiate authentication; a blocked or
        # hidden web view is not evidence of successful lock cancellation.
        opened=bool(tap("Unlock",15)) if again and deep_link_blocked else False
        auth=bool(until(lambda:credential(top()),20)) if opened else False
        if auth:
            # Wait for Android credential prompt input focus, then deliver the
            # synthetic test PIN using key events. No live account is involved.
            time.sleep(3)
            shell("input","text","1234"); shell("input","keyevent","KEYCODE_ENTER")
            until(app_top,20)
            if credential(top()): tap("OK|Confirm|Done|Next",5)
        after_xml=screen() if until(app_top,20) else ""
        (OUT/"lock-after-authentication.xml").write_text(after_xml)
        after=bool("<hierarchy" in after_xml and "Private tabs are locked" not in after_xml and
                   "Private fixture marker" in after_xml and app_top())
        _,original_admitted=fixture_tap("/tab/locked","restored-original") if after else (None,False)
        if after and original_admitted:
            open_("/tab/after-authenticated")
            after=bool(until(lambda:"/tab/after-authenticated" in seen,30) and app_top())
        else: after=False
        _,new_admitted=fixture_tap("/tab/after-authenticated","new-page") if after else (None,False)
        admitted=original_admitted and new_admitted
        trace.append({"after":top()[-180:],"cover_visible":"Private tabs are locked" in after_xml,"uiautomator_available":"<hierarchy" in after_xml,"new_page_loaded":after,"restored_page_tap":original_admitted,"trusted_page_tap":new_admitted})
        shot("lock-open")
        note("private tabs ask for the screen lock","pass" if loaded and asked and covered and blocked and again and deep_link_blocked and opened and auth and after and admitted and alive() else "fail",
             json.dumps(dict(loaded=loaded,asked=asked,covered=covered,blocked=blocked,again=again,deep_link_blocked=deep_link_blocked,opened=opened,auth=auth,after=after,admitted=admitted,trace=trace)))
        if not (loaded and asked and covered and blocked and again and deep_link_blocked and opened and auth and after and admitted): why("private-lock")
    finally:
        shell("locksettings","clear","--old","1234")
        PAGES.pop("/tab/locked",None)
        PAGES.pop("/tab/after-authenticated",None)


def saved(name): return shell("sha256sum '/sdcard/Download/Nepal Browser/%s' 2>/dev/null" % name).split(" ")[0]
def downloads():
    rnd = random.Random(51)
    def make(name, mib, cuts=(), slow=0): FILES[name] = {"data": rnd.randbytes(mib * 1048576 + 77), "cuts": list(cuts), "slow": slow, "asked": []}; return hashlib.sha256(FILES[name]["data"]).hexdigest()
    shell("rm -rf '/sdcard/Download/Nepal Browser'")
    def accept_exact(name):
        def shown():
            xml=screen()
            return name in xml and 'Download file?' in xml and re.search(r' text="Download"',xml,re.I) is not None
        return bool(until(shown,30) and tap("Download",10))
    configure(restore_tabs=False,save_history=False,strict_notice_shown=True)
    open_("/tab/cut-ready")
    if not until(lambda:"/tab/cut-ready" in seen and focused(),50):
        (OUT/"cut-ready-input.txt").write_text(shell("dumpsys", "input"))
        shot("cut-ready-failure"); why("cut-ready-failure")
        raise AssertionError("download fixture not loaded or not focused")
    want = make("cut.bin", 12, (3000000, 2000000, 4000000))
    link(HOST + "/file/cut.bin"); ok = accept_exact("cut.bin")
    good = until(lambda: saved("cut.bin") == want, 90, 2)
    note("a download cut three times is complete", "pass" if ok and good else "fail", str([ok, FILES["cut.bin"]["asked"]]))
    # Demonstrate real file bytes before process death. A local server with
    # an explicit gate cannot finish a download before the test kills it.
    for index in range(2):
        # Independent case: no prior download dialog, history or synthetic file can be selected.
        shell("rm -rf '/sdcard/Download/Nepal Browser'")
        configure(restore_tabs=False, save_history=False)
        ready_path="/tab/before-download-"+str(index)
        open_(ready_path)
        assert until(lambda:ready_path in seen and focused(),55),"fresh case page unavailable"
        name="killed-"+str(index)+".bin"
        want=make(name,24,slow=.015)
        total=len(FILES[name]["data"])
        plan=FILES[name]
        plan.update(staged=6*1048576,sent=0,at_gate=threading.Event(),release=threading.Event())
        def size_on_disk():
            from urllib.parse import urlsplit,unquote
            st=store_state();u=st.get("part",{}).get("file","")
            parsed=urlsplit(u)
            if parsed.scheme!="file": return 0
            path=unquote(parsed.path)
            if not ("/files/download-parts/" in path or path.startswith("/storage/emulated/0/Download/Nepal Browser/") or path.startswith("/sdcard/Download/Nepal Browser/")):return 0
            text=shell("run-as "+PKG+" stat -c %s "+shlex.quote(path),timeout=15)
            values=[int(v) for v in re.findall(r"(?m)^\s*(\d+)\s*$",text)]
            return max(values) if values else 0
        def store_state():
            xml=shell("run-as "+PKG+" cat shared_prefs/nepal_gecko_downloads.xml")
            (OUT/("resume-state-"+str(index)+".xml")).write_text(xml)
            try:
                import xml.etree.ElementTree as E
                raw=next(n.text for n in E.fromstring(xml).iter("string") if n.get("name")=="list")
                return next((x for x in json.loads(raw) if x.get("title")==name),{})
            except Exception: return {}
        evidence={}
        try:
            link(HOST+"/file/"+name)
            def exact_dialog():
                xml=screen()
                (OUT/("resume-prompt-"+str(index)+".xml")).write_text(xml)
                return name in xml and re.search(r' text="Download"',xml,re.I) is not None and 'Download file?' in xml
            dialog=bool(until(exact_dialog,25) and tap("Download",10))
            gated=bool(until(lambda:plan["at_gate"].is_set() and 1048576<=size_on_disk()<total,45,1))
            before_size=size_on_disk();old_pid=shell("pidof",PKG).strip();before_state=store_state()
            if not(dialog and gated and before_state.get("part") and 0<before_size<total):
                evidence=dict(dialog=dialog,gated=gated,partial=before_size,kept=bool(before_state.get("part")),server_sent=plan["sent"])
                note("a download goes on after Android closed the app"+(" (repeat)" if index else ""),"fail",json.dumps(evidence))
                why("resume-precondition-"+str(index));continue
            # This is only a synthetic test APK and fixture file.
            shell("am","force-stop",PKG)
            stopped=bool(until(lambda:not shell("pidof",PKG).strip(),15))
            time.sleep(1)
            persisted=size_on_disk()
            plan["release"].set()
            # Reopening an actual live page confirms the Gecko runtime is
            # initialized, unlike sleeping an arbitrary number of seconds.
            fixture="/tab/resume-ready-"+str(index)
            open_(fixture)
            page_ready=bool(until(lambda:fixture in seen and alive() and focused(),50))
            new_pid=shell("pidof",PKG).strip()
            shell("su 0 am start -W -n %s/%s.DownloadLibrary"%(PKG,BASE))
            time.sleep(2)
            before_ui=screen();(OUT/("resume-before-"+str(index)+".xml")).write_text(before_ui)
            shot("resume-before-"+str(index))
            row=bool(name in before_ui and before_ui.count("tap to resume")==1 and tap(r".*tap to resume.*",20))
            chooser=screen();(OUT/("resume-dialog-"+str(index)+".xml")).write_text(chooser)
            resume=bool(row and name in chooser and tap("Resume",15))
            second=bool(until(lambda:len(plan["asked"])>1,60,1))
            after_ui=screen();(OUT/("resume-after-"+str(index)+".xml")).write_text(after_ui)
            shot("resume-after-"+str(index))
            good=bool(until(lambda:saved(name)==want,90,2))
            after_state=store_state()
            ranges=list(plan["asked"])
            expected_range="bytes="+str(persisted)+"-"
            # Must resume the actual on-disk byte, not restart from zero.
            exact_range=second and len(ranges)>=2 and ranges[1]==expected_range and plan["requests"][1]==[expected_range,'"v1"']
            passed=dialog and gated and bool(before_state.get("part")) and stopped and 0<before_size<=persisted<total and old_pid and new_pid and old_pid!=new_pid and page_ready and row and resume and exact_range and good
            evidence=dict(dialog=dialog,gated=gated,server_sent=plan["sent"],total=total,before_size=before_size,persisted=persisted,kept=bool(before_state.get("part")),old_pid=old_pid,new_pid=new_pid,stopped=stopped,page_ready=page_ready,row=row,resume=resume,second=second,ranges=ranges,request_headers=plan["requests"],expected_range=expected_range,checksum=good,after_state=after_state)
            note("a download goes on after Android closed the app"+(" (repeat)" if index else ""),"pass" if passed else "fail",json.dumps(evidence))
            if not passed: why("resume-failure-"+str(index))
        finally:
            plan["release"].set()
            (OUT/("resume-evidence-"+str(index)+".json")).write_text(json.dumps(evidence,indent=2))
    configure(parallel_downloads=True,restore_tabs=False,save_history=False,strict_notice_shown=True)
    open_("/tab/parallel-ready")
    assert until(lambda:"/tab/parallel-ready" in seen and focused(),50)
    want = make("parallel.bin", 40, slow=.04)
    link(HOST + "/file/parallel.bin"); ok = accept_exact("parallel.bin")
    good = until(lambda: saved("parallel.bin") == want, 180, 2)
    note("a parallel download is complete", "pass" if ok and good and len(FILES["parallel.bin"]["asked"]) > 10 else "fail", str([ok, bool(good), len(FILES["parallel.bin"]["asked"])]))
    FILES.clear(); shell("rm -rf '/sdcard/Download/Nepal Browser'")

ADS = """doubleclick.net googleadservices.com googlesyndication.com google-analytics.com googletagmanager.com googletagservices.com adservice.google.com pagead2.googlesyndication.com
amazon-adsystem.com aax.amazon-adsystem.com adnxs.com ib.adnxs.com criteo.com static.criteo.net taboola.com cdn.taboola.com outbrain.com widgets.outbrain.com rubiconproject.com fastlane.rubiconproject.com
pubmatic.com ads.pubmatic.com openx.net casalemedia.com smartadserver.com adform.net track.adform.net bidswitch.net x.bidswitch.net sharethrough.com media.net contextual.media.net
scorecardresearch.com sb.scorecardresearch.com quantserve.com hotjar.com static.hotjar.com script.hotjar.com mouseflow.com cdn.mouseflow.com fullstory.com luckyorange.com clarity.ms www.clarity.ms
mixpanel.com cdn.mxpnl.com api.segment.io cdn.segment.com amplitude.com api.amplitude.com bat.bing.com ads.linkedin.com px.ads.linkedin.com snap.licdn.com analytics.tiktok.com ads.tiktok.com
connect.facebook.net ads-twitter.com static.ads-twitter.com analytics.twitter.com ads.yahoo.com adcolony.com applovin.com unityads.unity3d.com moatads.com z.moatads.com adsafeprotected.com pixel.adsafeprotected.com
doubleverify.com cdn.doubleverify.com zedo.com propellerads.com popads.net popcash.net adsterra.com mgid.com jsc.mgid.com revcontent.com teads.tv a.teads.tv yieldmo.com gumgum.com 33across.com tribalfusion.com
adroll.com d.adroll.com krxd.net bluekai.com tags.bluekai.com demdex.net dpm.demdex.net everesttech.net agkn.com rlcdn.com mathtag.com pixel.mathtag.com turn.com id5-sync.com liadm.com crwdcntrl.net
mc.yandex.ru an.yandex.ru top-fwz1.mail.ru chartbeat.com static.chartbeat.com newrelic.com bam.nr-data.net js-agent.newrelic.com statcounter.com c.statcounter.com histats.com s10.histats.com""".split()
GOOD = """www.wikipedia.org en.wikipedia.org github.com raw.githubusercontent.com cdn.jsdelivr.net cdnjs.cloudflare.com unpkg.com fonts.googleapis.com fonts.gstatic.com ajax.googleapis.com code.jquery.com www.bbc.com
www.google.com www.youtube.com i.ytimg.com www.mozilla.org archive.org www.python.org www.gnu.org www.kernel.org stackoverflow.com i.stack.imgur.com www.w3.org www.nasa.gov www.who.int openstreetmap.org
tile.openstreetmap.org www.debian.org npmjs.com registry.npmjs.org pypi.org www.apache.org www.eff.org duckduckgo.com www.cloudflare.com maps.googleapis.com player.vimeo.com www.gstatic.com accounts.google.com""".split()
PAGES["/bench"] = """<!doctype html><title>Bench</title><p>Measuring<script>(async()=>{const hosts=LIST,one=async h=>{const c=new AbortController(),t=setTimeout(()=>c.abort(),12000);
try{await fetch("https://"+h+"/",{mode:"no-cors",credentials:"omit",cache:"no-store",signal:c.signal})}catch(e){}clearTimeout(t)};
let i=0;await Promise.all([...Array(10)].map(async()=>{while(i<hosts.length)await one(hosts[i++])}));
for(let k=0;k<8;k++){try{await fetch("/size",{method:"POST",body:JSON.stringify({kind:"bench:TAG",done:i})});break}catch(e){await new Promise(r=>setTimeout(r,1500))}}})()</script>"""

class Watch:
    """Android's proxy for a while: writes down which hosts are really asked for. Secure ones are refused or, for the start check, passed on."""
    def __init__(self, forward=False):
        self.hosts, self.forward, self.open = [], forward, True
        self.s = socket.socket(); self.s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1); self.s.bind(("0.0.0.0", 0)); self.s.listen(100)
        threading.Thread(target=self.loop, daemon=True).start()
        shell("settings", "put", "global", "http_proxy", "10.0.2.2:%d" % self.s.getsockname()[1]); time.sleep(4)
    def loop(self):
        while self.open:
            try: c, _ = self.s.accept()
            except OSError: return
            threading.Thread(target=self.serve, args=(c,), daemon=True).start()
    def pump(self, a, b):
        try:
            while d := a.recv(65536): b.sendall(d)
        except OSError: pass
        for x in (a, b):
            try: x.shutdown(socket.SHUT_RDWR)
            except OSError: pass
    def serve(self, c):
        try:
            c.settimeout(60); head = b""
            while b"\r\n\r\n" not in head:
                d = c.recv(65536)
                if not d: return
                head += d
            way, where, _ = head.split(b"\r\n", 1)[0].decode("latin-1").split(" ", 2)
            host, port = (where.rsplit(":", 1) if way == "CONNECT" else ((m := re.match(r"http://([^/:]+)(?::(\d+))?", where)).group(1), m.group(2) or 80))
            with lock: self.hosts.append(host)
            if host == "10.0.2.2":
                o = socket.create_connection(("127.0.0.1", int(port)), 20)
                first, rest = head.split(b"\r\n", 1)
                path = re.sub(r"^http://[^/]+", "", where) or "/"
                o.sendall(("%s %s HTTP/1.1\r\nConnection: close\r\n" % (way, path)).encode() + re.sub(rb"(?im)^(proxy-)?connection:.*\r\n", b"", rest))
            elif self.forward:
                o = socket.create_connection((host, int(port)), 20)
                if way == "CONNECT": c.sendall(b"HTTP/1.1 200 OK\r\n\r\n")
                else: o.sendall(head)
            else: c.sendall(b"HTTP/1.1 502 Closed\r\ncontent-length: 0\r\nconnection: close\r\n\r\n"); return
            threading.Thread(target=self.pump, args=(c, o), daemon=True).start(); self.pump(o, c)
        except (OSError, ValueError, AttributeError): pass
        finally: c.close()
    def close(self):
        self.open = False; shell("settings", "put", "global", "http_proxy", ":0"); self.s.close(); time.sleep(3)

def blocking():
    """Known advertising and tracking hosts, chosen by hand and not from the app's lists, asked for by a page.
    Counted is which of them the phone really tries to reach, seen from outside the app."""
    # A second measure from outside: the 300 most common trackers that DuckDuckGo's own list blocks. The app does not use that list.
    try:
        with urllib.request.urlopen("https://raw.githubusercontent.com/duckduckgo/tracker-blocklists/main/web/v5/android-tds.json", timeout=60) as r: known = json.load(r)["trackers"]
        outside = sorted((h for h, v in known.items() if v.get("default") == "block" and not re.search(r"\.example$|ad-company|third-party|not-tracker", h)), key=lambda h: (-known[h].get("prevalence", 0), h))[:300]
    except Exception as e: outside = []; print("no outside list", repr(e), flush=True)
    PAGES["/bench"] = PAGES["/bench"].replace("LIST", json.dumps(ADS + GOOD + [h for h in outside if h not in ADS]))
    ads, good = sorted(set(ADS)), sorted(set(GOOD))
    for name, level, engine in (("off", 0, False), ("standard", 1, True), ("maximum", 3, True)):
        # Late in a long run the emulator can lose its own name lookup, so the lists come through the computer's connection.
        lists = 0
        if level == 3:
            maximum_lists_verified()
            prefs=stored_prefs()
            lists=sum(1 for k,v in prefs.items() if k.startswith("sha_") and re.fullmatch("[a-fA-F0-9]{64}",v[1]))
        else:
            configure(level=level,strict_privacy=engine);front();time.sleep(12)
        w = Watch()
        try:
            link(HOST + "/bench?" + name); got = until(lambda: latest("bench:" + name, 0), 240)
        finally: w.close()
        if not got: note("ad and tracker hosts, Shields " + name, "fail", "no answer"); continue
        met = set(w.hosts); through = [h for h in ads if h in met]; missing = [h for h in good if h not in met]
        info("ad and tracker hosts, Shields " + name, json.dumps({"stopped": len(ads) - len(through), "of": len(ads), "let through": through, "ordinary hosts stopped": missing, "ordinary": len(good), "lists": lists,
                                                                        "outside list": len(outside), "outside stopped": sum(h not in met for h in outside), "outside let through": [h for h in outside if h in met]}))
        if level == 3: note("Maximum downloads its lists", "pass" if lists == 16 else "fail", str(lists))
        if not level: note("the measurement sees every host without Shields", "pass" if len(through) >= len(ads) * .97 and not missing else "fail", str([len(through), missing]))
        else: note("ordinary hosts still load, Shields " + name, "pass" if len(missing) <= 1 else "fail", str(missing))

def own_connections():
    """Which hosts the app reaches by itself after a start, with no page opened. The same time without the app is the comparison."""
    shell("am", "force-stop", PKG); w = Watch(forward=True)
    try:
        time.sleep(75); others = set(w.hosts)
        configure(daily_update=True)
        with lock: w.hosts.clear()
        front(); time.sleep(100); mine = sorted(set(w.hosts) - others)
    finally: w.close()
    info("hosts the app contacts by itself after a first start", json.dumps({"app": mine, "phone without it": sorted(others)}))
    # The hosts of the app's own filter sources, read from its source code, and Mozilla's, GitHub's and Google's services.
    code = pathlib.Path(__file__).parents[2] / "gecko-preview/app/src/main/java/np/com/santoshkumaradhikari/browser/gecko"
    lists = {h for f in ("Shields.java", "LabFilterCatalogue.java") for h in re.findall(r"https://([\w.-]+)/", (code / f).read_text(encoding="utf8"))}
    strange = [h for h in mine if h not in lists and not re.search(r"(^|\.)(github\.com|githubusercontent\.com|github\.io|jsdelivr\.net|santoshkumaradhikari\.com\.np|mozilla\.(com|net|org)|firefox\.com|easylist\.to|easylist-downloads\.adblockplus\.org|adguard(team)?\.(com|github\.io)|filters\.adtidy\.org|gitlab\.com|googleapis\.com|gstatic\.com|google\.com|android\.com)$", h)]
    note("no unknown hosts after a start", "pass" if not strange else "fail", str(strange))

def memory():
    m = re.findall(r"^\s*([\d,]+)K: (\S*" + re.escape(PKG) + r"\S*)", shell("dumpsys", "meminfo", timeout=120), re.M)
    once = dict((n, int(v.replace(",", ""))) for v, n in reversed(m))
    info("memory with 24 opened tabs", json.dumps({"MiB in all": round(sum(once.values()) / 1024), "processes": len(once)}))

def stored_prefs():
    import xml.etree.ElementTree as ET
    raw = shell("run-as " + PKG + " cat shared_prefs/nb.xml")
    return {e.attrib["name"]: (e.tag, e.attrib.get("value", e.text or "")) for e in ET.fromstring(raw)}

def strict_onboarding():
    """Strict stays enabled and a real page accepts input without a blocking modal."""
    configure()
    path="/strict-start-tap"
    PAGES[path]="""<!doctype html><meta name=viewport content="width=device-width,initial-scale=1">
    <title>Strict start test</title><button style="position:fixed;left:5%;top:2vh;width:90%;height:65vh"
    onclick="fetch('/size',{method:'POST',body:JSON.stringify({kind:'strict-start-tap',trusted:event.isTrusted})})">Continue browsing</button>"""
    try:
        open_(path)
        loaded=bool(until(lambda:path in seen,45))
        clear_launcher_dialog()
        active=bool(until(focused,20))
        until(lambda:stored_prefs().get("strict_notice_shown")==("boolean","true"),10)
        prefs_now=stored_prefs()
        physical=re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)",shell("wm","size"))
        w,h=map(int,physical[-1])
        since=time.time()
        for y in (.28,.38,.48):
            if latest("strict-start-tap",since): break
            shell("input","tap",str(w//2),str(round(h*y))); time.sleep(2)
        trusted=bool(until(lambda:(latest("strict-start-tap",since) or {}).get("trusted"),12))
        strict=prefs_now.get("strict_privacy")==("boolean","true")
        notice=prefs_now.get("strict_notice_shown")==("boolean","true")
        good=loaded and active and trusted and strict and notice and alive()
        note("first-launch strict notice keeps protection enabled","pass" if good else "fail",
             json.dumps(dict(loaded=loaded,active=active,trusted=trusted,strict=strict,notice=notice,alive=alive())))
        if not good: why("strict-onboarding"); shot("strict-onboarding")
    finally: PAGES.pop(path,None)

def platform_webview_probe():
    """A standalone platform-only Activity, without browser or AndroidX code."""
    import tempfile, zipfile
    probe="np.test.webviewfontprobe"
    activity=probe+"/.Probe"
    android=pathlib.Path(os.environ.get("ANDROID_HOME") or os.environ["ANDROID_SDK_ROOT"])
    sdk=sorted(android.glob("platforms/android-*/android.jar"),key=lambda p:tuple(int(x) for x in p.parent.name.split("-")[-1].split(".") if x.isdigit()))[-1]
    build=sorted((p for p in android.glob("build-tools/*") if (p/"d8").exists()),key=lambda p:tuple(int(x) for x in p.name.split(".") if x.isdigit()))[-1]
    def command(*a): subprocess.run([str(x) for x in a],check=True,timeout=90,capture_output=True)
    def provider_record():
        raw=shell("dumpsys","activity","providers",timeout=60)
        m=re.search(r"(?m)^  \* ContentProviderRecord\{[^\n]*FontsProvider\}[^\n]*\n(.*?)(?=^  \* ContentProviderRecord|\Z)",raw,re.S|re.M)
        return m.group(0) if m else ""
    with tempfile.TemporaryDirectory() as temporary:
        d=pathlib.Path(temporary)
        (d/"AndroidManifest.xml").write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="'+probe+'"><application android:label="Platform WebView probe"><activity android:name=".Probe" android:exported="true"/></application></manifest>')
        (d/"Probe.java").write_text('''package np.test.webviewfontprobe;
import android.app.Activity; import android.os.Bundle;
import android.widget.TextView; import android.webkit.WebView;
public class Probe extends Activity {
 public void onCreate(Bundle b) { super.onCreate(b);
  if (getIntent().getBooleanExtra("web",false)) {
   WebView w=new WebView(this); w.getSettings().setBlockNetworkLoads(true);
   w.loadDataWithBaseURL(null,"<html><style>body{font-family:Roboto,'Noto Sans Devanagari',sans-serif}</style><body>Platform web view नेपाली fonts</body></html>","text/html","UTF-8",null);
   setContentView(w);
  } else { TextView t=new TextView(this); t.setText("Platform native view नेपाली fonts"); setContentView(t); }
 }
}''')
        command("javac","-source","8","-target","8","-classpath",sdk,"-d",d,d/"Probe.java")
        command(build/"d8","--min-api","26","--output",d,d/"np/test/webviewfontprobe/Probe.class")
        command(build/"aapt2","link","--manifest",d/"AndroidManifest.xml","-I",sdk,"--min-sdk-version","26","--target-sdk-version","34","-o",d/"unsigned.apk")
        with zipfile.ZipFile(d/"unsigned.apk","a",compression=zipfile.ZIP_DEFLATED) as archive: archive.write(d/"classes.dex","classes.dex")
        command(build/"zipalign","-f","4",d/"unsigned.apk",d/"aligned.apk")
        command("keytool","-genkeypair","-alias","fixture","-keyalg","RSA","-keysize","2048","-validity","2","-dname","CN=Emulator fixture","-keystore",d/"fixture.jks","-storepass","fixture123","-keypass","fixture123")
        command(build/"apksigner","sign","--ks",d/"fixture.jks","--ks-key-alias","fixture","--ks-pass","pass:fixture123","--key-pass","pass:fixture123","--out",d/"probe.apk",d/"aligned.apk")
        adb("install","-r",str(d/"probe.apk"),check=True,timeout=90)
    shell("am","force-stop",PKG)
    shell("am","start","-W","-n",activity,"--ez","web","false"); time.sleep(8)
    native=provider_record()
    native_alive=bool(shell("pidof",probe).strip())
    shell("am","force-stop",probe)
    shell("am","start","-W","-n",activity,"--ez","web","true")
    web=until(lambda:(lambda t:t if probe in t else None)(provider_record()),22,1) or provider_record()
    web_alive=bool(shell("pidof",probe).strip())
    native_connected=probe in native
    web_connected=probe in web
    before=shell("pidof","com.google.android.gms.persistent").strip()
    shell("am","force-stop","com.google.android.gms"); time.sleep(7)
    after=shell("pidof","com.google.android.gms.persistent").strip()
    web_killed=web_alive and not shell("pidof",probe).strip()
    exit_text=shell("dumpsys","activity","exit-info",probe)
    (OUT/"platform-webview-provider.txt").write_text(native+"\n\nWEBVIEW:\n"+web+"\n\nEXITS:\n"+exit_text)
    result=dict(native_alive=native_alive,native_connected=native_connected,web_alive=web_alive,web_connected=web_connected,
                provider_restarted=bool(before and before!=after),web_killed=web_killed,dependency_died=bool(re.search(r"DEPENDENCY[ _]DIED",exit_text,re.I) and "FontsProvider" in exit_text))
    info("platform-only WebView FontsProvider control",json.dumps(result))
    shell("pm","uninstall",probe)
    return all([native_alive,not native_connected,web_alive,web_connected,result["provider_restarted"],web_killed,result["dependency_died"]])

def font_provider_record():
    raw=shell("dumpsys","activity","providers",timeout=60)
    match=re.search(r"(?m)^  \* ContentProviderRecord\{[^\n]*FontsProvider\}[^\n]*\n(.*?)(?=^  \* ContentProviderRecord|\Z)",raw,re.S|re.M)
    return match.group(0) if match else ""

def lazy_external_panel():
    """Direct link startup must not create WebView. Home tools remain usable on demand."""
    configure(strict_privacy=True,strict_notice_shown=True,restore_tabs=True,save_history=True)
    adb("logcat","-c")
    path="/tab/lazy-direct-link"
    began=time.monotonic();open_(path)
    parts=[path,"/style.css?"+path[5:],"/photo.png?"+path[5:]]
    loaded=bool(until(lambda:all(x in seen for x in parts) and alive() and focused(),45))
    elapsed=round(time.monotonic()-began,3)
    before=font_provider_record()
    created_before="Local panel initialized" in adb("logcat","-d","-s","NBPanel:D")
    before_connection=any(PKG in line and "->" in line for line in before.splitlines())
    shell("am","force-stop",PKG);time.sleep(2)
    adb("logcat","-c")
    with lock: seen.clear()
    restore_began=time.monotonic();front()
    restored=bool(until(lambda:all(x in seen for x in parts) and alive() and focused(),45))
    restore_seconds=round(time.monotonic()-restore_began,3)
    restored_record=font_provider_record()
    restore_panel="Local panel initialized" in adb("logcat","-d","-s","NBPanel:D")
    restore_connection=any(PKG in line and "->" in line for line in restored_record.splitlines())
    menu=bool(tap("Menu",15))
    menu_visible=bool(until(lambda:(lambda xml:"Ad controls" in xml and "Settings" in xml)(screen()),25))
    after=font_provider_record()
    created_after="Local panel initialized" in adb("logcat","-d","-s","NBPanel:D")
    after_connection=any(PKG in line and "->" in line for line in after.splitlines())
    # The menu is scrollable. UIAutomator also reports off-screen virtual
    # nodes, so the generic tap() may return true without a visible target.
    import xml.etree.ElementTree as ET
    display=re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)",shell("wm","size"))
    w,h=map(int,display[-1])
    def visible_button(xml,label,menu_row=False):
        try: tree=ET.fromstring(xml.split("</hierarchy>")[0]+"</hierarchy>")
        except ET.ParseError: return None
        parents={child:parent for parent in tree.iter() for child in parent}
        for node in tree.iter("node"):
            if label not in (node.get("text"),node.get("content-desc")): continue
            target=node
            for _ in range(3):
                if target.get("clickable")=="true" and target.get("enabled")=="true": break
                target=parents.get(target)
                if target is None: break
            if target is None or target.get("clickable")!="true" or target.get("enabled")!="true": continue
            m=re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",target.get("bounds",""))
            if not m: continue
            x1,y1,x2,y2=map(int,m.groups())
            if x1<0 or y1<80 or x2>w or y2>h-75 or x2-x1<36 or y2-y1<44 or y2-y1>h*.35: continue
            if menu_row and y1<h*.20: continue
            return [x1,y1,x2,y2]
        return None
    def visible_text(xml,label):
        try: tree=ET.fromstring(xml.split("</hierarchy>")[0]+"</hierarchy>")
        except ET.ParseError: return False
        for node in tree.iter("node"):
            if not any(label in (node.get(key) or "") for key in ("text","content-desc")): continue
            m=re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",node.get("bounds",""))
            if not m: continue
            x1,y1,x2,y2=map(int,m.groups())
            if x1>=0 and x2<=w and y1>=80 and y2<=h-60 and y2-y1>=20 and x2-x1>=8: return True
        return False
    scrolls=0
    settings_bounds=None
    if menu_visible:
        for iteration in range(9):
            if not focused(): break
            xml=screen()
            (OUT/("settings-menu-scroll-"+str(iteration)+".xml")).write_text(xml)
            settings_bounds=visible_button(xml,"Settings",True)
            if settings_bounds: break
            shell("input","swipe",str(w//2),str(round(h*.84)),str(w//2),str(round(h*.34)),"450")
            scrolls+=1;time.sleep(0.8)
    settings=bool(settings_bounds and scrolls>0 and focused())
    if settings:
        shot("settings-visible-row")
        x1,y1,x2,y2=settings_bounds
        shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
    def settings_view():
        xml=screen()
        (OUT/"settings-screen.xml").write_text(xml)
        return xml if visible_button(xml,"Find feature") and visible_text(xml,"Settings ·") else None
    settings_xml=until(settings_view,25) if settings else None
    settings_visible=bool(settings_xml and focused())
    feature_bounds=visible_button(settings_xml,"Find feature") if settings_xml else None
    feature_open=False
    if feature_bounds:
        shot("settings-open")
        x1,y1,x2,y2=feature_bounds
        shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
        def feature_view():
            xml=screen()
            (OUT/"settings-feature-centre.xml").write_text(xml)
            return visible_text(xml,"FEATURE CENTRE") and visible_text(xml,"Find a browser feature") and 'resource-id="fc-title"' in xml and 'resource-id="fc-search"' in xml
        feature_open=bool(until(feature_view,25))
    strict=stored_prefs().get("strict_privacy")==("boolean","true")
    # Close or Back from Settings to the retained original Gecko page.
    back=False
    if settings_visible and feature_open:
        for _ in range(3):
            shell("input","keyevent","KEYCODE_BACK");time.sleep(1.5)
            xml=screen()
            (OUT/"settings-back.xml").write_text(xml)
            if "Find feature" not in xml and "lazy-direct-link" in xml and focused():
                back=True;break
    strict=strict and stored_prefs().get("strict_privacy")==("boolean","true")
    (OUT/"lazy-panel-provider-records.txt").write_text("BEFORE:\n"+before+"\nRESTORED:\n"+restored_record+"\nAFTER:\n"+after)
    result=dict(loaded=loaded,seconds=elapsed,panel_created_before=created_before,provider_connected_before=before_connection,
                restored=restored,restore_seconds=restore_seconds,panel_created_on_restore=restore_panel,provider_connected_on_restore=restore_connection,
                menu=menu,menu_visible=menu_visible,panel_created_after=created_after,provider_connected_after=after_connection,
                settings=settings,settings_visible=settings_visible,settings_bounds=settings_bounds,scrolls=scrolls,
                feature_bounds=feature_bounds,feature_open=feature_open,back=back,strict=strict)
    note("cold external link defers local WebView and native menu/settings work on demand",
         "pass" if loaded and not created_before and not before_connection and restored and not restore_panel and not restore_connection and menu and menu_visible and created_after and settings and settings_visible and feature_open and back and strict and alive() else "fail",json.dumps(result))
    if not (loaded and not created_before and not before_connection and restored and not restore_panel and not restore_connection and menu and menu_visible and created_after and settings and settings_visible and feature_open and back and strict):
        why("lazy-panel");shot("lazy-panel")
    shot("settings-back")

def startup_google_dependency():
    """Isolate the observed OS provider-loss process exit on an emulator, not a real phone."""
    try: platform_cause=platform_webview_probe()
    except Exception as e:
        info("platform-only control could not run",repr(e))
        platform_cause=False
    # The control intentionally stops the browser and GMS. Configure only
    # after it has finished, and wait for the provider to restart.
    configure(strict_privacy=True,strict_notice_shown=True,restore_tabs=True,save_history=True)
    until(lambda:shell("pidof","com.google.android.gms.persistent").strip(),20)
    path="/font-provider-recovery"
    open_(path); loaded=bool(until(lambda:path in seen,50) and alive())
    pure_pid=shell("pidof",PKG).strip()
    pure_provider=font_provider_record()
    no_pure_link=not any(PKG in line and "->" in line for line in pure_provider.splitlines())
    pure_gms=shell("pidof","com.google.android.gms.persistent").strip()
    shell("am","force-stop","com.google.android.gms");time.sleep(7)
    pure_restart=bool(pure_gms and pure_gms!=shell("pidof","com.google.android.gms.persistent").strip())
    pure_survived=bool(pure_pid and pure_pid==shell("pidof",PKG).strip())
    note("external Gecko page survives actual Google Play provider restart without local WebView",
         "pass" if loaded and no_pure_link and pure_restart and pure_survived else "fail",
         json.dumps(dict(loaded=loaded,no_provider_link=no_pure_link,restarted=pure_restart,survived=pure_survived)))
    if not pure_survived: front();time.sleep(4)
    # Actual user action creates the local WebView now. The second forced
    # restart verifies the original observed provider-dependent case.
    menu=bool(tap("Menu",15))
    menu_visible=bool(until(lambda:"Settings" in screen(),25))
    loaded=loaded and menu and menu_visible and alive()
    shell("input","keyevent","KEYCODE_BACK");time.sleep(1)
    time.sleep(5)
    records=shell("dumpsys","activity","providers",timeout=60)
    (OUT/"providers-before-google-restart.txt").write_text(records)
    # Save all provider records for diagnosis instead of guessing the library.
    context=[]
    lines=records.splitlines()
    for i,line in enumerate(lines):
        if "FontsProvider" in line: context.extend(lines[max(0,i-10):i+25])
    before_pid=shell("pidof",PKG).strip()
    def read_prefs():
        try: return stored_prefs()
        except Exception: return None
    before=until(lambda:read_prefs() or None,12) or {}
    # Reproduce real observed dependency-loss mechanism only on this synthetic emulator.
    provider_pid=shell("pidof","com.google.android.gms.persistent").strip()
    shell("am","force-stop","com.google.android.gms")
    time.sleep(8)
    provider_after=shell("pidof","com.google.android.gms.persistent").strip()
    actual_restart=bool(provider_pid and provider_after!=provider_pid)
    survived=bool(before_pid and before_pid==shell("pidof",PKG).strip())
    reasons=exits()
    with lock: seen.clear()
    if not survived: front()
    if survived: open_(path+"-after")
    recovered=bool(until(lambda:(path+"-after" if survived else path) in seen,50) and alive())
    after=until(lambda:read_prefs() or None,12) or {}
    retained=path in before.get("session",("",""))[1] and path in after.get("session",("",""))[1]
    dependency_proven=platform_cause and any(PKG in line and "->" in line for line in context) and any(
        r["pid"]==before_pid and re.search(r"DEPENDENCY[ _]DIED",r["reason"],re.I) and "FontsProvider" in r["why"] for r in reasons)
    note("Google Play services provider restart: survival or independently attributed platform loss with recovery",
         "pass" if loaded and actual_restart and (survived or dependency_proven) and recovered and retained else "fail",
         json.dumps(dict(loaded=loaded,actual_restart=actual_restart,provider_before=provider_pid,provider_after=provider_after,survived=survived,recovered=recovered,retained=retained,
                         platform_only_cause=platform_cause,dependency_proven=dependency_proven,provider_context=context[:45],exits=reasons))[:10000])
    if not (survived and recovered): why("google-dependency")

def fullscreen_upgrade():
    """Actual package update followed by trusted page input (also on secure Lab), native tools, restart."""
    import base64
    local_movie = OUT / "fullscreen-fixture.webm"
    subprocess.run(["ffmpeg","-loglevel","error","-y","-f","lavfi","-i",
                    "testsrc2=size=320x180:rate=15","-t","3","-c:v","libvpx","-b:v","140k","-an",str(local_movie)], check=True, timeout=60)
    # Original synthetic visual pattern only; no audio or external media.
    encoded=base64.b64encode(local_movie.read_bytes()).decode()
    old_a,old_b=HOST+"/tab/kept-a",HOST+"/tab/kept-b"
    for case,legacy,mode,shortcut in (("string","zoom2","zoom2",True),("boolean",False,"fit",False),
                                     ("malformed",42,"fit",True),("absent",None,"fit",True)):
        settings=dict(auto_rotate=False,site_fullscreen=False,save_history=True,restore_tabs=True,
                      strict_privacy=True,strict_notice_shown=True,
                      session=old_a+"\n"+old_b+"\n",session_titles="Keep A\nKeep B\n",session_index=1,
                      bookmarks='[{"u":"https://example.invalid/","t":"Keep bookmark"}]')
        if legacy is not None: settings["video_fit"]=legacy
        old_apk=os.environ.get("NB_OLD_APK")
        if not old_apk: raise RuntimeError("0.5.1 debug baseline required")
        adb("install","-r","-d","-g",old_apk,check=True,timeout=300)
        configure(**settings)
        old_version=re.search(r"versionName=0\.5\.1(?:\s|$)",shell("dumpsys","package",PKG))
        adb("install","-r","-g",APK,check=True,timeout=300)
        new_version=re.search(r"versionName=0\.5\.3(?:\s|$)",shell("dumpsys","package",PKG))
        if not old_version or not new_version: raise RuntimeError("expected package upgrade 0.5.1 -> 0.5.3")
        body="""<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
        <title>Fullscreen regression CASE</title><style>
        html,body{margin:0;background:#fff;color:#000;height:100%;overflow:hidden}
        #enter{position:fixed;left:5%;top:4vh;width:90%;height:42vh;z-index:2147483647;color:black;background:#ffff80;font:700 24px sans-serif;}
        #player{position:absolute;left:0;top:50vh;width:100%;height:50vh;background:black;display:flex;align-items:center;justify-content:center}
        video{width:100%;height:100%;object-fit:contain}
        #player:fullscreen{top:0;width:100vw;height:100vh}
        </style></head><body><button id="enter">Enter fullscreen</button>
        <div id="player"><video id="v" autoplay muted loop playsinline src="/synthetic-fullscreen.webm"></video></div>
        <script>
        const c="CASE",button=document.getElementById("enter"),v=document.getElementById("v"),player=document.getElementById("player");
        const post=(type,detail)=>fetch("/size",{method:"POST",body:JSON.stringify({kind:type+"-"+c,...detail})}).catch(()=>{});
        let tries=0,lastGesture=null,lastRequest=null,lastEntered=null;
        button.addEventListener("click",e=>{
          const attempt=++tries;
          const target=attempt===1?player:attempt===2?v:document.documentElement;
          lastGesture={trusted:e.isTrusted,activation:navigator.userActivation?navigator.userActivation.isActive:null,
               enabled:document.fullscreenEnabled,target:target.id||"document",tries:attempt};
          lastRequest=null;lastEntered=null;post("gesture",lastGesture);
          const record=(ok,error)=>{lastRequest={ok,error,tries:attempt};post("request",lastRequest)};
          try {
            Promise.resolve(target.requestFullscreen()).then(()=>record(true)).catch(x=>record(false,String(x)));
          } catch(x){record(false,String(x))}
        });
        document.addEventListener("fullscreenchange",e=>{
          lastEntered={full:!!document.fullscreenElement,tries,trusted:e.isTrusted};
          post("entered",lastEntered);
        });
        document.addEventListener("fullscreenerror",()=>post("error",{error:true}));
        v.play().catch(()=>{});
        setInterval(()=>{const r=button.getBoundingClientRect();post("ready",{playing:!v.paused&&v.videoWidth>0,
            button:[r.left,r.top,r.width,r.height],win:[innerWidth,innerHeight],dpr:devicePixelRatio,
            enabled:document.fullscreenEnabled,gesture:lastGesture,request:lastRequest,
            entered:lastEntered,full:!!document.fullscreenElement})},500);
        </script></body></html>""".replace("CASE",case).replace("VIDEO",encoded)
        path="/upgrade-"+case
        PAGES[path]=body
        adb("logcat","-c")
        with lock: seen.clear()
        open_(path)
        ready=until(lambda: (lambda z:z if z and z.get("playing") else None)(latest("ready-"+case,0)),90)
        time.sleep(5)
        (OUT/("startup-"+case+".json")).write_text(json.dumps(dict(ready=ready,requests=list(seen),focused=focused()),indent=2))
        if not ready:
            (OUT/("startup-"+case+"-log.txt")).write_text(adb("logcat","-d")[-400000:])
            shot("startup-"+case)
        # The fixture uses a giant top-area button. On secure Lab, accessibility
        # may not expose web content. A physical touch at the button's centre
        # is still a real input event; require the page's own trusted proof.
        marker="Tools ready; size shortcut="+str(shortcut).lower()
        entered=None; gesture=None; request=None; tools=False
        physical=re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)",shell("wm","size"))
        assert physical,"emulator display size unavailable"
        w,h=map(int,physical[-1])
        callback=False
        attempts=[]
        for attempt in range(5):
            clear_launcher_dialog()
            # Each consolidated report contains the genuine browser event
            # fields from one click, preserving proof across lost POSTs.
            before=latest("ready-"+case,0) or {}
            before_tries=(before.get("gesture") or {}).get("tries",0)
            began=time.time()
            adb("logcat","-c")
            if attempt==0:
                tapped=tap("Enter fullscreen",7)
                if not tapped: shell("input","tap",str(w//2),str(round(h*.28)))
            else:
                shell("input","tap",str(w//2),str(round(h*.28)))
            def completed_attempt():
                row=latest("ready-"+case,began)
                if not row: return None
                g,r,e=(row.get(k) or {} for k in ("gesture","request","entered"))
                if g.get("tries",0)<=before_tries or not g.get("trusted") or g.get("activation") is False: return None
                if r.get("tries")!=g["tries"] or not r.get("ok") or e.get("tries")!=g["tries"] or not e.get("trusted") or not e.get("full") or not row.get("full"): return None
                return g,r,e
            triplet=until(completed_attempt,20)
            if triplet:
                gesture,request,entered=triplet
                tools=bool(until(lambda:marker in adb("logcat","-d","-s","NBFullscreen:D"),30))
                callback="Gecko callback active=true; current=true" in adb("logcat","-d","-s","NBFullscreen:D")
                attempts.append(dict(gesture=gesture,request=request,entered=entered,callback=callback,tools=tools))
                if tools and callback: break
            else:
                attempts.append(dict(ready=latest("ready-"+case,began)))
            if (latest("ready-"+case,0) or {}).get("full"):
                shell("input","keyevent","KEYCODE_BACK")
                until(lambda:not (latest("ready-"+case,0) or {}).get("full"),8)
                time.sleep(2)
        fresh=stored_prefs()
        expected=("boolean","false") if not shortcut else None
        prefs_ok=fresh.get("video_fit_mode")==("string",mode) and fresh.get("video_fit")==expected
        kept=all(url in fresh.get("session",("",""))[1] for url in (old_a,old_b)) and "Keep bookmark" in fresh.get("bookmarks",("",""))[1]
        cold_request_ok=not any(p in ("/tab/kept-a","/tab/kept-b") for p in seen)
        good=bool(cold_request_ok and ready and gesture and gesture.get("trusted") and gesture.get("activation") is not False and request and request.get("ok")
                   and entered and tools and callback and prefs_ok and kept and alive())
        note("legacy "+case+" prefs -> native fullscreen","pass" if good else "fail",
             json.dumps(dict(ready=ready,gesture=gesture,request=request,entered=entered,native_tools=tools,
                             callback=callback,cold_restoration_deferred=cold_request_ok,mode=prefs_ok,prior_data=kept,alive=alive(),attempts=attempts)))
        if not good: why("upgrade-"+case); shot("upgrade-"+case)
        shell("input","keyevent","KEYCODE_BACK"); time.sleep(2)
        shell("input","keyevent","KEYCODE_HOME"); time.sleep(2)
        shell("am","force-stop",PKG); time.sleep(2)
        with lock: seen.clear()
        front()
        reopened=bool(until(lambda:path in seen,50))
        after=stored_prefs()
        note("relaunch after "+case+" fullscreen","pass" if reopened and alive() and after.get("video_fit_mode")==("string",mode)
             and after.get("video_fit")==expected and "Keep bookmark" in after.get("bookmarks",("",""))[1] else "fail")
        del PAGES[path]

def ordinary_tab_stress():
    """Seventeen ordinary pages, idle without a synthetic memory-pressure signal; confirm real tab sleep."""
    configure(sleep_tabs=True)
    adb("logcat","-c")
    measured=[]
    for i in range(17):
        path="/stress17/"+str(i)
        start=time.monotonic()
        open_(path)
        loaded=bool(until(lambda:path in seen,45))
        measured.append(round(time.monotonic()-start,3) if loaded else None)
        if not loaded or not alive():
            note("17 tabs load normally", "fail", json.dumps(measured)); return
    def awake_readings():
        return [int(n) for n in re.findall(r"Inactive tab released; awake=(\d+)", adb("logcat","-d","-s","NBTabSleep:D"))]
    slept=until(lambda: awake_readings() if awake_readings() and min(awake_readings())<=8 else None,190,5)
    keep=stored_prefs().get("session",("",""))[1]
    intact=all(HOST+"/stress17/"+str(i)+"\n" in keep for i in range(17))
    info("17-tab load timing seconds (emulator)", json.dumps(measured))
    note("17 ordinary tabs release inactive sessions without losing addresses", "pass" if slept and intact and alive() else "fail",
         json.dumps(dict(released_awake_counts=awake_readings(),kept17=intact)))
    shell("input","keyevent","KEYCODE_HOME"); time.sleep(3)
    shell("am","force-stop",PKG); time.sleep(2)
    with lock: seen.clear()
    front()
    last=until(lambda:"/stress17/16" in seen,50)
    note("17-tab session reopens last page", "pass" if last and alive() else "fail")

def download_restore_prompt():
    """A finished attachment must not be automatically re-requested as a remembered browser tab."""
    shell("rm -rf '/sdcard/Download/Nepal Browser'")
    configure(restore_tabs=True, save_history=True, strict_notice_shown=True)
    page="/tab/before-attachment"
    open_(page);ready=bool(until(lambda:page in seen and focused(),55))
    name="restore-probe.bin"
    data=random.Random(774).randbytes(2*1048576+19)
    FILES[name]=dict(data=data,cuts=[],slow=0,asked=[])
    checksum=hashlib.sha256(data).hexdigest()
    link(HOST+"/file/"+name)
    def exact():
        xml=screen()
        (OUT/"restore-download-prompt.xml").write_text(xml)
        return name in xml and re.search(r' text="Download"',xml,re.I) is not None and 'Download file?' in xml
    dialog=bool(until(exact,25) and tap("Download",10))
    complete=bool(until(lambda:saved(name)==checksum,90,2))
    before=stored_prefs().get("session",("", ""))[1]
    n=len(FILES[name]["asked"])
    shell("input","keyevent","KEYCODE_HOME");time.sleep(2)
    shell("am","force-stop",PKG);time.sleep(2)
    with lock:seen.clear()
    front();time.sleep(15)
    ui=screen();(OUT/"restore-download-relaunch.xml").write_text(ui);shot("restore-download-relaunch")
    after=stored_prefs().get("session",("", ""))[1]
    there=bool(until(lambda:page in seen,15))
    duplicate=len(FILES[name]["asked"])>n
    prompt=name in ui and re.search(r' text="Download"',ui,re.I) is not None and 'Download file?' in ui
    note("completed attachment does not re-request or prompt on ordinary browser restart","pass" if ready and dialog and complete and n==1 and not duplicate and not prompt and there and page in after else "fail",json.dumps(dict(ready=ready,dialog=dialog,complete=complete,requests_before=n,requests_after=len(FILES[name]["asked"]),session_before=before,session_after=after,duplicate_request=duplicate,duplicate_prompt=prompt,ordinary_page_restored=there)))
    if duplicate or prompt:why("restore-attachment")


def maximum_lists_verified():
    """Exact 16 Maximum defaults, actual network policy and a genuine UI action; no app changes."""
    import xml.etree.ElementTree as E
    ids="easylist easyprivacy adguard adguardmobile indian hagezi steven oisd adaway anudeep ubo uboprivacy uboquick ubounbreak bravefp braveunbreak".split()
    def network_metered(name):
        raw=shell("dumpsys","connectivity",timeout=30)
        (OUT/("network-"+name+".txt")).write_text(raw)
        active=re.search(r"(?m)^\s*Active default network:\s*(\d+)",raw)
        if not active:return None
        for line in raw.splitlines():
            if "NetworkAgentInfo" in line and ("{"+active[1]+"}" in line or "network{"+active[1]+"}" in line) and "Capabilities:" in line:
                return "NOT_METERED" not in line
        return None
    def guard_records():
        prefs=stored_prefs()
        out={}
        for i in ids:
            at=prefs.get("at_"+i,("", "0"))[1]
            guard=prefs.get("guard_at_"+i,("", "0"))[1]
            want=prefs.get("sha_"+i,("", ""))[1]
            rules=prefs.get("rules_"+i,("", "0"))[1]
            if not(at.isdigit() and int(at)>0 and guard==at and re.fullmatch("[a-fA-F0-9]{64}",want) and rules.isdigit() and int(rules)>0):continue
            got=shell("run-as "+PKG+" sha256sum files/list_"+i+".txt").split(" ",1)[0].strip()
            if got.lower()!=want.lower():continue
            out[i]=dict(at=int(at),guard_at=int(guard),sha256=got,rules=int(rules))
        return out
    def count_prefs():
        p=stored_prefs()
        return sum(1 for i in ids if p.get("sha_"+i,("", ""))[1] and p.get("rules_"+i,("", "0"))[1].isdigit() and int(p["rules_"+i][1])>0)
    dims=re.findall(r"(?:Physical|Override) size:\s*(\d+)x(\d+)",shell("wm","size"));w,h=map(int,dims[-1])
    def visible_real_tap(pattern, name):
        for attempt in range(8):
            clear_launcher_dialog();xml=screen()
            (OUT/(name+"-"+str(attempt)+".xml")).write_text(xml)
            try:
                tree=E.fromstring(xml.split("</hierarchy>")[0]+"</hierarchy>")
            except E.ParseError:return False
            parent={child:p for p in tree.iter() for child in p}
            for n in tree.iter("node"):
                label=" ".join((n.get("text",""),n.get("content-desc","")))
                if not re.search(pattern,label,re.I):continue
                t=n
                for j in range(3):
                    if t is not None and t.get("clickable")=="true" and t.get("enabled")=="true":break
                    t=parent.get(t) if t is not None else None
                if t is None or t.get("clickable")!="true":continue
                match=re.search(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",t.get("bounds",""))
                if not match:continue
                x1,y1,x2,y2=map(int,match.groups())
                if not(0<=x1<x2<=w and 85<=y1<y2<=h-75 and y2-y1>=36 and y2-y1<=h*.4):continue
                shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
                return True
            shell("input","swipe",str(w//2),str(round(h*.81)),str(w//2),str(round(h*.35)),"450")
            time.sleep(.7)
        return False
    # First exercise the explicit on-device Maximum choice on the actual
    # network; unlike automatic background updates this is user-triggered.
    shell("svc","data","enable");shell("svc","wifi","disable")
    until(lambda:network_metered("cellular")==True,45,5)
    metered=network_metered("initial")
    helper=Watch(forward=True)
    try:
        configure(level=1,strict_privacy=True,strict_notice_shown=True)
        page="/tab/list-ready";open_(page)
        ready=bool(until(lambda:page in seen and focused(),55))
        shield=bool(tap("Shields",15)) if ready else False
        summary=visible_real_tap(r"Shields level for all sites","lists-summary") if shield else False
        chosen=visible_real_tap(r"Maximum.*Brave.s default lists|^\s*Maximum\s*$","lists-maximum") if summary else False
        level=bool(until(lambda:stored_prefs().get("level")==("int","3"),20)) if chosen else False
        if level:until(lambda:count_prefs()==len(ids),650,5)
        results=guard_records()
        (OUT/"maximum-list-guard-manual.json").write_text(json.dumps(results,indent=2))
        (OUT/"maximum-list-hosts-manual.json").write_text(json.dumps(sorted(set(helper.hosts)),indent=2))
        note("Maximum explicit user selection downloads and verifies all sixteen lists","pass" if ready and shield and summary and chosen and level and len(results)==16 else "fail",json.dumps(dict(metered=metered,ready=ready,shield=shield,summary=summary,chosen=chosen,level=level,verified=len(results),ids=sorted(results),hosts=sorted(set(helper.hosts)))))
        if len(results)!=16 or not level:why("maximum-manual");shot("maximum-manual")
    finally:helper.close()
    # Automatic refresh is allowed only on unmetered networks. The test
    # emulator can use its ordinary Wi-Fi; do not modify app network policy.
    shell("svc","wifi","enable");shell("svc","data","disable")
    try:
        unmetered=bool(until(lambda:network_metered("wifi")==False,65,5))
        if unmetered:
            helper=Watch(forward=True)
            try:
                configure(level=3,strict_privacy=True,strict_notice_shown=True)
                page="/tab/list-auto-ready";open_(page)
                ready=bool(until(lambda:page in seen and alive(),55))
                if ready:until(lambda:count_prefs()==16,650,5)
                got=guard_records()
                (OUT/"maximum-list-guard-auto.json").write_text(json.dumps(got,indent=2))
                note("Maximum automatic refresh on confirmed unmetered network","pass" if ready and len(got)==16 else "fail",json.dumps(dict(ready=ready,unmetered=True,verified=len(got),ids=sorted(got))))
                if len(got)!=16:why("maximum-auto")
            finally:helper.close()
        else:
            info("Unmetered Wi-Fi not available on this emulator","The explicit user-triggered test above remains required; no automatic unmetered result is claimed from this fixture.")
    finally:
        shell("svc","data","enable")



def download_journal_recovery():
    """Recreate two synthetic crash boundaries using real app-owned final files and exact private bytes."""
    if int(shell("getprop","ro.build.version.sdk").strip()) < 29:
        info("Private staging journal not used on Android8/9","Legacy PartFile path is tested by downloads.")
        return
    import xml.etree.ElementTree as E
    def records():
        raw=shell("run-as "+PKG+" cat shared_prefs/nepal_gecko_downloads.xml")
        try:return json.loads(next(n.text for n in E.fromstring(raw).iter("string") if n.get("name")=="list"))
        except Exception:return []
    def seed(rows):
        xml='<?xml version="1.0" encoding="utf-8"?><map><string name="list">'+escape(json.dumps(rows))+'</string></map>'
        shell("run-as "+PKG+" sh -c "+shlex.quote("mkdir -p shared_prefs && printf %s "+shlex.quote(xml)+" > shared_prefs/nepal_gecko_downloads.xml"),check=True)
    def stage(row,data,uri):
        uid=row["id"]
        from urllib.parse import urlsplit,unquote
        shell("run-as "+PKG+" rm -f files/debug-journal-fixture-path")
        shell("su 0 am start -W -n %s/%s.DebugDownloadJournalActivity --el fixture_id %s --ez fixture_path_only true"%(PKG,BASE,uid),check=True)
        native_uri=until(lambda:(lambda v:v if v.startswith("file://") else None)(shell("run-as "+PKG+" cat files/debug-journal-fixture-path").strip()),20)
        assert native_uri,"app-native journal fixture path missing"
        path=unquote(urlsplit(native_uri).path)
        assert path.startswith("/data/") and path.endswith("/"+PKG+"/files/download-parts/"+str(uid)+".part"),path
        shell("am","force-stop",PKG)
        cmd="mkdir -p files/download-parts && cat > files/download-parts/"+str(uid)+".part"
        p=subprocess.run(["adb","shell","run-as "+PKG+" sh -c "+shlex.quote(cmd)],input=data,capture_output=True,timeout=30)
        assert p.returncode==0,p.stderr.decode(errors="replace")
        assert shell("run-as "+PKG+" stat -c %s "+shlex.quote(path)).strip()==str(len(data))
        meta=dict(private_part=True,ready=True,resumable=False,file=native_uri,total=len(data))
        if uri:meta["publish_uri"]=uri
        row.update(state=16,uri="",error="Interrupted",done=len(data),total=len(data),part=meta)
        return path
    def reopen_and_resume(name):
        open_("/tab/journal-ready-"+name)
        assert until(lambda:alive() and focused(),40)
        shell("su 0 am start -W -n %s/%s.DownloadLibrary"%(PKG,BASE));time.sleep(2)
        ui=screen();(OUT/("journal-before-"+name+".xml")).write_text(ui)
        row=bool(name in ui and 'tap to resume' in ui and tap(r".*tap to resume.*",15))
        ui=screen();(OUT/("journal-dialog-"+name+".xml")).write_text(ui)
        assert row and name in ui and tap("Resume",15),"expected journal resume row missing"
        def done():
            return next((x for x in records() if x["title"]==name and x["state"]==8),None)
        return until(done,60,1)
    shell("rm -rf '/sdcard/Download/Nepal Browser'")
    configure(restore_tabs=False,save_history=False)
    data=random.Random(839).randbytes(2*1048576+31);wanted=hashlib.sha256(data).hexdigest()
    name="journal-probe.bin";uid=int(time.time()*1000)
    row=dict(id=uid,when=uid,done=len(data),total=len(data),state=16,title=name,type="application/octet-stream",uri="",error="Interrupted")
    # Crash before any public destination exists: reconstruct durable private completed part.
    shell("am","force-stop",PKG)
    part=stage(row,data,None);seed([row])
    done=reopen_and_resume(name)
    prior=done.get("uri","") if done else ""
    good=bool(done and prior.startswith("content://media/") and saved(name)==wanted and "No such file" in shell("run-as "+PKG+" stat "+shlex.quote(part)))
    note("completed private journal publishes once after a restart","pass" if good else "fail",json.dumps(dict(saved=good,uri=prior)))
    if not good:
        (OUT/"journal-state-after.json").write_text(json.dumps(records(),indent=2));why("journal-before-publish");return
    # Crash between MediaStore insertion and journal identity commit: the
    # debug-only fixture creates an app-owned pending row exactly as the real code does.
    # The production app must find it by its unique token, not create a duplicate.
    pending_name="journal-pending.bin";pending_id=uid+1
    second=dict(id=pending_id,when=pending_id,done=len(data),total=len(data),state=16,title=pending_name,type="application/octet-stream",uri="",error="Interrupted")
    shell("su 0 am start -W -n %s/%s.DebugDownloadJournalActivity --el fixture_id %s"%(PKG,BASE,pending_id))
    fixture_uri=until(lambda:(lambda v:v if v.startswith("content://media/") else None)(shell("run-as "+PKG+" cat files/debug-journal-fixture-uri").strip()),20)
    assert fixture_uri,"debug pending MediaStore fixture not created"
    shell("am","force-stop",PKG)
    pending_path=stage(second,data,None);seed([done,second])
    orphan=reopen_and_resume(pending_name)
    orphan_uri=orphan.get("uri","") if orphan else ""
    reused=bool(orphan and orphan_uri==fixture_uri and saved(pending_name)==wanted and "No such file" in shell("run-as "+PKG+" stat "+shlex.quote(pending_path)))
    note("unjournaled owned pending destination is reconciled without duplicate","pass" if reused else "fail",json.dumps(dict(fixture_uri=fixture_uri,final=orphan_uri,sha_match=saved(pending_name)==wanted)))
    if not reused:why("journal-pending");return
    # Crash after the public file becomes visible but before the successful journal commit.
    # The same owned visible URI and byte-identical private copy are retained, then resumed.
    shell("am","force-stop",PKG)
    row=dict(done);path=stage(row,data,prior);seed([row,orphan])
    after=reopen_and_resume(name)
    final=after.get("uri","") if after else ""
    count=shell("su 0 sh -c "+shlex.quote("find '/sdcard/Download/Nepal Browser' -type f -name 'journal-probe*'")).splitlines()
    good2=bool(after and final==prior and saved(name)==wanted and len([x for x in count if "journal-probe" in x])==1 and "No such file" in shell("run-as "+PKG+" stat "+shlex.quote(path)))
    note("visible completed journal reconciles the same URI without duplicate","pass" if good2 else "fail",json.dumps(dict(saved=good2,prior=prior,final=final,files=count)))
    if not good2:why("journal-after-publish")

def download_private_guard():
    configure(private_default=True,strict_notice_shown=True)
    name="private-forbidden.bin"
    FILES[name]=dict(data=b"private fixture",cuts=[],slow=0,asked=[])
    link(HOST+"/file/"+name);time.sleep(8)
    xml=screen()
    log=shell("run-as "+PKG+" cat shared_prefs/nepal_gecko_downloads.xml")
    listing=shell("run-as "+PKG+" ls files/download-parts")
    note("private tabs do not retain download parts or download history","pass" if name not in log and name not in listing and "Download file?" not in xml and alive() else "fail")



def download_same_name_and_cancel():
    """Different content with same user-visible filename must not overwrite, and cancel removes only the private part."""
    if int(shell("getprop","ro.build.version.sdk").strip()) < 29:return
    import xml.etree.ElementTree as E
    def records():
        raw=shell("run-as "+PKG+" cat shared_prefs/nepal_gecko_downloads.xml")
        try:return json.loads(next(n.text for n in E.fromstring(raw).iter("string") if n.get("name")=="list"))
        except Exception:return []
    def exact_download(name):
        return bool(until(lambda: (lambda xml:name in xml and 'Download file?' in xml and re.search(r' text="Download"',xml,re.I) is not None)(screen()),25) and tap("Download",10))
    # The buffering switch is honored for modern staging and final publication. Identical content must
    # produce identical SHA-256 results when buffering is explicitly enabled or disabled.
    payload=random.Random(995).randbytes(2*1048576+113)
    expected=hashlib.sha256(payload).hexdigest()
    mode_results=[]
    for enabled in (True,False):
        configure(restore_tabs=False,save_history=False,buffer_downloads=enabled)
        name="buffer-mode-"+str(enabled).lower()+".bin"
        FILES[name]=dict(data=payload,cuts=[],slow=0,asked=[])
        page="/tab/buffer-mode-"+str(enabled).lower();open_(page)
        assert until(lambda:page in seen and focused(),40)
        link(HOST+"/file/"+name)
        dialog=exact_download(name)
        row=until(lambda:next((r for r in records() if r["state"]==8 and r["title"]==name and saved(name)==expected),None),90,2)
        pref=stored_prefs().get("buffer_downloads")==("boolean",str(enabled).lower())
        mode_results.append(dict(enabled=enabled,dialog=dialog,pref=pref,sha=saved(name),passed=bool(row and dialog and pref)))
    note("both download buffering preferences preserve identical bytes","pass" if all(x["passed"] and x["sha"]==expected for x in mode_results) else "fail",json.dumps(mode_results))
    shell("rm -rf '/sdcard/Download/Nepal Browser'")
    configure(restore_tabs=False,save_history=False)
    checks=[]
    for i in range(2):
        key="same-source-"+str(i)+".bin";data=random.Random(440+i).randbytes(1024*1024+29)
        expected=hashlib.sha256(data).hexdigest()
        FILES[key]=dict(data=data,cuts=[],slow=0,asked=[],filename="same-name.bin")
        page="/tab/same-ready-"+str(i);open_(page)
        assert until(lambda:page in seen and focused(),40)
        link(HOST+"/file/"+key)
        who=exact_download("same-name.bin")
        row=until(lambda:next((r for r in records() if r["state"]==8 and r["title"].startswith("same-name") and saved(r["title"])==expected),None),90,2)
        assert row and who,"same-name download was not saved"
        checks.append((row["uri"],row["title"],expected))
    ok=checks[0][0]!=checks[1][0] and checks[0][1]!=checks[1][1] and all(saved(n)==h for _,n,h in checks)
    note("two same-name completed downloads preserve distinct files and SHA256","pass" if ok else "fail",json.dumps(checks))
    if not ok:why("same-name")
    # Cancel an actual held partial via native DownloadLibrary actions.
    name="cancel-fixture.bin";data=random.Random(880).randbytes(20*1048576+31)
    plan=dict(data=data,cuts=[],slow=.01,asked=[],staged=4*1048576,sent=0,at_gate=threading.Event(),release=threading.Event())
    FILES[name]=plan
    page="/tab/cancel-ready";open_(page);assert until(lambda:page in seen and focused(),40)
    link(HOST+"/file/"+name)
    dialog=exact_download(name)
    try:
        def part():
            from urllib.parse import urlsplit,unquote
            r=next((x for x in records() if x.get("title")==name and x.get("part")),None)
            if not r:return None
            path=unquote(urlsplit(r["part"]["file"]).path)
            if "/files/download-parts/" not in path:return None
            size=shell("run-as "+PKG+" stat -c %s "+shlex.quote(path)).strip()
            return (r,path,int(size)) if size.isdigit() and int(size)>1048576 else None
        staged=until(lambda:part() if plan["at_gate"].is_set() else None,40)
        assert dialog and staged,"cancel partial did not reach disk"
        row,path,size=staged
        shell("su 0 am start -W -n %s/%s.DownloadLibrary"%(PKG,BASE));time.sleep(2)
        xml=until(lambda:(lambda x:x if name in x else None)(screen()),35)
        (OUT/"cancel-before.xml").write_text(xml or "")
        if not xml:
            shot("cancel-row-missing");why("cancel-row-missing")
            raise AssertionError("cancel row missing")
        assert tap(re.escape(name),15),"cancel row not tapped"
        choice=bool(tap("Cancel download",15))
        confirmed=bool(until(lambda:"Cancel this transfer" in screen(),10) and tap("Cancel download",10)) if choice else False
        (OUT/"cancel-confirm.json").write_text(json.dumps(dict(requests=plan.get("requests",[]),confirmed=confirmed,gate_released=plan["release"].is_set(),state=records()),indent=2))
        plan["release"].set()
        final=until(lambda:next((r for r in records() if r["title"]==name and r["state"]==16 and r.get("error")=="Cancelled"),None),50,1)
        removed=bool(final and not final.get("part") and "No such file" in shell("run-as "+PKG+" stat "+shlex.quote(path)) and not saved(name))
        note("cancel deletes only the confirmed interrupted private part","pass" if removed and confirmed else "fail",json.dumps(dict(part_bytes=size,confirmed=confirmed,removed=removed)))
        if not removed:why("cancel-part")
    finally:plan["release"].set()


def main():
    test_focus_parser()
    for port in (PORT, PORT2): threading.Thread(target=http.server.ThreadingHTTPServer(("0.0.0.0", port), H).serve_forever, daemon=True).start()
    adb("install", "-r", "-g", APK, check=True, timeout=300)
    adb("logcat", "-G", "16M")        # the whole run stays readable
    adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c"); adb("logcat", "-b", "events", "-c")
    network()
    steps = (clean_starts, floating, rotate, quick_return, many_tabs, memory, random_taps, strict_onboarding, fullscreen_upgrade, ordinary_tab_stress, readings, traces, tor, private_lock, downloads, own_connections, blocking, lazy_external_panel, startup_google_dependency, download_restore_prompt, download_journal_recovery, download_private_guard, download_same_name_and_cancel)
    only = os.environ.get("NB_STEPS", "").split()           # older Android versions run a part of them
    for step in [s for s in steps if not only or s.__name__ in only]:
        try: step()
        except Exception as e: note(step.__name__, "fail", "test error: " + repr(e))
    found, text = crashes(); exits()
    (OUT / "exits.json").write_text(json.dumps(list(EXITS.values()), indent=1))
    (OUT / "crash-log.txt").write_text(text); (OUT / "logcat.txt").write_text(adb("logcat", "-d")[-3_000_000:])
    note("no crash of the app in the whole run", "fail" if found or died() else "pass", json.dumps(died()) + text[-3000:] if found or died() else "")
    (OUT / "device-results.json").write_text(json.dumps(results, indent=1))
    lines = ["| Check | Result |", "|---|---|"] + ["| %s | %s |" % (r["check"], r["result"]) for r in results]
    (OUT / "device-results.md").write_text("\n".join(lines) + "\n")
    sys.exit(1 if any(r["result"] not in ("pass", "info") for r in results) else 0)

if __name__ == "__main__": main()
