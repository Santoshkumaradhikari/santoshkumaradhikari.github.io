#!/usr/bin/env python3
"""Runs Nepal Scan or Nepal Print on an emulator. Usage: device.py scan|print app.apk outdir"""
import xml.etree.ElementTree as ET
import pathlib, re, subprocess, sys, time

APP, APK, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True)
PKG = "np.com.santoshkumaradhikari." + APP
ACT = PKG + "/" + PKG + (".MainActivity" if APP == "scan" else ".PrintActivity")
WORDS = ("Quick actions",) if APP == "scan" else ("Document studio",)
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent)); import emulator
results = []

def adb(*a, t=120):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "ADB TIMEOUT"
def sh(*a, t=120): return adb("shell", *a, t=t)
def note(name, ok, more=""):
    s = ok if isinstance(ok, str) else "pass" if ok else "fail"
    results.append((name, s)); print(s.upper(), name, more, flush=True)
def shot(n): (OUT / (n + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def alive(): return sh("pidof", PKG).strip().isdigit()
def texts():
    sh("rm", "-f", "/sdcard/ui.xml"); sh("uiautomator", "dump", "/sdcard/ui.xml", t=15)
    try: tree = ET.fromstring(sh("cat", "/sdcard/ui.xml"))
    except ET.ParseError: tree = ET.Element("none")
    return [v for node in tree.iter("node") if node.get("package") == PKG
            for v in (node.get("text", ""), node.get("content-desc", "")) if v.strip()] + (page() if APP == "print" else [])
def page():
    """Nepal Print draws its screen as a page, so its words are read the way Chrome's inspector does."""
    import json, urllib.request, websocket
    try:
        adb("forward", "tcp:9333", "localabstract:webview_devtools_remote_" + sh("pidof", PKG).strip().split(" ")[0])
        l = [p for p in json.load(urllib.request.urlopen("http://127.0.0.1:9333/json", timeout=5)) if p.get("type") == "page"]
        w = websocket.create_connection(l[0]["webSocketDebuggerUrl"], timeout=20, suppress_origin=True)
        try:
            w.send(json.dumps({"id": 1, "method": "Runtime.evaluate", "params": {"expression": "document.body.innerText", "returnByValue": True}}))
            while True:
                m = json.loads(w.recv())
                if m.get("id") == 1: return [t for t in (m["result"]["result"].get("value") or "").split("\n") if t.strip()]
        finally: w.close()
    except Exception: return []
def press(word):
    sh("uiautomator", "dump", "/sdcard/ui.xml"); m = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % word, sh("cat", "/sdcard/ui.xml"), re.I)
    if m: a = [int(v) for v in m.groups()]; sh("input", "tap", str((a[0] + a[2]) // 2), str((a[1] + a[3]) // 2))
    return bool(m)
def until(f, s):
    end = time.time() + s
    while time.time() < end:
        v = f()
        if v: return True
        time.sleep(1)
    return False
def has(*w): return lambda: any(any(q.lower() in t.lower() for t in texts()) for q in w)
def start(): print(sh("am", "start", "-W", "-n", ACT).strip()[-300:], flush=True)

def pdf(words):
    """A small valid PDF with real text on two pages."""
    o = ["<</Type/Catalog/Pages 2 0 R>>", "<</Type/Pages/Kids[3 0 R 4 0 R]/Count 2>>"]
    for i in (5, 6): o.append("<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Contents %d 0 R/Resources<</Font<</F 7 0 R>>>>>>" % i)
    for n in (1, 2):
        c = "BT /F 28 Tf 60 740 Td (%s page %d) Tj ET" % (words, n); o.append("<</Length %d>>stream\n%s\nendstream" % (len(c), c))
    o.append("<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>")
    b, at = b"%PDF-1.4\n", []
    for i, x in enumerate(o, 1): at.append(len(b)); b += ("%d 0 obj\n%s\nendobj\n" % (i, x)).encode()
    s = len(b); b += ("xref\n0 %d\n0000000000 65535 f \n" % (len(o) + 1) + "".join("%010d 00000 n \n" % a for a in at)
                      + "trailer<</Size %d/Root 1 0 R>>\nstartxref\n%d\n%%%%EOF" % (len(o) + 1, s)).encode()
    return b

def main():
    emulator.settle(keep_play_services=APP == "scan")
    note("installs", "Success" in adb("install", "-r", "-g", APK, t=300))
    adb("logcat", "-G", "16M"); adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
    start(); home = until(has(*WORDS), 90); note("opens to its home screen", home, "" if home else "on the screen: %r" % texts()[:25]); shot("home")
    note("asks for no internet access", "android.permission.INTERNET" not in sh("dumpsys", "package", PKG))

    f = OUT / "sample.pdf"; f.write_bytes(pdf("Namaste")); adb("push", str(f), "/sdcard/Download/nepal-sample.pdf")
    sh("content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary"); time.sleep(4)
    q = sh("content", "query", "--uri", "content://media/external/file", "--projection", "_id:_data"); m = re.search(r"_id=(\d+), _data=\S*nepal-sample\.pdf", q)
    if not m: note("opens a PDF from another app", "unclear", "the emulator did not list the file")
    else:
        before = set(texts())
        sh("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "content://media/external/file/" + m.group(1), "-t", "application/pdf", "--grant-read-uri-permission", "-n", ACT)
        time.sleep(12)
        if APP == "scan": note("asks before it opens a shared PDF", press("Open")); time.sleep(12)
        new = [t for t in texts() if t not in before]; shot("opened-pdf"); print("new on the screen:", new[:30], flush=True)
        good = any(re.search(r"nepal-sample|of 2|/ ?2|2 pages", t, re.I) for t in new); bad = any(re.search(r"could not|cannot|error|failed", t, re.I) for t in new)
        note("opens a PDF from another app", True if good and alive() else False if bad or not alive() else "unclear")

    sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(2); sh("am", "kill", PKG)
    note("process actually closed", until(lambda: not alive(), 15))
    start()
    note("comes back after Android closed it", bool(until(alive, 10)) and bool(until(lambda: len(texts()) > 5, 60)), "on the screen: %r" % texts()[:25]); shot("after-kill")
    sh("am", "force-stop", PKG); sh("cmd", "uimode", "night", "yes"); sh("settings", "put", "system", "font_scale", "1.3"); start()
    note("dark mode and large text", until(has(*WORDS), 60)); shot("dark-large")
    sh("cmd", "uimode", "night", "no"); sh("settings", "put", "system", "font_scale", "1.0")
    sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", "1"); time.sleep(5); shot("sideways")
    note("turning the phone", alive() and len(texts()) > 5); sh("settings", "put", "system", "user_rotation", "0"); time.sleep(3)
    note("an update installs over it", "Success" in adb("install", "-r", "-g", APK, t=300))
    emulator.taps(PKG, start, note)
try: main()
except Exception as e: note("test run", False, repr(e))
(OUT / "logcat.txt").write_text(adb("logcat", "-d")[-2_000_000:])
(OUT / "results.md").write_text("| Check | Result |\n|---|---|\n" + "".join("| %s | %s |\n" % r for r in results))
sys.exit(any(s != "pass" for _, s in results))
