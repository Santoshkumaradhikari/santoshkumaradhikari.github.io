#!/usr/bin/env python3
"""Which stream does each directory page of a station use? Reads the pages listed in /radio/ (robots.txt obeyed, slowly) and prints
one line per page: RESULT <station> <directory> <stream> ... No audio is fetched and nothing is changed.
Not read: TuneIn, myTuner, Streema and Radio Garden (they do not publish stream addresses) and Hamro Patro's streams (not for other websites)."""
import concurrent.futures as cf, html, json, re, sys, os
sys.path.insert(0, os.path.dirname(__file__))
sys.argv = [sys.argv[0]]
from radio_check import Site, STREAM, NOTES, BOT
import requests
t = open('radio/index.html', encoding='utf-8').read()
P = json.JSONDecoder().raw_decode(t[t.index('{', t.index('const stationDirectoryPages = ')):])[0]
jobs = {k: [(i, u) for i, d in P.items() for u in ([d[k]] if isinstance(d.get(k), str) else d.get(k) or [])] for k in ('nepalradio', 'live', 'orb', 'radionet', 'zeno', 'rb', 'world')}
JUNK = re.compile(r'\.(?:js|css|png|jpe?g|svg|webp|ico|woff2?)(?:\?|$)|googletag|facebook|twitter|schema\.org|w3\.org|/wp-|liveonlineradio\.net|nepalradio\.com|onlineradiobox\.com|radio\.net|zeno\.fm/(?:radio|_next|api)|google|cloudflare|gstatic', re.I)
def out(i, k, us):
    us = [html.unescape(u).replace('\\/', '/').rstrip('\\') for u in us]; us = [u for u in dict.fromkeys(us) if not JUNK.search(u)][:6]
    print('RESULT', i, k, *us, flush=True)
def pages(k, base):
    s = Site(base)
    for i, u in jobs[k]:
        h = s.get(u).replace('\\/', '/').replace('\\u002F', '/')
        if k == 'orb': f = re.findall(r'<button[^>]*?\bstream="([^"]+)"', h)[:1]
        elif k == 'radionet': f = re.findall(r'"url":"(https?://[^"]+)","(?:contentFormat|status)', h) or re.findall(STREAM, h)
        else: f = re.findall(STREAM, h)
        out(i, k, f if h else ['(no page)'])
def browser():
    ids = {}
    for k in ('rb', 'world'):
        for i, u in jobs[k]:
            m = re.search(r'[0-9a-f]{8}-[0-9a-f-]{27}', u)
            if m: ids.setdefault(m[0], []).append((i, k))
    for host in ('de1', 'de2', 'at1', 'fi1'):
        try:
            got = requests.post(f'https://{host}.api.radio-browser.info/json/stations/byuuid', data={'uuids': ','.join(ids)}, headers={'User-Agent': BOT}, timeout=40).json(); break
        except Exception as e: print(host, type(e).__name__); got = []
    for o in got:
        for i, k in ids.get(o['stationuuid'], []): out(i, k, [o.get('url_resolved') or '', o.get('url') or ''])
def hamro():
    s = Site('https://www.hamropatro.com')
    for p in ('/en/radio', '/radio'):
        h = s.get(p); links = dict(re.findall(r'href="(?:https://www\.hamropatro\.com)?(/(?:en/)?radio/[^"#?]+)"[^>]*>(?:\s*<[^>]+>)*\s*([^<]{2,80})', h)); print('HAMRO', p, len(h), len(links))
        for l, n in links.items(): print('HPAGE', l, '|', html.unescape(n).strip())
def frames():
    for u in ('https://www.hamropatro.com/en/radio', 'https://www.hamropatro.com/en/radio/Radio-Kantipur', 'https://onlineradiobox.com/np/kantipur/', 'https://liveonlineradio.net/kantipur-fm-96-1', 'https://nepalradio.com/306-radio-kantipur.html', 'https://streema.com/radios/Kantipur_FM', 'https://tunein.com/embed/player/s8654/', 'https://mytuner-radio.com/radio/radio-kantipur-439311/', 'https://radio.garden/listen/radiokantipur/FHWVL6JU'):
        try:
            r = requests.get(u, headers={'User-Agent': BOT}, timeout=20); c = r.headers.get('content-security-policy', '')
            print('FRAME', u, r.status_code, 'X-Frame-Options:', r.headers.get('x-frame-options', '-'), '| ancestors:', (re.findall(r'frame-ancestors[^;]*', c) or ['-'])[0], flush=True)
        except Exception as e: print('FRAME', u, type(e).__name__)
with cf.ThreadPoolExecutor(8) as p:
    f = [p.submit(pages, k, b) for k, b in (('nepalradio', 'https://nepalradio.com'), ('live', 'https://liveonlineradio.net'), ('orb', 'https://onlineradiobox.com'), ('radionet', 'https://www.radio.net'), ('zeno', 'https://zeno.fm'))] + [p.submit(x) for x in (browser, hamro, frames)]
    for x in f:
        try: x.result()
        except Exception as e: print('FAILED', type(e).__name__, e)
print(dict(NOTES))
