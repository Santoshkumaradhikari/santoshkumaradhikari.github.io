"""Shared by the app tests: random taps, and the real reason when an app or Android stops responding."""
import re, subprocess, time

def adb(*a, t=120):
    try: r = subprocess.run(["adb", *a], capture_output=True, text=True, errors="replace", timeout=t); return r.stdout + r.stderr
    except subprocess.TimeoutExpired: return "ADB TIMEOUT"
def sh(c, t=120): return adb("shell", c, t=t)

def settle(keep_play_services=False):
    """Google Play Services updates itself after the first start and Android then closes every app that uses its fonts."""
    adb("root"); time.sleep(4); adb("wait-for-device")
    if not keep_play_services: print(sh("pm disable-user --user 0 com.google.android.gms; pm disable-user --user 0 com.android.vending").strip(), flush=True)
    for _ in range(30):
        if float((sh("cat /proc/loadavg").split() or ["99"])[0]) < 4: break
        time.sleep(5)
    print("load before the test:", sh("cat /proc/loadavg").strip(), flush=True)

def stack(pkg):
    """The main thread's place in the newest report for this app."""
    f = sh("ls -t /data/anr 2>/dev/null").split()
    for n in f[:3]:
        x = sh("cat /data/anr/" + n)
        i = x.find("Cmd line: " + pkg)
        if i >= 0:
            m = re.search(r'"main" prio.*?\n\n', x[i:], re.S); return m[0] if m else ""
    return ""

def taps(pkg, start, note, seeds=(11, 23, 47)):
    """A crash of the app always fails. If the app is slow to answer, its own code on the main thread fails it;
    otherwise (waiting for the emulator's software graphics) the same taps are run once more and must finish."""
    for seed in seeds:
        name = "1,500 random taps, run %d" % seed
        for turn in (1, 2):
            start(); sh("rm -f /data/anr/*")
            o = sh("monkey -p %s -s %d --throttle 100 --pct-syskeys 0 --pct-appswitch 4 -v 1500 > /data/local/tmp/taps.txt 2>&1; tail -c 60000 /data/local/tmp/taps.txt" % (pkg, seed), t=600)
            if o == "ADB TIMEOUT":
                sh("pkill -f com.android.commands.monkey"); o = sh("tail -c 60000 /data/local/tmp/taps.txt")
                print("SLOW", name, "not finished in 10 minutes:", *[l for l in o.splitlines() if "Sending event" in l][-1:], sh("cat /proc/loadavg").strip(), flush=True)
            if "Events injected: 1500" in o: note(name, True, "" if turn == 1 else "on the second try"); break
            why = [l.strip()[:300] for l in sh("head -c 60000 /data/local/tmp/taps.txt").splitlines() + o.splitlines() if re.search(r"^// (NOT RESPONDING|CRASH|Short Msg|Long Msg)|^ANR in|^Reason|^Load|\\*\\*", l.strip())]
            s = stack(pkg); own = [l for l in s.splitlines() if "at " + pkg in l]
            print("STOPPED", name, *why[:14], "main thread:", *s.splitlines()[:28], sep="\n  ", flush=True)
            if turn == 2 or own or "// CRASH: " + pkg in o: note(name, False, "its own code was busy" if own else ""); break
            time.sleep(20)
    if adb("get-state").strip() != "device": raise RuntimeError("the emulator itself disconnected, so nothing can be concluded")
    c = adb("logcat", "-b", "crash", "-d"); note("no crash", pkg not in c, c[-4000:] if pkg in c else "")
