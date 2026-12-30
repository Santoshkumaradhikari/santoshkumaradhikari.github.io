"""Verify the academic edition's numbered lessons and supplementary sections.
Run from repository root after build.py and tools/build-book.py.
"""
from pathlib import Path
import re, json, html
ROOT=Path('investors-canon')
MARK='data-academic-revision="2026-12-30"'
SUP='data-academic-supplement="2026-12-30"'
heading=re.compile(r'<h2 id="([^"]+)">(?:Lesson )?([\d.]+[AB]?(?:\.\d+)?)\s+(?:—|&mdash;)[^<]+</h2>')
ids=[]
for p in sorted((ROOT/'chapters').glob('ch-*.html')):
    s=p.read_text()
    found=list(heading.finditer(s))
    for m in found:
        tail=s[m.end():].lstrip()
        if not tail.startswith('<details class="callout" '+MARK):
            raise AssertionError(f'{p.name}: workshop not attached to numbered lesson {m[2]}')
        ids.append(m[2])
    assert s.count(MARK)==len(found),(p.name,s.count(MARK),len(found))
assert len(ids)==778 and len(set(ids))==778,(len(ids),len(set(ids)))
supp={
 'ch-64b-simple-safety-checklist.html':['record-sheet','practice-questions'],
 'ch-76-trade-entry-exit.html':['the-kaskikot-circuit'],
}
# Locate chapter by number rather than requiring its filename to remain unchanged.
for prefix,anchors in [('ch-64b-',supp['ch-64b-simple-safety-checklist.html']),('ch-76-',supp['ch-76-trade-entry-exit.html'])]:
    p=next((ROOT/'chapters').glob(prefix+'*.html'));s=p.read_text()
    for anchor in anchors:
        match=re.search(r'<h2 id="'+anchor+r'">[^<]+</h2>',s)
        assert match,(p.name,anchor)
        assert SUP in s[match.end():match.end()+200],(p.name,anchor)
    assert s.count(SUP)==len(anchors)
book=(ROOT/'book.html').read_text()
assert book.count(MARK)==778 and book.count(SUP)==3,(book.count(MARK),book.count(SUP))
app=json.loads((ROOT/'app/book.json').read_text())
assert len(app['chapters'])==123 and sum(len(c['l']) for c in app['chapters'])==781
print('All 778 distinct numbered workshops and 3 supplementary sections are present; combined book and 781-section app index reconcile.')
