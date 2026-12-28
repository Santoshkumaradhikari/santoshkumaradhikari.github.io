import sys, os, re, json, html
sys.path.insert(0, 'scripts'); sys.argv = [sys.argv[0]]
from radio_check import Site, STREAM
s = Site('https://acorab.org.np'); seen = set()
for p in ['/member/radio-members'] + [f'/member/radio-members?page={i}' for i in range(2, 45)] + [f'/member/radio-members/{i}' for i in range(2, 4)]:
    t = s.get(p); x = html.unescape(re.sub(r'<script.*?</script>|<style.*?</style>', ' ', t, flags=re.S)); x = re.sub(r'<[^>]+>', '\n', x); L = [re.sub(r'\s+', ' ', l).strip() for l in x.split('\n')]; L = [l for l in L if l]
    new = [l for l in L if l not in seen]; seen |= set(L)
    print('PG', p, len(t), len(new), flush=True)
    for l in new:
        if re.search(r'mhz|\bF\.?M\b|radio', l, re.I): print('ACO', l[:170], flush=True)
    if p.startswith('/member/radio-members?') and len(new) < 2: break
for u in ('https://www.radioindialive.com/tag/nepali',):
    s = Site('https://www.radioindialive.com'); t = s.get('/tag/nepali'); l = list(dict.fromkeys(re.findall(r'href="(?:https://www\.radioindialive\.com)?/([a-z0-9-]+)"', t))); print('RIL', len(t), len(l), l[:80])
    for q in range(2, 6):
        t2 = s.get(f'/tag/nepali?page={q}'); m = [x for x in re.findall(r'href="(?:https://www\.radioindialive\.com)?/([a-z0-9-]+)"', t2) if x not in l]; l += m; print('RIL page', q, len(m))
    for g in l:
        if not re.search(r'nepal|dharmik|syangja|himal|darj|sikkim|gorkh|kirat|tale|malta|madhesh|mithil|maithil|bhojp|rawbin|gangtok|kurse|awaj|radio', g): continue
        p = s.get('/' + g).replace('\\/', '/'); us = [x for x in dict.fromkeys(re.findall(r'<(?:source|audio)[^>]+src="([^"]+)"', p) + re.findall(STREAM, p)) if not re.search(r'\.(js|css|png|jpg|svg)|google|facebook|schema|radioindialive', x)]; print('RILS', g, us[:2], flush=True)
