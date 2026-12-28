#!/usr/bin/env python3
"""Find and really test station streams for /radio/. Writes a JSON report; changes nothing on the website.

Finds: radio-browser, OnlineRadioBox, Live Online Radio, Ratopati, NepalRadio.com and this repository's older list.
Tests: opens the HTTPS stream as this website would, keeps about 12 seconds in memory/temp only, decodes it with
ffmpeg, needs real sound, and compares the name the server announces. Relays run by other radio apps are never used.
"""
import collections, concurrent.futures as cf, difflib, html, ipaddress, json, re, socket, subprocess, sys, tempfile, threading, time
import urllib.parse as up, urllib.robotparser
import requests

SITE = 'https://santoshkumaradhikari.com.np'
UA = 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36'
BOT = 'NepalRadioDirectoryCheck/1.0 (+https://santoshkumaradhikari.com.np/radio/)'
BLOCK = ('hamropatro', 'radio.garden', 'nepalipatro', 'onlineradiobox', 'tunein', 'streamtheworld', 'liveonlineradio', 'ratopati.com', 'mytuner', 'streema')
GENERIC = re.compile(r'^(no name|unnamed.*|online ?radio|test|auto ?dj.*|my station.*|this is my.*|radioboss.*|websoft.*|stream|live|default.*|.*powered by.*|my radio.*|unspecified.*|sc_?trans.*|shoutcast.*|icecast.*|radio)?$', re.I)

def key(n):
    n = html.unescape(n or '').lower()
    n = re.sub(r'\d+(?:\.\d+)?\s*(?:mhz)?', ' ', n)
    n = re.sub(r'\bf\.\s*m\b\.?', ' ', n)
    n = re.sub(r'\b(radio|fm|network|online|live|mhz|pvt|ltd|nepal official)\b', ' ', n)
    n = re.sub(r'[^a-z]', '', n)
    for a, b in (('chh', 'ch'), ('aa', 'a'), ('ee', 'i'), ('oo', 'u'), ('sh', 's'), ('bh', 'b'), ('v', 'b'), ('w', 'b'), ('ph', 'f'), ('th', 't'), ('dh', 'd'), ('kh', 'k'), ('gh', 'g'), ('jh', 'j'), ('y', 'i')):
        n = n.replace(a, b)
    return n
def freq(t):
    m = re.search(r'\b(8[7-9]|9\d|10[0-8])(?:\.(\d))?\b', t or ''); return float(m.group(0)) if m else None

ROWS = json.load(open('radio/station-links.json', encoding='utf-8'))
BYKEY = collections.defaultdict(list)
for r in ROWS: BYKEY[key(r['n'])].append(r)
HAVE = {u[1]: r['id'] for r in ROWS for u in r['s']}
SERVER = collections.defaultdict(set)              # host:port -> stations already on it (one port = one broadcaster on these hosts)
for u, i in HAVE.items():
    p = up.urlsplit(u)
    if p.port: SERVER[p.netloc].add(i)
MISSED = {}   # directory entries that matched no station, for a person to look at
HTTP = collections.defaultdict(set)   # stations whose stream was listed with http://
CAND = collections.defaultdict(dict); LOCK = threading.Lock(); NOTES = collections.Counter()

def match(name, f):
    """One station only: same name, and no contradiction in frequency."""
    k = key(name)
    if len(k) < 3: return None
    f = f or freq(name); m = BYKEY.get(k, [])
    if f: 
        same = [r for r in m if r.get('f') and abs(float(r['f']) - f) < .06]
        if len(same) == 1: return same[0]
        if not same and len(m) == 1 and not m[0].get('f'): return m[0]
        if not m:                                   # small spelling difference, same frequency
            near = [r for r in ROWS if r.get('f') and abs(float(r['f']) - f) < .06 and difflib.SequenceMatcher(None, key(r['n']), k).ratio() > .86]
            if len(near) == 1: return near[0]
        return None
    return m[0] if len(m) == 1 else None

def add(r, u, src, name=''):
    if not isinstance(u, str): return
    u = html.unescape(u.strip())
    if not r:
        if name and not any(b in u for b in BLOCK) and len(MISSED) < 2500: MISSED[src + '|' + name] = u
        return
    if u.startswith('http://') and not any(b in u for b in BLOCK): HTTP[r['id']].add(u)
    if u.startswith('http://'): u = 'https://' + u[7:]
    u = re.sub(r'^https://([^/]+):80/', r'https://\1/', u)
    try: p = up.urlsplit(u); host = (p.hostname or '').lower(); p.port
    except ValueError: return
    if p.scheme != 'https' or not host or p.username or any(b in host for b in BLOCK) or re.search(r'\s|["<>]', u) or u in HAVE: return
    if host.endswith('radioboss.fm') and not p.path.strip('/'): return
    with LOCK: CAND[u].setdefault(r['id'], src)

class Site:
    """Polite reader: obeys robots.txt, one request at a time, short pause."""
    def __init__(s, base, pause=.35):
        s.base, s.pause, s.http = base, pause, requests.Session(); s.http.headers['User-Agent'] = BOT; s.n = 0
        s.rp = urllib.robotparser.RobotFileParser()
        try:
            t = s.http.get(base + '/robots.txt', timeout=12); s.rp.parse(t.text.splitlines() if t.status_code == 200 else [])
        except Exception: s.rp.parse([])
    def get(s, path):
        u = up.urljoin(s.base, path)
        if not s.rp.can_fetch(BOT, u): NOTES['robots ' + s.base] += 1; return ''
        time.sleep(s.pause); s.n += 1
        try:
            r = s.http.get(u, timeout=15); return r.text if r.status_code == 200 else ''
        except Exception: return ''

STREAM = r'https?://[^\s"\'<>\\]+?(?::\d{2,5}(?:/[^\s"\'<>\\]*)?|/(?:[^\s"\'<>\\]*?)(?:stream|live|listen|\.mp3|\.aac|;|\.m3u8)[^\s"\'<>\\]*)'
def from_browser():
    for host in ('de1', 'de2', 'at1', 'fi1'):
        try:
            for path in ('bycountrycodeexact/NP', 'bylanguage/nepali'):
                for o in requests.get(f'https://{host}.api.radio-browser.info/json/stations/{path}', headers={'User-Agent': BOT}, timeout=25).json():
                    r = match(o['name'], None); NOTES['radio-browser listed'] += 1
                    for u in {o.get('url'), o.get('url_resolved')}: add(r, u, 'Radio Browser', o['name'])
            return
        except Exception as e: NOTES['radio-browser ' + type(e).__name__] += 1
def from_orb():
    s = Site('https://onlineradiobox.com')
    for page in range(0, 40):
        t = s.get(f'/np/?cs=&p={page}' if page else '/np/')
        found = re.findall(r'<button[^>]*?\bstream="([^"]+)"[^>]*?\bradioName="([^"]+)"', t) + [(b, a) for a, b in re.findall(r'\bradioName="([^"]+)"[^>]*?\bstream="([^"]+)"', t)]
        if not found: break
        for u, n in found: NOTES['orb listed'] += 1; add(match(n, None), u, 'OnlineRadioBox', n)
def from_live():
    s = Site('https://liveonlineradio.net'); seen = set()
    for page in range(1, 40):
        t = s.get('/category/nepali' + (f'/page/{page}' if page > 1 else ''))
        links = set(re.findall(r'href="(https://liveonlineradio\.net/[a-z0-9-]+)/?"', t)) - seen
        if not links: break
        seen |= links
    for l in sorted(seen)[:420]:
        slug = l.rsplit('/', 1)[1]; name = re.sub(r'-(\d+)-(\d)$', r' \1.\2', slug).replace('-', ' ')
        r = match(name, None)
        NOTES['liveonlineradio matched' if r else 'liveonlineradio unmatched'] += 1
        for u in set(re.findall(STREAM, s.get(l).replace('\\/', '/'))): add(r, u, 'Live Online Radio', name)
def from_ratopati():
    s = Site('https://www.ratopati.com'); t = s.get('/radio'); slugs = set(re.findall(r'/radio/([a-z0-9-]+)["\'?]', t))
    for page in range(2, 40):
        more = set(re.findall(r'/radio/([a-z0-9-]+)["\'?]', s.get(f'/radio?page={page}'))) - slugs
        if not more: break
        slugs |= more
    slugs |= set("c-fm mithilanchal-fm dhadkan-fm radio-swagatam radio-salhesh radio-simara dhukdhuki-fm radio-narayani radio-bandhan radio-patal-ganga radio-sonamai bindash-fm radio-dhalkebar radio-janakpur radio-birgunj radio-jay-madhesh radio-today radio-jaleshwarnath radio-ekata".split())
    NOTES['ratopati slugs'] = len(slugs)
    for slug in sorted(slugs)[:700]:
        t = s.get('/radio/' + slug); m = re.search(r'<title>\s*(?:Listen to\s+)?(.*?)(?:\s*-\s*(\d+(?:\.\d+)?)\s*MHz|\s*[-|])', t, re.I | re.S)
        if not m: continue
        r = match(m.group(1), float(m.group(2)) if m.group(2) else None)
        for u in set(re.findall(r'<(?:source|audio)\b[^>]*?src=["\']([^"\']+)', t, re.I)): add(r, u, 'Ratopati page', m.group(1) + ' ' + (m.group(2) or ''))
def from_nepalradio():
    s = Site('https://nepalradio.com'); seen = set()
    for page in ['/'] + [f'/page/{i}' for i in range(2, 40)]:
        t = s.get(page); links = set(re.findall(r'href="(?:https://nepalradio\.com)?/?(\d+-[a-z0-9-]+\.html)"', t)) - seen
        if not links and page != '/': break
        seen |= links
    for l in sorted(seen)[:500]:
        name = l.split('-', 1)[1][:-5].replace('-', ' '); r = match(name, None); NOTES['nepalradio pages'] += 1
        if True:
            for u in set(re.findall(STREAM, s.get('/' + l).replace('\\/', '/'))): add(r, u, 'NepalRadio.com', name)
def from_archive():
    for o in json.load(open('stream/repo/data/nepal-radio.json', encoding='utf-8')):
        r = match(o['n'], float(o['f']) if o.get('f') else None)
        for u in o.get('l', []): add(r, u, 'Older list')
    ids = {r['id']: r for r in ROWS}; ids.update({r['id'].removeprefix('hp-'): r for r in ROWS if r['id'].removeprefix('hp-') not in ids})
    for o in json.load(open('radio/streams.json', encoding='utf-8'))['dropped']: add(ids.get(o['station']), o['url'], 'Older list')

def public(host): return all(ipaddress.ip_address(a[4][0]).is_global for a in socket.getaddrinfo(host, None))
def variants(u):
    p = up.urlsplit(u); out = [u]
    if p.port and re.search(r'(live\.itech\.host|softnep\.net)$', p.hostname or ''):
        for path in ('/stream', '/live', '/;'): out.append(f'https://{p.netloc}{path}')
    if 'zeno.fm' in p.hostname and re.fullmatch(r'/[a-z0-9]{10,}/?', p.path) is None and p.path.endswith('/source'): out.append(u[:-7])
    return list(dict.fromkeys(out))
def listen(u, seconds=12, plain=False):
    """Returns a dict; ok only when decoded audio has sound."""
    res = dict(url=u, ok=False, why='', icy='', kbps=0, type='', db=None); cur = u
    try:
        for _ in range(6):
            p = up.urlsplit(cur)
            if p.scheme != 'https' and not (plain and p.scheme == 'http'): res['why'] = 'redirects to HTTP'; return res
            if any(b in p.hostname for b in BLOCK): res['why'] = 'relay of another app'; return res
            if not public(p.hostname): res['why'] = 'address'; return res
            r = requests.get(cur, headers={'User-Agent': UA, 'Referer': SITE + '/', 'Origin': SITE, 'Accept': '*/*'}, timeout=(8, 10), stream=True, allow_redirects=False)
            if r.status_code in (301, 302, 303, 307, 308): cur = up.urljoin(cur, r.headers.get('Location', '')); r.close(); continue
            break
        res['type'] = r.headers.get('Content-Type', '').split(';')[0].lower()
        icy = r.headers.get('icy-name', '')
        try: icy = icy.encode('latin-1').decode('utf-8')
        except Exception: pass
        res['icy'] = icy.strip()[:90]; res['kbps'] = int((re.findall(r'\d+', r.headers.get('icy-br', '')) or [0])[0])
        if r.status_code != 200: res['why'] = f'HTTP {r.status_code}'; r.close(); return res
        if r.headers.get('Content-Length') and int(r.headers['Content-Length']) < 40_000_000 and 'mpegurl' not in res['type']: res['why'] = 'a fixed file, not live'; r.close(); return res
        if 'mpegurl' in res['type'] or cur.split('?')[0].endswith(('.m3u8', '.m3u', '.pls')) or 'html' in res['type']: res['why'] = 'not a direct stream'; r.close(); return res
        data = b''; t0 = time.time()
        for c in r.iter_content(8192):
            data += c
            if time.time() - t0 > seconds or len(data) > 700_000: break
        r.close()
        if len(data) < 24_000: res['why'] = 'too little audio'; return res
        with tempfile.NamedTemporaryFile() as f:
            f.write(data); f.flush()
            e = subprocess.run(['ffmpeg', '-hide_banner', '-nostdin', '-i', f.name, '-map', '0:a:0', '-af', 'volumedetect', '-f', 'null', '-'], capture_output=True, text=True, timeout=40).stderr
        m = re.search(r'mean_volume:\s*(-?[\d.]+|-inf) dB', e); d = re.findall(r'time=(\d+):(\d+):([\d.]+)', e)
        secs = (int(d[-1][0]) * 3600 + int(d[-1][1]) * 60 + float(d[-1][2])) if d else 0
        res['codec'] = (re.findall(r'Audio: (\w+)', e) or [''])[0]
        if not m or secs < 2: res['why'] = 'does not decode'; return res
        res['db'] = -99.0 if m.group(1) == '-inf' else float(m.group(1)); res['secs'] = round(secs, 1)
        if res['db'] < -55: res['why'] = 'silent'; return res
        res['ok'] = True
    except requests.exceptions.SSLError: res['why'] = 'bad certificate'
    except (requests.exceptions.Timeout, subprocess.TimeoutExpired, socket.timeout): res['why'] = 'timeout'
    except Exception as x: res['why'] = type(x).__name__
    return res

def identity(r, icy):
    """same / unknown / other, from the name the server announces."""
    t = re.sub(r'(::|\||II)?\s*powered by.*$|\[.*?\]', '', icy, flags=re.I).strip(' :-')
    f = freq(t)
    if f and r.get('f') and abs(f - float(r['f'])) > .11 and re.search(r'mhz|\.\d', t, re.I): return 'other'
    if GENERIC.match(t) or re.fullmatch(r'https?://\S+|[\d.\s]*(mhz)?', t, re.I): return 'unknown'
    a, b = key(t), key(r['n'])
    if len(a) < 3: return 'unknown'
    if a == b or difflib.SequenceMatcher(None, a, b).ratio() >= .74 or (len(b) >= 4 and b in a) or (len(a) >= 5 and a in b): return 'same'
    return 'other'

def review(out):
    """Only test the links a person picked by hand (scripts/radio_review.json)."""
    import os
    byid = {r['id']: r for r in ROWS}; todo = json.load(open(os.path.join(os.path.dirname(__file__), 'radio_review.json')))
    gate = collections.defaultdict(lambda: threading.Semaphore(6))
    def run(x):
        with gate[up.urlsplit(x[1]).hostname]:
            r = listen(x[1], plain=True)
            if not r['ok']: time.sleep(3); r = listen(x[1], plain=True)
        r.update(id=x[0], identity=identity(byid[x[0]], r['icy']) if x[0] in byid else 'unknown'); return r
    with cf.ThreadPoolExecutor(20) as p: rows = list(p.map(run, todo))
    json.dump(dict(checked=time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()), rows=rows), open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
    print('working', sum(r['ok'] for r in rows), 'of', len(rows))

def main(out):
    jobs = [from_archive, from_browser, from_orb, from_live, from_ratopati, from_nepalradio]
    with cf.ThreadPoolExecutor(6) as p:
        for j, f in [(j, p.submit(j)) for j in jobs]:
            try: f.result()
            except Exception as e: NOTES[f'{j.__name__} {type(e).__name__}: {e}'[:120]] += 1
    byid = {r['id']: r for r in ROWS}; todo = {}
    for u, owners in CAND.items():
        if len(owners) != 1: NOTES['one address, several stations'] += 1; continue
        i, src = next(iter(owners.items()))
        for v in variants(u):
            if v in HAVE or v in todo: continue
            on = SERVER.get(up.urlsplit(v).netloc, set()) if re.search(r'itech\.host|softnep\.net', v) else set()
            if on and i not in on: NOTES['port belongs to another station'] += 1; continue
            todo[v] = (i, src)
    print('candidates', len(todo), 'existing', len(HAVE), dict(NOTES), flush=True)
    gate = collections.defaultdict(lambda: threading.Semaphore(4))
    def run(u):
        with gate[up.urlsplit(u).hostname]:
            r = listen(u)
            if not r['ok'] and r['why'] in ('timeout', 'ConnectionError', 'too little audio'): time.sleep(3); r = listen(u)
            return r
    with cf.ThreadPoolExecutor(32) as p: res = {r['url']: r for r in p.map(run, list(todo) + list(HAVE))}
    new = []
    for u, (i, src) in todo.items():
        r = res[u]; r.update(id=i, source=src, identity=identity(byid[i], r['icy'])); new.append(r)
    old = []
    for u, i in HAVE.items():
        r = res[u]; r.update(id=i, identity=identity(byid[i], r['icy'])); old.append(r)
    none = {r['id'] for r in ROWS if not r['s']} - {r['id'] for r in new if r['ok']}
    plain = [(i, u) for i in none for u in sorted(HTTP[i])[:4]]
    def run2(x):
        with gate[up.urlsplit(x[1]).hostname]: r = listen(x[1], plain=True)
        r.update(id=x[0], identity=identity(byid[x[0]], r['icy'])); return r
    with cf.ThreadPoolExecutor(24) as p: insecure = list(p.map(run2, plain))
    print('stations that only work without HTTPS', len({r['id'] for r in insecure if r['ok']}))
    json.dump(dict(missed=MISSED, insecure=insecure, checked=time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime()), notes=NOTES, new=new, old=old), open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
    good = [r for r in new if r['ok'] and r['identity'] != 'other']
    print('new working', len(good), 'for', len({r['id'] for r in good}), 'stations;', len({r['id'] for r in good if not byid[r['id']]['s']}), 'had none; existing working', sum(r['ok'] for r in old), 'of', len(old), 'stations with a working link', len({r['id'] for r in old + good if r['ok']}))
if __name__ == '__main__': (review if '--review' in sys.argv else main)(sys.argv[1])
