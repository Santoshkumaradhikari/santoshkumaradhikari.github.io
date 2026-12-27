#!/usr/bin/env python3
"""Runs Nepal Scan or Nepal Print on an emulator. Usage: device.py scan|print app.apk outdir"""
import xml.etree.ElementTree as ET
import pathlib, re, subprocess, sys, time

APP, APK, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True)
PKG = "np.com.santoshkumaradhikari." + APP
ACT = PKG + "/" + PKG + (".MainActivity" if APP == "scan" else ".PrintActivity")
WORDS = ("Quick actions",) if APP == "scan" else ("Document studio",)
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
def texts(import_sample=False):
    sh("rm", "-f", "/sdcard/ui.xml")
    status = sh("uiautomator", "dump", "/sdcard/ui.xml", t=15)
    try: tree = ET.fromstring(sh("cat", "/sdcard/ui.xml"))
    except ET.ParseError:
        print("UI dump failed", status[:200], flush=True)
        return []
    packages = {n.get("package") for n in tree.iter("node")}
    def press(package, label):
        for node in tree.iter("node"):
            if node.get("package") != package or node.get("text", "").lower() != label.lower(): continue
            coords = re.findall(r"\d+", node.get("bounds", ""))
            if len(coords) != 4: continue
            x,y,u,v = map(int, coords)
            print("Test dialog", package, label, flush=True)
            sh("input", "tap", str((x+u)//2), str((y+v)//2))
            time.sleep(2)
            return True
    labels = {n.get("text", "").lower() for n in tree.iter("node")}
    if packages == {"android"} and "pixel launcher isn't responding" in labels and press("android", "Wait"):
        return []
    if import_sample and "open shared pdf?" in labels and press(PKG, "Open"):
        return []
    if PKG not in packages:
        print("Unexpected foreground", packages, [n.get("text") for n in tree.iter("node") if n.get("text")][:6], flush=True)
    return [v for node in tree.iter("node") if node.get("package") == PKG
            for v in (node.get("text",""), node.get("content-desc","")) if v.strip()]
def until(f, s):
    end = time.time() + s
    while time.time() < end:
        v = f()
        if v: return True
        time.sleep(1)
    return False
def has(*w): return lambda: any(any(q.lower() in t.lower() for t in texts()) for q in w)
def start(): print(sh("am", "start", "-W", "-n", ACT), flush=True)

def taps(seed):
    """1,500 random taps. If Android itself (not the app) stops on the emulator, its reason is printed and the same taps are repeated once."""
    for turn in (1, 2):
        start(); o = sh("monkey", "-p", PKG, "-s", str(seed), "--throttle", "100", "--pct-syskeys", "0", "--pct-appswitch", "4", "-v", "1500", t=720)
        if o == "ADB TIMEOUT":
            print("Timed out", sh("dumpsys", "activity", "top", t=10)[:250], flush=True)
            raise RuntimeError("Input test timed out, seed %d" % seed)
        if "Events injected: 1500" in o: return note("1,500 random taps, run %d" % seed, True, "" if turn == 1 else "on the second try; Android itself stopped in the first")
        lines = [l[:230] for l in adb("logcat", "-d", "-b", "crash,main,system").splitlines()]
        why = [i for i, l in enumerate(lines) if re.search(r"FATAL EXCEPTION|Fatal signal|WATCHDOG|System server|am_crash|Abort message", l)]
        print("REASON", *[l for i in why[-4:] for l in lines[i:i + 14]], sep="\n  ", flush=True)
        if "System appears to have crashed" not in o or PKG in adb("logcat", "-b", "crash", "-d"): break
        until(lambda: sh("getprop", "sys.boot_completed").strip() == "1" and "package:" in sh("pm", "path", PKG), 120); time.sleep(20)
    note("1,500 random taps, run %d" % seed, False, o[-300:])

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
    note("installs", "Success" in adb("install", "-r", "-g", APK, t=300))
    adb("logcat", "-G", "16M"); adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
    sh("svc", "power", "stayon", "true")
    sh("input", "keyevent", "KEYCODE_WAKEUP")
    sh("wm", "dismiss-keyguard")
    start(); home = until(has(*WORDS), 60)
    note("opens to its home screen", home, "" if home else str(texts()[:20]))
    shot("home")
    note("asks for no internet access", "android.permission.INTERNET" not in sh("dumpsys", "package", PKG))

    f = OUT / "sample.pdf"; f.write_bytes(pdf("Namaste")); adb("push", str(f), "/sdcard/Download/nepal-sample.pdf")
    sh("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file:///sdcard/Download/nepal-sample.pdf")
    def find_pdf():
        q = sh("content", "query", "--uri", "content://media/external/file", "--projection", "_id:_display_name")
        return re.search(r"_id=(\d+), _display_name=nepal-sample\.pdf", q)
    until(find_pdf, 30)
    m = find_pdf()
    if not m: note("opens a PDF from another app", "unclear", "the emulator did not list the file")
    else:
        before = set(texts())
        sh("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "content://media/external/file/" + m.group(1), "-t", "application/pdf", "--grant-read-uri-permission", "-n", ACT)
        def pdf_visible():
            return any(re.search(r"nepal-sample|of 2|/ ?2|2 pages", t, re.I) for t in texts(import_sample=True) if t not in before)
        until(pdf_visible, 40)
        new = [t for t in texts() if t not in before]; shot("opened-pdf"); print("new on the screen:", new[:30], flush=True)
        good = any(re.search(r"nepal-sample|of 2|/ ?2|2 pages", t, re.I) for t in new); bad = any(re.search(r"could not|cannot|error|failed", t, re.I) for t in new)
        note("opens a PDF from another app", True if good and alive() else False if bad or not alive() else "unclear")

    sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(2); sh("am", "kill", PKG)
    if not until(lambda: not alive(), 15):
        print("Process still running in background, forcing cold restart", flush=True)
        sh("am", "force-stop", PKG)
    note("process actually closed", until(lambda: not alive(), 15))
    start()
    note("comes back after Android closed it", bool(until(alive, 10)) and bool(until(lambda: len(texts()) > 5, 40))); shot("after-kill")
    sh("am", "force-stop", PKG); sh("cmd", "uimode", "night", "yes"); sh("settings", "put", "system", "font_scale", "1.3"); start()
    def home_after_restore():
        screen = texts()
        if APP == "scan" and "Back to documents" in screen and any("of 2" in t for t in screen):
            print("Restored sample PDF, returning to documents", flush=True)
            sh("input", "keyevent", "KEYCODE_BACK")
            return False
        # With large fonts the Quick actions section can be below the visible area.
        if APP == "scan":
            return "Your documents" in screen and "Make every page clear" in screen
        return any(q.lower() in t.lower() for q in WORDS for t in screen)
    visible = until(home_after_restore, 60)
    note("dark mode and large text", visible and sh("settings", "get", "system", "font_scale").strip() == "1.3" and "night mode: yes" in sh("cmd", "uimode", "night").lower(), "" if visible else str(texts()[:12]))
    shot("dark-large")
    sh("cmd", "uimode", "night", "no"); sh("settings", "put", "system", "font_scale", "1.0")
    sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", "1"); time.sleep(5); shot("sideways")
    note("turning the phone", alive() and until(lambda: len(texts()) > 5, 30)); sh("settings", "put", "system", "user_rotation", "0"); time.sleep(3)
    note("an update installs over it", "Success" in adb("install", "-r", "-g", APK, t=300))
    for line in adb("logcat", "-d").splitlines():
        if "WebViewFactory: Loading" in line or "Uncaught SyntaxError" in line or "Uncaught TypeError" in line:
            print(line[:230], flush=True)
    for seed in (11, 23, 47):
        taps(seed)
    events = adb("logcat", "-b", "events", "-d")
    c = adb("logcat", "-b", "crash", "-d")
    if adb("get-state", t=10).strip() != "device" or not events.strip() or any(
            err in output for err in ("ADB TIMEOUT", "adb: error:", "adb: device", "logcat: failed") for output in (events, c)):
        raise RuntimeError("Device disconnected or logcat unavailable; cannot verify crashes or freezes")
    anr = [l for l in events.splitlines() if "am_anr" in l and PKG in l]
    note("no crash and no freeze", PKG not in c and not anr, (c[-4000:] if PKG in c else "") + "\n".join(anr))

try: main()
except Exception as e: note("test run", False, repr(e))
(OUT / "logcat.txt").write_text(adb("logcat", "-d")[-2_000_000:])
(OUT / "results.md").write_text("| Check | Result |\n|---|---|\n" + "".join("| %s | %s |\n" % r for r in results))
sys.exit(any(s != "pass" for _, s in results))
