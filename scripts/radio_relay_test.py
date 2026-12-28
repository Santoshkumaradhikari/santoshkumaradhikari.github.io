#!/usr/bin/env python3
"""Listens to every station through the relay. Usage: radio_relay_test.py <relay address> [minutes to keep three stations playing]"""
import concurrent.futures as cf, json, pathlib, re, subprocess, sys, time
BASE = sys.argv[1].rstrip('/'); LONG = int(sys.argv[2]) if len(sys.argv) > 2 else 0
def code(p, *h): return subprocess.run(['curl', '-s', '-m', '20', '-o', '/dev/null', '-w', '%{http_code}', *h, BASE + p], capture_output=True, text=True).stdout
st = json.load(open(pathlib.Path(__file__).parent.parent / 'radio/http-streams.json')); first = next(iter(st)); bad = 0
for name, got, want in [('unknown station', code('/nobody/0'), '404'), ('built-in name', code('/constructor/0'), '404'), ('other website', code('/' + first + '/0', '-H', 'Origin: https://evil.example'), '403')]:
    print(name, got, want); bad += got != want
heard = missing = 0
def listen(x):
    i, n = x; c = code(f'/{i}/{n}', '-H', 'Referer: https://santoshkumaradhikari.com.np/', '--max-time', '12')   # 200 sound, 502 the station is silent, 404 the relay does not know it
    r = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-headers', 'Referer: https://santoshkumaradhikari.com.np/\r\n', '-rw_timeout', '20000000', '-i', f'{BASE}/{i}/{n}', '-t', '6', '-af', 'volumedetect', '-f', 'null', '-'], capture_output=True, text=True, errors='replace', timeout=90)
    v = re.search(r'mean_volume: (\S+)', r.stderr); return i, n, c, v and v[1], bool(v) and float(v[1]) > -55
with cf.ThreadPoolExecutor(6) as p:
    for i, n, c, v, ok in p.map(listen, [(i, n) for i, l in st.items() for n in range(len(l))]):
        heard += ok; missing += c == '404'; print('PLAYS' if ok else 'no   ', i, n, v or '', 'answer', c, flush=True)
print('heard', heard, '| not known to the relay', missing)
def hold(i):
    t = time.time(); r = subprocess.run(['curl', '-s', '-m', str(LONG * 60), '-H', 'Referer: https://santoshkumaradhikari.com.np/', '-o', '/dev/null', '-w', '%{size_download}', f'{BASE}/{i}/0'], capture_output=True, text=True)
    return i, round(time.time() - t), int(r.stdout)
if LONG:
    with cf.ThreadPoolExecutor(3) as p:
        for i, s, n in p.map(hold, ['hp-kalika-f-m-95-2', 'hp-radio-sangeet-92-4', 'radio-taplejung-94']):
            print('kept playing' if s >= LONG * 60 - 5 else 'cut off', i, s, 'seconds', n // 1024, 'KB', flush=True)
sys.exit(1 if bad or missing or heard < 5 else 0)   # many stations are off air at night in Nepal
