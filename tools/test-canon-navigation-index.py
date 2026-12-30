"""Verify every navigation result and companion count against actual source."""
from pathlib import Path
import csv,json,re,html,sys,hashlib,subprocess
from urllib.parse import urlsplit,unquote
ROOT=Path(__file__).resolve().parent.parent;D=ROOT/'investors-canon'
sys.path.insert(0,str(ROOT));import build
data=build.parse_chapters_yaml((ROOT/'chapters.yml').read_text())
js=(D/'js/search.js').read_text()
def get(n):return json.loads(re.search(r'^  var '+n+r' = (.*);$',js,re.M)[1])
a,b=get('CHAPTERS'),get('LESSONS')
expected=[(c['num'],c['title'],c['slug'],p['roman']) for _,p,c in build.iter_chapters(data)]
assert [(c['n'],c['t'],c['s'],c['p']) for c in a]==expected
assert len(a)==123 and len(b)==781
rows=list(csv.DictReader((D/'data/academic-lesson-index.csv').open()))
assert len(rows)==778
by={(r['s'],r['a']):r for r in b if r['k']=='Lesson'}
for row in rows:
    key=(row['chapter_file'],unquote(urlsplit(row['direct_link']).fragment))
    entry=by[key];assert entry['n']==row['lesson_id'],key
    assert entry['t']==row['lesson_title'],(entry,row['lesson_title'])
for entry in b:
    source=(D/'chapters'/entry['s']).read_text()
    assert len(re.findall(r'\bid="'+re.escape(entry['a'])+r'"',source))==1,entry
assert {r['a'] for r in b if r['k']=='Supplement'}=={'record-sheet','practice-questions','the-kaskikot-circuit'}
index=(D/'index.html').read_text()
assert set(re.findall(r'class="chapter-row" href="chapters/([^"]+)"',index))=={c['s'] for c in a}
explore=(D/'explore.html').read_text()
assert 'data-canon-count="pages">123' in explore and 'data-canon-count="glossary">351' in explore
assert 'data-canon-count="numbered">778' in explore and 'data-canon-count="supplements">3' in explore
assert 'data-canon-count="evidence">255' in explore and 'data-canon-count="formulas">205' in explore
assert '346 terms' not in explore and '122 chapters, 23 Dec' not in explore
# Ensure future regeneration is a no-op after the build and all navigation targets exist.
files=[D/'js/search.js',D/'index.html',D/'explore.html',D/'framework.html',D/'study-guide.html']
before=[hashlib.sha256(p.read_bytes()).hexdigest() for p in files]
subprocess.run([sys.executable,str(ROOT/'tools/build-canon-navigation-index.py')],check=True,cwd=ROOT)
assert before==[hashlib.sha256(p.read_bytes()).hexdigest() for p in files]
print("123 chapter titles and 781 lesson/supplement deep links reconciled; companion counts and deterministic regeneration passed.")
