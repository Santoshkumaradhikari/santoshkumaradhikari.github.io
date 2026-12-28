#!/usr/bin/env python3
"""One-off, 28 Dec 2026: put the audio-tested streams into the radio page and its data files."""
import json, re, sys, urllib.parse as up
R = json.load(open(sys.argv[1])); DAY = '28 December 2026'
P = 'radio/index.html'; h = open(P, encoding='utf-8').read()
ST = json.loads(re.search(r'^const ST = (.*?);$', h, re.M).group(1))
mx = re.search(r'const EXTRA = \[\n(.*?)\n\]\.map', h, re.S); EX = json.loads('[' + mx.group(1).rstrip().rstrip(',') + ']')
SL = json.load(open('radio/station-links.json')); EV = json.load(open('radio/streams.json'))
ok = lambda u: u in R and R[u][-1]['ok']
why = lambda u: 'Played on 28 Dec 2026' if ok(u) else R[u][-1]['why']
host = lambda u: up.urlsplit(u).netloc
kbps = lambda u: next((q['kbps'] for q in reversed(R[u]) if q.get('kbps')), 0)
kind = lambda u: 2 if re.search(r'zeno\.fm|zenolive|surfernetwork', u) else 3
# streams that announce another station (heard and named that way in every round)
WRONG = {'afno-fm-104-8': 'Radio Okhaldhunga', 'napho-radio-fm-88-25': 'two stations in Thailand', 'radio-bandhan-99-2': 'Saru Online Radio', 'radio-comedy-champion': 'News Bhojpur Online Radio',
 'radio-jhapa-100-7': 'Radio Dhanush 99.7', 'radio-namaste-butwal-92-8': 'Raw FM', 'radio-samabeshi-aawaj-102': 'kanchho Khabar', 'radio-sarangi-morang': 'Capital FM 92.4'}
REJECT = {'hp-a-one-fm-99', 'hp-sanskar-fm-95-6', 'hp-shakti-fm-103-4', 'hp-saptari-fm-98-5'}  # Romania, UK, Sri Lanka, and one unnamed server
drop = []; evid = {e['id']: e for e in EV['stations']}; sl = {x['id']: x for x in SL}; back = []; keep = []
found = {}
for u, q in R.items():
    if ok(u) and q[-1]['identity'] == 'same' and '&amp;' not in u: found.setdefault(q[-1]['id'], []).append(u)
plain = lambda u: re.sub(r'\?(?!mp=).*$', '', u)   # a cache-busting ending is not another link
def pick(us, n, have=()):
    """Different servers first, then other addresses on the same server; plain addresses before odd ones."""
    us = sorted(set(us), key=lambda u: (len(re.findall(r'[;?]', u)), u.endswith('/live'), len(u))); out = []
    for again in (False, True):
        for u in us:
            if plain(u) not in map(plain, [*out, *have]) and (again or host(u) not in map(host, out)): out.append(u)
    return out[:n]
more = 0
for x in ST:
    i = x['id']
    if i in WRONG:
        drop += [dict(station=i, url=u, reason='Another station: the stream announces ' + WRONG[i]) for u in x['s']]
        back.append([i, x['n'], x.get('f'), x.get('p', ''), x['v']]); continue
    row = list(zip(x['s'], x['o'], x['b'], x['r']))
    if i == 'radio-upatyaka-87-6':
        drop.append(dict(station=i, url=row[0][0], reason='Another station: the stream announces News Bhojpur Online Radio')); row = row[1:]
    good = [r for r in row if ok(r[0]) or r[0] not in R]; bad = [r for r in row if r not in good]
    if good:
        drop += [dict(station=i, url=r[0], reason='Failed on 28 Dec 2026: ' + why(r[0])) for r in bad]
        have = {r[0] for r in good}; new = pick([u for u in found.get(i, []) if u not in have and u not in x['s']], 3, x['s']); more += len(new)
        row = good + [(u, kind(u), kbps(u), 0) for u in new]; x.pop('q', None)
    else: row = bad; x['q'] = 1
    x['s'], x['o'], x['b'], x['r'] = map(list, zip(*row)); keep.append(x)
added = []
for e in EX:
    i, n, f, p, v = e; us = [] if i in REJECT else pick(found.get(i, []), 3)
    if not us: back.append(e); continue
    x = dict(id=i, n=n)
    if f: x['f'] = f
    if p: x['p'] = p
    x.update(v=v, g='local' if f else 'online', s=us, o=[kind(u) for u in us], b=[kbps(u) for u in us], r=[0] * len(us)); keep.append(x); added.append(i)
S = keep; urls = {u for x in S for u in x['s']}; quiet = [x for x in S if x.get('q')]
assert len(S) + len(back) == len(SL) and {x['id'] for x in S} | {b[0] for b in back} == set(sl) and all(u.startswith('https://') for u in urls)
assert not any(re.search('hamropatro|nepalipatro|radio.garden', u) for u in urls)
js = lambda o: json.dumps(o, ensure_ascii=False, separators=(',', ':'))
def one(a, b):
    global h
    assert h.count(a) == 1, (h.count(a), a[:80]); h = h.replace(a, b)
h = re.sub(r'^const ST = .*?;$', lambda m: 'const ST = ' + js(S) + ';', h, count=1, flags=re.M)
h = h.replace(mx.group(1), ',\n'.join(js(b) for b in back) + ',')
# data files
name = {1: 'Official stream', 2: 'Zeno.FM stream', 3: 'Direct stream'}; by = {x['id']: x for x in S}
for x in SL:
    s = by.get(x['id']); groups = []
    for u, o in zip(s['s'], s['o']) if s else ():
        k = re.sub(r':\d+$', '', host(u)) + '|' + (re.search(r'(?::|/)(\d{4,5})\b', u) or [0, u.rstrip('/').rsplit('/', 1)[-1] if o == 2 else u])[1]
        if kind(u) == 2: k = 'zeno|' + up.urlsplit(u).path
        g = next((g for g in groups if g[0] == k), None)
        g[1][2].append(u) if g else groups.append((k, [name[o], u, []]))
    x['s'] = [g[1] for g in groups]; x['src'] = bool(x['w']) + len(x['s']) + len(x['d']); x['c'] = x['src'] + len(x['r'])
for i in [b[0] for b in back]:
    if i in evid: EV['stations'].remove(evid[i])
for x in S:
    e = evid.get(x['id']); 
    if not e:
        e = {'id': x['id'], 'name': x['n'], 'mhz': x.get('f'), 'place': x.get('p', ''), 'province': sl[x['id']]['v'], 'officialSite': x.get('w', ''), 'streams': [], 'pages': []}; EV['stations'].append(e)
    old = {s['url']: s for s in e['streams']}; rows = []
    for u, o in zip(x['s'], x['o']):
        r = old.get(u) or {'type': {1: 'official', 2: 'zeno', 3: 'directory'}[o], 'evidence': f"Found through {next((q['source'] for q in R[u] if q.get('source')), 'a radio directory')}; the stream announces this station's name", 'url': u}
        if ok(u): r['played'] = '2026-12-28'; r['announces'] = R[u][-1]['icy']
        elif u in R: r['failed'] = '2026-12-28: ' + why(u)
        rows.append(r)
    e['streams'] = rows
EV['dropped'] += drop + [dict(station=q[-1]['id'], url=u, reason='Not used: ' + (f"it announces {q[-1]['icy']}" if q[-1]['icy'] else 'the station could not be confirmed')) for u, q in R.items() if q[-1]['id'] in REJECT and ok(u)]
EV['checked'] = DAY
EV['method'] = "On 28 Dec 2026 (about 14:20-17:00 Nepal time) every stream was opened over HTTPS from a GitHub server as this page would open it, about 12 seconds were decoded with ffmpeg, and it had to contain sound rather than silence. The name announced by the stream was compared with the station; streams announcing another station were removed. Each address was tried in at least one round, most in two. Earlier record: " + EV['method']
for f, o in (('radio/station-links.json', SL), ('radio/streams.json', EV)):
    raw = open(f, encoding='utf-8').read(); ind = re.match(r'[\[{]\n( +)', raw)
    if f.endswith('links.json'): open(f, 'w', encoding='utf-8').write('[\n' + ',\n'.join(map(js, o)) + '\n]\n'); continue
    open(f, 'w', encoding='utf-8').write(json.dumps(o, ensure_ascii=False, indent=len(ind[1])) + '\n' if ind else js(o) + ('\n' if raw.endswith('\n') else ''))
# page text and small behaviours
N, M, T = len(S), len(back), len(SL); L = N - len(quiet)
one('<p>216 entries have player streams. Another 396 open Hamro Patro’s directory. If the station isn’t highlighted there, search by name and check its frequency.</p>' if '<p>216 entries have player streams. Another 396 open' in h else re.search(r'<p>[^\n]*\b396\b[^\n]*</p>', h)[0],
    f'<p>{N} stations play here with one tap. {len(quiet)} of them did not answer in our check on {DAY}. The other {M} are listed, but we have found no stream for them that we could confirm.</p>')
h = h.replace('with player streams or external directory links', 'and play them with one tap where a stream is confirmed')
one(re.search(r'      <li>The previous station catalogue records.*?</li>', h)[0], f'      <li>Checked on <b>{DAY}</b> by listening to about 12 seconds of each stream: <b>{L}</b> of {N} stations gave sound, through {len(urls)} stream addresses in the player. A stream that announced a different station was taken out. Stations are run by their broadcasters, and many local FM stations go off air late at night (Nepal time) or during power cuts.</li>')
one('''return [s.f ? s.f + " MHz" : "Online", s.p, PROV[s.v]].filter(Boolean).join(" · "); }''', '''return [s.f ? s.f + " MHz" : "Online", s.p, PROV[s.v]].filter(Boolean).join(" · "); }
const quiet = s => s.q ? " · may be off air" : "";   // no link answered in the last check''')
one('''</span> ':''}${esc(sub(s))}</small>''', '''</span> ':''}${esc(sub(s) + quiet(s))}</small>''')
one('queue = list.filter(x=>x.s.length);', 'queue = list.filter(x=>x.s.length && (!x.q || x === s));')
one('if (b) play(BY[b.dataset.id]); };', 'if (!b) return; const s = BY[b.dataset.id]; s.s.length ? play(s) : noStream(s); };')
a = h.index('const stationSourceConflictPairs = ['); b = h.index('];', a)
pairs = [p for p in json.loads('[' + h[a:b].split('[', 1)[1] + ']') if all(i in by for i in p)] + [['hp-galkot-fm-102-4', 'hp-radio-galkot-102-4'], ['friends-fm-90-9', 'hp-radio-chimteshwor-90-9'], ['hp-radio-ghodaghodi-fm-88-3', 'radio-ghodaghodi-fm-91-4-91-4'], ['hp-radio-thaha-sanchar-fm-hetauda--99-6', 'radio-thaha-sanchar-fm-99-4']]
h = h[:a] + 'const stationSourceConflictPairs = [\n  ' + ',\n  '.join(map(js, pairs)) + '\n' + h[b:]
open(P, 'w', encoding='utf-8').write(h)
def sub(f, a, b):
    t = open(f, encoding='utf-8').read(); assert a in t, (f, a); open(f, 'w', encoding='utf-8').write(t.replace(a, b))
sub('radio/sw.js', 'nfm-app-v10', 'nfm-app-v11'); sub('radio/links.html', 'station-links.json?v=20261228', 'station-links.json?v=20261228b')
sub('app/index.html', '612 listings including 216 with player streams and 396 external directory entries', f'{T} listings including {N} that play inside the app')
print(dict(total=T, playable=N, answered=L, quiet=len(quiet), none=M, urls=len(urls), added=len(added), alternatives=more, dropped=len(drop), maxlinks=max(len(x['s']) for x in S)))
print(added); print([x['id'] for x in quiet])
