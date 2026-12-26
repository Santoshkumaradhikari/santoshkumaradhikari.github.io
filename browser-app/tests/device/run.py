#!/usr/bin/env python3
"""Drives the real app on an Android emulator, through adb. Usage: run.py app.apk outdir

The pages come from this script and report their own sizes, so nothing has to be read off the screen:
1. A Shorts-style player goes to the floating window and back; the video must be exactly as before.
2. Turning the phone and back. 3. Many tabs, a low-memory signal, and a restart: the last page comes back.
4. Random taps. Any crash of the app fails the run.
"""
import http.server, json, pathlib, re, subprocess, sys, threading, time

APK, OUT = sys.argv[1], pathlib.Path(sys.argv[2])
PKG = "np.com.santoshkumaradhikari.browser.gecko"
ACT = PKG + "/" + PKG + ".GeckoBrowserActivity"
PORT, HOST = 8123, "http://10.0.2.2:8123"
OUT.mkdir(parents=True, exist_ok=True)
sizes, seen, results = [], [], []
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
        with lock: seen.append(self.path)
        if self.path.startswith("/player/"): self.send(PLAYER.replace("KIND", re.sub(r"\W", "", self.path[8:])))
        else: self.send("<!doctype html><title>Page %s</title><meta name=viewport content='width=device-width'><h1>%s</h1><p>%s</p><a href='/tab/link'>link</a><input><video controls></video>" % (self.path[-3:], re.sub(r"[^\w/]", "", self.path), "text " * 3000))
    def do_POST(self):
        body = self.rfile.read(int(self.headers.get("content-length", 0)))
        try:
            with lock: sizes.append((time.time(), json.loads(body)))
        except ValueError: pass
        self.send("ok", "text/plain")


def adb(*a, check=False, timeout=90):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=timeout, errors="replace")
    except subprocess.TimeoutExpired: return ""
    if check and r.returncode: raise SystemExit("adb " + " ".join(a) + ": " + r.stdout + r.stderr)
    return r.stdout + r.stderr

def shell(*a, **k): return adb("shell", *a, **k)
def shot(name):
    try: (OUT / (name + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
    except subprocess.TimeoutExpired: pass
def alive(): return bool(shell("pidof", PKG).strip())
def crashes():
    t = adb("logcat", "-b", "crash", "-d")
    return [x for x in re.findall(r"Process: (\S+?),? ", t) if x == PKG], t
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

def why():
    """What to read in the job's log when a start fails."""
    keep = [l for l in adb("logcat", "-d").splitlines() if re.search(r"NepalBrowser|Gecko|ActivityTaskManager|AndroidRuntime|Exception|" + re.escape(PKG), l)]
    print("pages asked for:", seen[-10:], "| running:", alive(), flush=True)
    print("\n".join("LOG " + l[:300] for l in keep[-90:]), flush=True)

def clean_starts():
    """A new installation that is opened by a link from another app, right after the emulator started and three more times."""
    good = []
    for n in range(4):
        if n: shell("pm", "clear", PKG); time.sleep(3); adb("logcat", "-c")
        path = "/tab/start%d" % n
        began = time.time()
        open_(path)
        ok = bool(until(lambda: path in seen, 100)) and alive()
        good.append(ok); print("clean start", n, ok, "%.0f s" % (time.time() - began), flush=True)
        time.sleep(6); shot("first-start-%d" % n)
        if not ok: why()
    note("a new installation opens a link", "pass" if all(good) else "unclear" if all(good[1:]) else "fail", str(good))
    adb("install", "-r", "-g", APK, timeout=300)

def floating():
    for kind in ("plain", "reads", "keeps"):
        open_("/player/" + kind)
        before = settled(kind, 60, lambda s: s["playing"] and s["video"][3] > 100)
        if not before: note("floating " + kind, "fail", "the page did not play: " + json.dumps(latest(kind, 0))); shot("fail-" + kind); continue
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

def random_taps():
    for seed in (11, 23, 47):
        front(); time.sleep(3)
        out = shell("monkey", "-p", PKG, "-s", str(seed), "--throttle", "100", "--pct-syskeys", "0", "--pct-appswitch", "4",
                    "--ignore-timeouts", "--ignore-security-exceptions", "-v", "1500", timeout=420)
        (OUT / ("monkey-%d.txt" % seed)).write_text(out[-20000:])
        bad = "// CRASH: " + PKG in out
        note("1,500 random taps, run %d" % seed, "fail" if bad else "pass", "\n".join(l for l in out.splitlines() if l.startswith("// "))[:1500] if bad else "")
        shot("monkey-%d" % seed)


def main():
    threading.Thread(target=http.server.ThreadingHTTPServer(("0.0.0.0", PORT), H).serve_forever, daemon=True).start()
    adb("install", "-r", "-g", APK, check=True, timeout=300)
    adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
    network()
    for step in (clean_starts, floating, rotate, many_tabs, random_taps):
        try: step()
        except Exception as e: note(step.__name__, "fail", "test error: " + repr(e))
    found, text = crashes()
    (OUT / "crash-log.txt").write_text(text); (OUT / "logcat.txt").write_text(adb("logcat", "-d")[-3_000_000:])
    note("no crash of the app in the whole run", "fail" if found else "pass", text[-3000:] if found else "")
    (OUT / "device-results.json").write_text(json.dumps(results, indent=1))
    lines = ["| Check | Result |", "|---|---|"] + ["| %s | %s |" % (r["check"], r["result"]) for r in results]
    (OUT / "device-results.md").write_text("\n".join(lines) + "\n")
    sys.exit(1 if any(r["result"] == "fail" for r in results) else 0)

if __name__ == "__main__": main()
