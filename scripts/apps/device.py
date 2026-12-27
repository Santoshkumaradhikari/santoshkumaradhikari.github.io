#!/usr/bin/env python3
"""Updates the published app to the new one on an emulator and checks that nothing is lost.
Usage: device.py APP old.apk new.apk OUTDIR. Both files carry the same throwaway test key."""
import base64, json, pathlib, re, subprocess, sys, time
from xml.sax.saxutils import escape
APP, OLD, NEW, OUT = sys.argv[1], sys.argv[2], sys.argv[3], pathlib.Path(sys.argv[4]); OUT.mkdir(parents=True, exist_ok=True)
CFG = json.loads((pathlib.Path(__file__).parent / "apps.json").read_text())[APP]; PKG = "np.com.santoshkumaradhikari." + APP; DATA = "/data/data/" + PKG
results = []
def adb(*a, t=120):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "ADB TIMEOUT"
def sh(cmd, t=120): return adb("shell", cmd, t=t)
def note(n, ok, more=""): s = "pass" if ok else "fail"; results.append((n, s)); print(s.upper(), n, more, flush=True)
def shot(n): (OUT / (n + ".png")).write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def alive(): return sh("pidof " + PKG).strip().isdigit()
def front(): return bool(re.search(r"(ResumedActivity|mFocusedApp).*" + re.escape(PKG + "/"), sh("dumpsys activity activities")))
def until(f, s):
    end = time.time() + s
    while time.time() < end:
        v = f()
        if v: return v
        time.sleep(1)
def start(): sh("am start -W -n %s/.MainActivity" % PKG); ok = until(front, 40); time.sleep(5); return bool(ok and alive())
def version(): return (re.search(r"versionName=(\S+)", sh("dumpsys package " + PKG)) or [0, "?"])[1]
def stop(): sh("am force-stop " + PKG); time.sleep(2)
def put(path, text):
    f = OUT / "seed.tmp"; f.write_text(text); adb("push", str(f), "/data/local/tmp/seed"); f.unlink()
    own = sh("stat -c %u:%g " + DATA).strip()
    sh("mkdir -p %s; cp /data/local/tmp/seed %s; chown %s %s %s; chmod 660 %s; restorecon -R %s" % (path.rsplit("/", 1)[0], path, own, path.rsplit("/", 1)[0], path, path, DATA))
def prefs(file, values):
    """Adds settings to what the published app saved itself."""
    p = "%s/shared_prefs/%s.xml" % (DATA, file); x = sh("cat " + p + " 2>/dev/null"); body = (re.search(r"<map>(.*)</map>", x, re.S) or [0, ""])[1]
    for k, v in values.items():
        body = re.sub(r'\s*<(\w+) name="%s"(?: [^>]*/>|>.*?</\1>)' % re.escape(k), "", body, flags=re.S)
        body += ('<boolean name="%s" value="%s" />' % (k, str(v).lower()) if isinstance(v, bool) else '<int name="%s" value="%d" />' % (k, v) if isinstance(v, int)
                 else '<string name="%s">%s</string>' % (k, escape(v, {'"': "&quot;"})))
    put(p, "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>%s</map>\n" % body)
def saved(file): return sh("cat %s/shared_prefs/%s.xml" % (DATA, file)).replace("&quot;", '"')
def sql(q): return sh('sqlite3 %s/databases/battery.db "%s"' % (DATA, q)).strip()

def fill():
    if APP == "ask":
        prefs("ask", {"chat": json.dumps([{"r": "u", "t": "Dharahara question"}, {"r": "b", "q": "Dharahara question", "t": "Dharahara answer kept", "s": "Wikipedia"}]), "shareHistory": True})
        prefs("keys", {"gemini": "not-a-real-key-123", "customName": "My service"})
        put(DATA + "/files/answers.json", json.dumps([{"k": "who built dharahara", "t": "Bhimsen Thapa", "s": "Wikipedia", "at": 1700000000000}]))
    if APP == "battery":
        now = int(time.time() * 1000)
        print("table:", sql("INSERT INTO sessions(kind,start_ts,end_ts,start_level,end_level,mah,charger) VALUES('charge',%d,%d,31,82,2222.5,'TestCable');" % (now - 9000000, now - 7200000)))
        sql("INSERT INTO samples(ts,elapsed,uptime,level,plugged,status,screen) VALUES(%d,1,1,57,1,2,0);" % (now - 8000000)); prefs("battery", {"a_custom_lvl": 77, "charger_label": "TestCable"})
    if APP == "budbridge": prefs("budbridge", {"irk": base64.b64encode(bytes(range(16))).decode(), "irk_addr": "00:11:22:33:44:55", "last_name": "Test buds", "hold_l": 3})
    if APP == "ganana":
        for f in ("MainActivity", "ToolActivity"): prefs(f, {"city": 3, "fx": '{"kept":"yes"}'})
def kept():
    if APP == "ask":
        a, k = saved("ask"), saved("keys")
        note("chat and settings kept", "Dharahara answer kept" in a and 'name="shareHistory" value="true"' in a)
        note("saved answers kept", "Bhimsen Thapa" in sh("cat %s/files/answers.json" % DATA))
        note("AI key kept, now encrypted", "gemini.encrypted" in k and "not-a-real-key-123" not in k and "My service" in k)
    elif APP == "battery":
        note("charging history kept", "TestCable" in sql("SELECT charger FROM sessions WHERE start_level=31 AND end_level=82 AND mah=2222.5;"), sql("SELECT count(*) FROM sessions;"))
        note("samples kept", sql("SELECT count(*) FROM samples WHERE level=57 AND plugged=1;") not in ("", "0")); s = saved("battery")
        note("settings kept", 'name="a_custom_lvl" value="77"' in s and "TestCable" in s)
    elif APP == "budbridge":
        s = saved("budbridge"); note("earbud settings kept", all(x in s for x in ("Test buds", 'name="hold_l" value="3"', "00:11:22:33:44:55")) and ('name="irk"' in s or 'name="irk_secure"' in s), re.sub(r">[^<]+<", ">…<", s)[-700:])
    elif APP == "ganana": note("city and saved rates kept", all('name="city" value="3"' in saved(f) and '"kept":"yes"' in saved(f) for f in ("MainActivity", "ToolActivity")))
    else: note("no saved data to lose", "No such file" in sh("ls %s/shared_prefs" % DATA) or not sh("ls %s/shared_prefs" % DATA).strip())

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
def main():
    api = sh("getprop ro.build.version.sdk").strip(); abis = sh("getprop ro.product.cpu.abilist")
    if APP == "ask" and "arm64" not in abis:
        if api == "30": note("the emulator can run the app", False, abis)
        else: results.append(("cannot run on this emulator (needs a 64-bit ARM phone)", "skipped"))
        return
    print(adb("root")); time.sleep(4); adb("wait-for-device"); assert "uid=0" in sh("id"), "no root on the emulator"
    note("published version installs", "Success" in adb("install", "-g", OLD, t=300)); was = version(); note("published version %s opens" % was, start()); shot("1-published")
    stop(); fill(); note("published version opens with the data", start()); shot("2-published-with-data"); stop()
    adb("logcat", "-G", "16M"); adb("logcat", "-c"); adb("logcat", "-b", "crash", "-c")
    note("updates over %s without uninstalling" % was, "Success" in adb("install", "-r", "-g", NEW, t=300) and version() == CFG["version"], version())
    note("opens after the update", start()); shot("3-updated"); time.sleep(8); kept()
    sh("input keyevent KEYCODE_HOME"); time.sleep(2); sh("am kill " + PKG); time.sleep(2); note("comes back after Android closed it", start())
    stop(); sh("cmd uimode night yes"); sh("settings put system font_scale 1.3"); note("dark mode and large text", start()); shot("4-dark-large")
    sh("cmd uimode night no"); sh("settings put system font_scale 1.0"); sh("settings put system accelerometer_rotation 0"); sh("settings put system user_rotation 1"); time.sleep(5); shot("5-sideways")
    note("turning the phone", alive()); sh("settings put system user_rotation 0"); time.sleep(3); stop(); start(); kept()
    for seed in (11, 23, 47):
        taps(seed)
    events = adb("logcat", "-b", "events", "-d")
    c = adb("logcat", "-b", "crash", "-d")
    if adb("get-state", t=10).strip() != "device" or not events.strip() or any(
            err in output for err in ("ADB TIMEOUT", "adb: error:", "adb: device", "logcat: failed") for output in (events, c)):
        raise RuntimeError("Device disconnected or logcat unavailable; cannot verify crashes or freezes")
    anr = [l for l in events.splitlines() if "am_anr" in l and PKG in l]
    if anr:
        for path in sh("ls -t /data/anr").splitlines()[:10]:
            if not re.fullmatch(r"anr_[a-zA-Z0-9_.-]+", path): continue
            dump = sh("head -c 200000 /data/anr/" + path)
            if "Cmd line: " + PKG + "\n" in dump:
                stack = re.search(r'(?ms)^"main".*?\n\n', dump)
                if stack: print("ANR main thread", stack.group()[:3500], flush=True)
    note("no crash and no freeze", PKG not in c and not anr, (c[-4000:] if PKG in c else "") + "\n".join(anr))
try: main()
except Exception as e: note("test run", False, repr(e))
(OUT / "logcat.txt").write_text(adb("logcat", "-d")[-2_000_000:])
(OUT / "results.md").write_text("| Check | Result |\n|---|---|\n" + "".join("| %s | %s |\n" % r for r in results))
sys.exit(any(s == "fail" for _, s in results))
