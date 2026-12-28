"""Work branch only: listen to about 12 seconds of each candidate; also read a few overseas stations' own pages for their player address."""
import sys, os, re, json, time, collections, threading, subprocess, concurrent.futures as cf, urllib.parse as up
sys.path.insert(0, 'scripts'); sys.argv = [sys.argv[0]]
from radio_check import listen, identity, Site, STREAM
T = json.load(open('scripts/hunt_test.json')); gate = collections.defaultdict(lambda: threading.Semaphore(6))
def hls(u):
    e = subprocess.run(['ffmpeg', '-hide_banner', '-nostdin', '-headers', 'Referer: https://santoshkumaradhikari.com.np/\r\nOrigin: https://santoshkumaradhikari.com.np\r\n', '-t', '10', '-i', u, '-map', '0:a:0', '-af', 'volumedetect', '-f', 'null', '-'], capture_output=True, text=True, timeout=60, errors='replace').stderr
    m = re.search(r'mean_volume:\s*(-?[\d.]+)', e); return dict(url=u, ok=bool(m) and float(m[1]) > -55, why='' if m else e.strip().splitlines()[-1][:80], icy='', kbps=int((re.findall(r'(\d+) kb/s', e) or [0])[0]), type='hls', db=m and float(m[1]))
def run(x):
    i, u, n, f = x
    try:
        with gate[up.urlsplit(u).hostname]:
            if '.m3u8' in u: r = hls(u)
            else:
                r = listen(u, plain=True)
                if not r['ok'] and r['why'] in ('timeout', 'ConnectionError', 'too little audio'): time.sleep(3); r = listen(u, plain=True)
    except Exception as e: r = dict(url=u, ok=False, why=type(e).__name__, icy='')
    r.update(id=i, identity=identity(dict(n=n, f=f), r.get('icy') or '')); print('TEST ' + json.dumps(r, ensure_ascii=False), flush=True)
with cf.ThreadPoolExecutor(24) as p: list(p.map(run, T))
for u in ('https://www.hknepaliradio.com/', 'http://www.hknepaliradio.com/', 'https://onlineradiobox.com/hk/hknepali/', 'https://liveonlineradio.net/hk-nepali-radio', 'https://livefms.com/hk-nepali-radio/', 'https://namasteradio.ca/', 'https://liveonlineradio.net/everest-radio', 'https://streema.com/radios/HK_Nepali_Radio', 'https://nepalisancharnetwork.com/', 'https://liveonlineradio.net/magar-radio', 'https://liveonlineradio.net/newa-fm', 'https://www.mohnepal.org/', 'https://mohnepal.org/', 'https://liveonlineradio.net/chomolungma-fm-98-6', 'https://radiotufan.com/', 'https://www.tamangradio.com/'):
    try:
        s = Site('/'.join(u.split('/')[:3])); t = s.get(u).replace('\\/', '/'); l = [x for x in dict.fromkeys(re.findall(r'stream="([^"]+)"', t) + re.findall(r'<(?:source|audio)[^>]+src="([^"]+)"', t) + re.findall(STREAM, t)) if not re.search(r'\.(js|css|png|jpg|svg)|google|facebook|wp-|schema', x)]; print('PAGE', u, len(t), l[:6], flush=True)
    except Exception as e: print('PAGE', u, type(e).__name__)
h = Site('https://hamro.com')
for g in 'aarohi-tv virtual-sansar hongkong-khabar rautahat-today k-chha-khabar radio-tamor-online siddhartha-fm-988-mhz radio-hina radio-uttari khabar-sabaiko-radio tribeni-nepal public-online-radio etertainment-khabarn radio-tufan radio-makalu-1021-mhz radio-janakpur-97-mhz star-fm-952-mhz sirish-fm-928-mhz birat-fm kanchanjangha-online'.split():
    t = h.get('/radio/' + g).replace('\\/', '/'); l = [x for x in dict.fromkeys(re.findall(r'<(?:source|audio)[^>]+src="([^"]+)"', t) + re.findall(STREAM, t)) if not re.search(r'\.(js|css|png|jpg|svg)|google|facebook|wp-|schema', x)]; print('HAMRO', g, len(t), l[:4], flush=True)
