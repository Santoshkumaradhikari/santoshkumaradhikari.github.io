#!/usr/bin/env python3
"""Compares two versions of Battery Monitor on one emulator: is the Now screen rebuilt while it is open, does it stay
still under a finger, do the numbers still change, and how smoothly does it scroll?
Usage: smooth.py old.apk new.apk OUTDIR [test-edition.apk]. All files carry throwaway or test keys."""
import json, pathlib, re, subprocess, sys, threading, time
OLD, NEW, OUT = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]); OUT.mkdir(parents=True, exist_ok=True)
EDITION = sys.argv[4] if len(sys.argv) > 4 else None
PKG = "np.com.santoshkumaradhikari.battery"; CLS = PKG + ".MainActivity"
results = []
def adb(*a, t=180):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
def sh(c, t=180): return adb("shell", c, t=t)
def note(n, ok, more=""): results.append((n, "pass" if ok else "FAIL", str(more))); print("PASS" if ok else "FAIL", n, "|", more, flush=True); return ok
def png(name=None):
    b = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout
    if name: (OUT / (name + ".png")).write_bytes(b)
    return b
def raw():
    b = subprocess.run(["adb", "exec-out", "screencap"], capture_output=True).stdout
    w, h = int.from_bytes(b[0:4], "little"), int.from_bytes(b[4:8], "little"); return w, h, b[len(b) - w * h * 4:]
def body(shot):   # the scrolling part only: not the clock, the title bar or the tabs
    w, h, p = shot; return p[int(h * .20) * w * 4:int(h * .86) * w * 4]
def views(pkg=PKG):
    """The identity of every view on the screen, in order."""
    d = sh("dumpsys activity %s/%s" % (pkg, CLS)); i = d.find("View Hierarchy:")
    return re.findall(r"^\s+([\w.$]+)\{([0-9a-f]+) [^}]*\}", d[i:] if i >= 0 else "", re.M)
def texts():
    for _ in range(4):
        sh("uiautomator dump /sdcard/w.xml"); x = sh("cat /sdcard/w.xml")
        if "<hierarchy" in x: return x
        time.sleep(1)
    return ""
def seed():
    """Three days of one-minute readings, as on a phone that has run the app for a while."""
    now = int(time.time() * 1000); n = 4320; q = ["BEGIN;"]
    for i in range(n):
        ts = now - (n - i) * 60000; level = 30 + int(50 * abs((i % 1440) / 720 - 1)); plug = 1 if (i % 1440) > 720 else 0
        q.append("INSERT INTO samples(ts,elapsed,uptime,level,current_ma,voltage_mv,temp_c,plugged,status,screen,counter_uah) VALUES(%d,%d,%d,%d,%d,3900,31.5,%d,%d,%d,%d);"
                 % (ts, 10**9 + i * 60000, 10**9 + i * 40000, level, 900 if plug else -350, plug, 2 if plug else 3, (i // 30) % 2, level * 45000))
    q.append("COMMIT;"); (OUT / "seed.sql").write_text("\n".join(q)); adb("push", str(OUT / "seed.sql"), "/data/local/tmp/seed.sql"); (OUT / "seed.sql").unlink()
    print("seed:", sh("sqlite3 /data/data/%s/databases/battery.db < /data/local/tmp/seed.sql; sqlite3 /data/data/%s/databases/battery.db 'SELECT count(*) FROM samples;'" % (PKG, PKG)).strip())
def battery(level, plugged=True, temp=315): sh("dumpsys battery set level %d; dumpsys battery set temp %d; dumpsys battery set ac %d; dumpsys battery set usb 0; dumpsys battery set status %d" % (level, temp, plugged, 2 if plugged else 3))
def clear():
    """The emulator's own "isn't responding" boxes (its launcher, not this app) would catch every touch."""
    for _ in range(4):
        x = texts() if "Application Not Responding" in sh("dumpsys window windows") else ""
        m = re.search(r'text="(?:Close app|Wait)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x)
        if not m: return
        print("closed an Android message:", re.findall(r'text="([^"]*responding[^"]*)"', x), flush=True)
        a = [int(v) for v in m.groups()]; sh("input tap %d %d" % ((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)); time.sleep(2)
def covered(): return "Application Not Responding" in sh("dumpsys window windows")
def start(pkg=PKG): sh("am start -W -n %s/%s --activity-single-top" % (pkg, CLS)); time.sleep(6); clear()
def size(): m = re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1]; return int(m[0]), int(m[1])

def blocked():
    """How long the app's own work (not Android's drawing) held up the drawing thread, piece by piece, in milliseconds."""
    return [int(ms) for ms, what in re.findall(r"Slow dispatch took (\d+)ms main h=\S+ c=(\S+)", adb("logcat", "-d", "-s", "Looper")) if what.startswith(PKG)]
def watch():
    """Ask Android to log every piece of work of 4 ms or more on the app's drawing thread. Read when the app starts."""
    uid = (re.search(r"userId=(\d+)", sh("dumpsys package " + PKG)) or re.search(r"appId=(\d+)", sh("dumpsys package " + PKG)))[1]
    sh("setprop log.looper.%s.main.slow 4; am force-stop %s" % (uid, PKG)); time.sleep(2); start()

def one(tag, apk, fresh):
    r = {}
    if fresh: sh("pm uninstall " + PKG)
    assert "Success" in adb("install", "-r", "-g", apk, t=300), "install"
    battery(61); start()
    if fresh: sh("am force-stop " + PKG); time.sleep(2); seed()
    watch()
    W, H = size(); up = "input swipe %d %d %d %d 110" % (W // 2, int(H * .74), W // 2, int(H * .30)); down = "input swipe %d %d %d %d 110" % (W // 2, int(H * .30), W // 2, int(H * .74))
    png(tag + "-1-open")
    # 1. leave the page alone for 20 seconds: are its views the same ones?
    a = views(); time.sleep(20); b = views(); same = len(set(a) & set(b)); r["views"], r["kept"] = len(a), same
    # 2. new readings must appear
    battery(57, temp=402); time.sleep(9); x = texts(); r["level_changes"] = "57%" in x; r["temp_changes"] = "40.2" in x; png(tag + "-2-new-reading")
    c = views(); r["kept_after_change"] = len(set(b) & set(c))
    # 3. hold a finger on the page while the battery changes: nothing may move until it lifts
    battery(64); time.sleep(9)
    hold = threading.Thread(target=lambda: sh("input swipe %d %d %d %d 11000" % (W // 2, int(H * .40), W // 2, int(H * .40)))); hold.start(); time.sleep(1.5)
    p1 = body(raw()); battery(63, temp=377); time.sleep(7); p2 = body(raw()); r["still_under_finger"] = p1 == p2; hold.join(); time.sleep(5); p3 = body(raw()); r["catches_up_after"] = p3 != p1
    # 4. flick up and down for 40 seconds, with a new reading every 2 seconds, and ask Android how the frames went
    sh("dumpsys gfxinfo %s reset" % PKG); adb("logcat", "-c"); stop = time.time() + 40; k = 0; level = 63
    while time.time() < stop:
        for s in (up, up, up, down, down, down): sh(s); time.sleep(.45)
        k += 1; level = 63 - k % 5; battery(level, temp=330 + k % 9)
    g = sh("dumpsys gfxinfo %s framestats" % PKG); (OUT / (tag + "-gfxinfo.txt")).write_text(g)
    num = lambda pat: (re.search(pat, g) or [0, "0"])[1]
    r["frames"] = int(num(r"Total frames rendered: (\d+)")); r["janky"] = int(num(r"Janky frames: (\d+)")); r["slow_ui"] = int(num(r"Number Slow UI thread: (\d+)")); r["missed"] = int(num(r"Number Missed Vsync: (\d+)"))
    for p in (50, 90, 95, 99): r["p%d" % p] = int(num(r"%dth percentile: (\d+)ms" % p))
    r["skipped"] = sum(int(n) for n in re.findall(r"Choreographer: Skipped (\d+) frames", adb("logcat", "-d", "-s", "Choreographer")))
    b = blocked(); r["held_up"], r["held_up_total_ms"], r["held_up_worst_ms"] = len(b), sum(b), max(b or [0])
    # 5. unplug while scrolled down: the screen needs other parts, and the place on the page is kept
    for _ in range(4): sh(down); time.sleep(.6)
    time.sleep(3); png(tag + "-3-top"); sh(up); time.sleep(3); png(tag + "-4-down"); sh(up); time.sleep(3); png(tag + "-5-further")
    battery(60, plugged=False); time.sleep(10); png(tag + "-6-unplugged"); r["place_kept"] = "ON BATTERY" not in texts()   # the ring at the top is still out of sight
    for _ in range(6): sh(down); time.sleep(.6)
    time.sleep(4); x = texts(); png(tag + "-7-unplugged-top"); r["unplugged_shown"] = "ON BATTERY" in x and "Discharging" in x
    battery(60, plugged=True); time.sleep(9)
    r["covered"] = covered(); r["crash"] = PKG in adb("logcat", "-b", "crash", "-d"); r["alive"] = sh("pidof " + PKG).strip().isdigit()
    print(tag.upper(), json.dumps(r), flush=True); return r

def main():
    print(adb("root")); time.sleep(4); adb("wait-for-device"); adb("logcat", "-b", "crash", "-c"); sh("settings put system screen_off_timeout 1800000"); sh("svc power stayon true"); sh("settings put global hide_error_dialogs 1"); clear()
    old = one("old", OLD, True); new = one("new", NEW, False)
    (OUT / "smooth.json").write_text(json.dumps({"old": old, "new": new}, indent=1))
    note("nothing of Android's own covered the app", not old["covered"] and not new["covered"])
    note("the old version shows the fault (views thrown away)", old["kept"] < old["views"] * .6, "%d of %d views kept in 20 s" % (old["kept"], old["views"]))
    note("new: no view is rebuilt in 20 seconds", new["views"] > 60 and new["kept"] == new["views"], "%d of %d kept" % (new["kept"], new["views"]))
    note("new: new level and temperature appear", new["level_changes"] and new["temp_changes"], "%s %s" % (new["level_changes"], new["temp_changes"]))
    note("new: a new reading changes values, not views", new["kept_after_change"] == new["views"], "%d of %d kept" % (new["kept_after_change"], new["views"]))
    note("new: the page stays still under a finger", new["still_under_finger"], "old version: %s" % old["still_under_finger"])
    note("new: it catches up after the finger lifts", new["catches_up_after"])
    note("new: unplugging shows the other screen", new["unplugged_shown"], "old version: %s" % old["unplugged_shown"])
    note("new: unplugging keeps the place on the page", new["place_kept"], "old version: %s" % old["place_kept"])
    note("new: the app holds up the drawing far less while flicking", old["held_up"] >= 5 and new["held_up_total_ms"] <= old["held_up_total_ms"] * .25 and new["held_up_worst_ms"] <= old["held_up_worst_ms"] * .5,
         "%d times, %d ms in all, worst %d ms -> %d times, %d ms, worst %d ms" % (old["held_up"], old["held_up_total_ms"], old["held_up_worst_ms"], new["held_up"], new["held_up_total_ms"], new["held_up_worst_ms"]))
    note("new: frames are no slower (this emulator draws in software, so it cannot show more)", new["skipped"] <= old["skipped"] and new["p99"] <= old["p99"] * 1.15 + 2, "skipped %d -> %d, 99th percentile %d -> %d ms, slow UI %d/%d -> %d/%d" % (old["skipped"], new["skipped"], old["p99"], new["p99"], old["slow_ui"], old["frames"], new["slow_ui"], new["frames"]))
    note("new: no crash", new["alive"] and not new["crash"])
    if EDITION:
        t = PKG + ".smoothtest"; note("test edition installs beside it", "Success" in adb("install", "-g", EDITION, t=300)); start(t); v = views(t); time.sleep(12); w = views(t); png("edition")
        note("test edition opens and keeps its views", len(v) > 60 and v == w and PKG + ".smoothtest" not in adb("logcat", "-b", "crash", "-d"), "%d views" % len(v))
try: main()
except Exception as e: note("test run", False, repr(e))
sh("dumpsys battery reset")
(OUT / "smooth.md").write_text("| Check | Result | Detail |\n|---|---|---|\n" + "".join("| %s | %s | %s |\n" % r for r in results))
sys.exit(any(r[1] == "FAIL" for r in results))
