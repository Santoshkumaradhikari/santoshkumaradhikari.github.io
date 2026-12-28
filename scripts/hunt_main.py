"""Work branch only: collect names and stream addresses of Nepali-language and Nepali-culture stations. Pages are read politely (robots.txt, pauses). No audio."""
import sys, os, re, json, html, time, urllib.parse as up, concurrent.futures as cf
sys.path.insert(0, 'scripts'); sys.argv = [sys.argv[0]]
from radio_check import Site, STREAM, BOT, NOTES
import requests
def out(src, name, url, **k): print('HUNT ' + json.dumps(dict(src=src, n=html.unescape(name or '').strip()[:90], u=html.unescape(url or ''), **k), ensure_ascii=False), flush=True)
WORDS = re.compile(r'nepal|gurkha|gorkha|kirat|himal|sherpa|tamang|newa|tharu|limbu|yakthung|gurung|magar|madhes|mithil|maithil|bhojpur|rajbans|darjeel|sikkim|kathmandu|pokhara|lumbini|janakpur|birgunj|dohori|malashree|malshree|deusi|dashain|tihar|chhath|teej|bhutan|sanchar|awaj|aawaj|awaaz|patro|sagarmatha|everest|sangeet|bhajan|hamro|mero|hamar|loktantra|radio [a-z]+pur\b', re.I)
def zeno():
    s = Site('https://zeno.fm', .25); seen = {}; q = []
    for p in ['/radio/countries/nepal/', '/radio/countries/bhutan/'] + [f'/radio/languages/{l}/' for l in ('nepali', 'newari', 'nepal-bhasa', 'maithili', 'bhojpuri', 'dzongkha', 'tamang', 'limbu')] + [f'/radio/{a}/{b}/?page={i}' for a, b in (('countries', 'nepal'), ('languages', 'nepali')) for i in range(2, 9)] + ['/radio/countries/', '/radio/languages/']:
        t = s.get(p); l = [x for x in re.findall(r'href="/radio/([A-Za-z0-9_-]+)/?"', t) if x not in ('genres', 'countries', 'languages', 'bible')]; print('ZLIST', p, len(t), len(l), re.findall(r'href="(/radio/(?:languages|countries)/(?:nep|new|mai|bho|bhu|dzo|tam|lim)[^"]*)"', t)[:9]); q += l
    q += 'kirat-awaj nepaliold-radio radio-fulariya sangeetbahar birgunj-eu-fm radio-upt nepali-online-radio music-on-heart TnvOnlineRadio everest-radio nepali-radioo nepali-radio1m454xvb9e9uv adionp radio-nepal nepali-radio-network Nepaliradionetwork sabaiko-radio kachuli-radio radio-nsanchar hammar-online-redu radionextnepal Bishwasfm SwadeshFM radio-jay-madhes-93-5-mhz'.split()
    q = list(dict.fromkeys(q)); print('zeno seeds', len(q))
    while q and len(seen) < 700:
        g = q.pop(0)
        if g in seen: continue
        t = s.get(f'/radio/{g}/'); seen[g] = 1
        m = re.search(r'https:\\u002F\\u002Fstream\.zeno\.fm\\u002F([a-z0-9]{8,})', t)
        name = (re.search(r'<title>(?:Listen to )?(.*?)(?: \||</title>)', t) or [0, g])[1]
        desc = html.unescape((re.search(r'<meta name="description" content="([^"]*)"', t) or [0, ''])[1])
        h1 = t.find('<h1'); body = re.sub(r'<[^>]+>', ' ', t[h1:h1 + 2500]) if h1 > 0 else ''; body = re.sub(r'\s+', ' ', body)[:330]
        good = bool(re.search(r'\bNepal|\bBhutan\b|Nepali|Maithili|Bhojpuri|Newari', body) or WORDS.search(name + ' ' + g))
        if good:
            out('zeno', name, 'https://stream.zeno.fm/' + m[1] if m else '', slug=g, d=body[:300])
            for r in re.findall(r'href="/radio/([A-Za-z0-9_-]+)/?"', t):
                if r not in seen and r not in q and r not in ('genres', 'countries', 'languages', 'bible'): q.append(r)
    print('zeno read', len(seen), 'left', len(q))
def radionp():
    s = Site('https://radionp.com'); t = s.get('/'); l = list(dict.fromkeys(re.findall(r'href="(?:https://radionp\.com)?/([a-z0-9-]+)/"', t))); print('radionp', len(l), l[:8]); api = Site('https://api.instant.audio', .3)
    for g in l[:260]:
        p = s.get(f'/{g}/'); n = re.search(r'<h1[^>]*>(.*?)</h1>', p, re.S); k = (re.search(r'data-station-name="([^"]+)"', p) or [0, g])[1]
        if 'data-station-id' not in p: continue
        j = api.get(f'/data/streams/128/{k}'); us = re.findall(r'https?:[^"\\]*(?:\\/[^"\\]*)+', j); us = [u.replace('\\/', '/') for u in us]
        d = re.sub(r'<[^>]+>', ' ', p[p.find('data-station-name'):][:3500]); web = re.findall(r'href="(https?://[^"]+)"[^>]*(?:rel="nofollow|target="_blank)', p)
        for u in us[:3] or ['']: out('radionp', re.sub(r'<[^>]+>', '', n[1]) if n else g, u, slug=g, d=re.sub(r'\s+', ' ', d)[-420:])
def radiotune():
    s = Site('https://radio-tune.com'); l = []
    for i in range(1, 17):
        t = s.get('/country/nepali/' + (f'page/{i}/' if i > 1 else '')); l += re.findall(r'href="https://radio-tune\.com/nepali/([^"/]+)/" title="([^"]+)"', t)
    l = list(dict.fromkeys(l)); print('radio-tune', len(l))
    for g, n in l:
        t = s.get(f'/nepali/{g}/'); m = re.search(r'<source[^>]+src="([^"]+)"', t); out('radiotune', n, m[1] if m else '', slug=g)
def orb():
    s = Site('https://onlineradiobox.com'); seen = set()
    pages = [f'/np/?p={i}' for i in range(0, 9)] + ['/bt/'] + [f'/search?q={w}{x}' for w in 'nepali nepal gurkha gorkha maithili bhojpuri himalaya darjeeling sikkim gangtok kurseong bhutan kirat tamang sherpa newari kathmandu pokhara everest lumbini dohori mithila madhesh awaj sanchar'.split() for x in ('', '&p=1', '&p=2')]
    for p in pages:
        t = s.get(p)
        for b in re.findall(r'<button[^>]*\bstream="[^"]+"[^>]*>', t):
            a = dict(re.findall(r'(\w+)="([^"]*)"', b)); i = a.get('radioId')
            if i in seen: continue
            seen.add(i); out('orb', a.get('radioName', i), a['stream'], slug=i)
def browser():
    H = {'User-Agent': BOT}; base = None
    for x in ('de1', 'de2', 'at1', 'fi1', 'nl1'):
        try: requests.get(f'https://{x}.api.radio-browser.info/json/stats', headers=H, timeout=10).json(); base = f'https://{x}.api.radio-browser.info/json/stations/'; break
        except Exception: pass
    print('radio-browser', base); seen = set()
    qs = [('bylanguage', l) for l in 'nepali nepalese newari maithili bhojpuri tamang dzongkha gurung limbu sherpa tharu'.split()] + [('bytag', l) for l in 'nepali nepal maithili bhojpuri gurkha himalaya himalayan sikkim darjeeling bhutan'.split()] + [('bycountrycodeexact', c) for c in ('NP', 'BT')] + [('byname', n) for n in 'nepal nepali gurkha gorkha kirat limbu tamang sherpa newa maithili mithila bhojpuri darjeeling sikkim gangtok kurseong kalimpong siliguri bhutan himal dohori dashain tihar everest kathmandu sagarmatha madhesh awaj sanchar'.split()]
    for k, v in qs:
        try: r = requests.get(base + k + '/' + up.quote(v), headers=H, timeout=30).json()
        except Exception as e: print('rb', k, v, type(e).__name__); continue
        for o in r:
            if o['stationuuid'] in seen: continue
            seen.add(o['stationuuid']); out('rb', o['name'], o.get('url_resolved') or o['url'], via=f'{k}:{v}', c=o.get('countrycode'), lang=o.get('language'), tags=o.get('tags', '')[:80], ok=o.get('lastcheckok'), web=o.get('homepage', '')[:80])
def nepalical():
    t = Site('https://nepalical.com').get('/radio').encode('latin-1', 'ignore').decode('utf-8', 'ignore'); t = t.replace('\\"', '"').replace('\\u0026', '&'); n = 0
    for m in re.finditer(r'\{"id":"([^"]+)","[^{}]*?\}', t):
        o = m[0]; f = lambda k: (re.search(rf'"{k}":"([^"]*)"', o) or [0, ''])[1]; fr = re.search(r'"(?:frequency|mhz)[A-Za-z]*":"?([\d.]+)', o); n += 1
        out('nepalical', f('nameEn') or f('name') or m[1], f('streamUrl'), slug=m[1], f=fr[1] if fr else '', p=f('location') or f('address') or f('locationEn'), v=f('provinceSlug'))
    print('nepalical', n)
with cf.ThreadPoolExecutor(8) as p:
    f = {p.submit(x): x.__name__ for x in (zeno, radionp, radiotune, orb, browser, nepalical)}
    for x in cf.as_completed(f):
        try: x.result(); print('DONE', f[x], flush=True)
        except Exception as e: print('FAILED', f[x], type(e).__name__, e, flush=True)
print(dict(NOTES))
