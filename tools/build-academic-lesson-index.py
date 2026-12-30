"""Generate a structured index of the published numbered workshops, not a claim-verification register.

Run from repository root after all academic workshop source files are applied.
"""
from pathlib import Path
import csv, re, html
from urllib.parse import quote

ROOT=Path('investors-canon')
MARK='data-academic-revision="2026-12-30"'
heading=re.compile(r'<h2 id="([^"]+)">(?:Lesson )?([\d.]+[AB]?(?:\.\d+)?)\s+(?:—|&mdash;)([^<]+)</h2>')
fields=('lesson_id','chapter_file','lesson_title','direct_link','learning_outcome','model_and_limits','exercise','worked_answer','verification_scope')
def plain(x):
    return ' '.join(html.unescape(re.sub(r'<[^>]+>',' ',x)).split())
def read_field(block,label):
    r=re.search(r'<p><strong>'+re.escape(label)+r'\s*</strong>\s*(.*?)</p>',block,re.S)
    if not r:raise ValueError(f'Missing field {label}')
    return plain(r.group(1))
rows=[]
for p in (ROOT/'chapters').glob('ch-*.html'):
    s=p.read_text()
    for m in heading.finditer(s):
        tail=s[m.end():].lstrip()
        assert tail.startswith('<details class="callout" '+MARK),(p.name,m[2])
        block=tail[:tail.index('</details>')]
        rows.append(dict(lesson_id=m[2],chapter_file=p.name,lesson_title=plain(m[3]),direct_link='https://santoshkumaradhikari.com.np/investors-canon/chapters/'+p.name+'#'+quote(m[1]),learning_outcome=read_field(block,'Learning outcome.'),model_and_limits=read_field(block,'Model and limits.'),exercise=read_field(block,'Exercise.'),worked_answer=read_field(block,'Worked answer.'),verification_scope='Academic teaching workshop; source facts and empirical/legal limitations are stated in the linked lesson. Presence is not independent certification.'))
def sortkey(row):
    return tuple((0,int(x)) if x.isdigit() else (1,x) for x in re.split(r'([A-Z]|\.)',row['lesson_id']) if x and x!='.')
rows.sort(key=sortkey)
assert len(rows)==len({r['lesson_id'] for r in rows})==778
with (ROOT/'data/academic-lesson-index.csv').open('w',encoding='utf-8',newline='') as f:
    w=csv.DictWriter(f,fields,lineterminator='\n')
    w.writeheader();w.writerows(rows)
print('Academic lesson index: 778 numbered entries; three supplemental sections remain in linked chapters.')
