#!/usr/bin/env python3
"""Mechanical chapter and lesson coverage map; not independent formula validation."""
from pathlib import Path
from collections import Counter
from html.parser import HTMLParser
import csv,re
root=Path(__file__).resolve().parent.parent/'investors-canon'
data=root/'data'
class Scan(HTMLParser):
 def __init__(self):
  super().__init__(convert_charrefs=True); self.inside=False; self.section=None; self.heading=False; self.rows=[];self.ignored=0
 def handle_starttag(self,tag,attrs):
  a=dict(attrs)
  if tag=='article':self.inside=True
  if not self.inside:return
  if tag in ('script','style'):self.ignored+=1
  if tag=='h2' and a.get('id'):
   self.section={'anchor':a['id'],'heading':'','body':''};self.rows.append(self.section);self.heading=True
 def handle_endtag(self,tag):
  if tag=='article':self.inside=False
  if tag in ('script','style') and self.ignored:self.ignored-=1
  if tag=='h2':self.heading=False
 def handle_data(self,s):
  if self.inside and self.section and not self.ignored:
   k='heading' if self.heading else 'body'
   self.section[k]+=s+' '
def write(path,head,rows):
 with path.open('w',newline='',encoding='utf-8') as f:
  w=csv.writer(f);w.writerow(head);w.writerows(rows)
counts=Counter(x['chapter'] for x in csv.DictReader((data/'formula-register.csv').open()))
review={x['chapter']:x['finding'] for x in csv.DictReader((data/'formula-page-review.csv').open(encoding='utf-8'))}
chapters=[]; lessons=[]
pattern=r'÷|×|\bdivided by\b|\bmultiplied by\b|\bformula\b|(?<![<>=])\s=\s|\bper cent\b|%|\bCAGR\b|\bXIRR\b'
for p in sorted((root/'chapters').glob('ch-*.html')):
 s=Scan();s.feed(p.read_text(encoding='utf-8'))
 for x in s.rows:
  hits=len(re.findall(pattern,x['body'],re.I))
  lessons.append([p.stem,x['anchor'],x['heading'].strip(),hits,'Candidate text scan only; verify actual formula and data individually' if hits else 'No keyword hit; not proof of no formula'])
 chapters.append([p.stem,len(s.rows),counts[p.stem],'Main formulas are in the register' if counts[p.stem] else 'No row needed, page read: '+review[p.stem]])
write(data/'formula-chapter-coverage.csv',['chapter','lesson_anchors','selected_formula_rows','scope'],chapters)
write(data/'formula-lesson-candidates.csv',['chapter','anchor','lesson','keyword_hits','scope'],lessons)
print(len(chapters),'chapter pages;',len(lessons),'lesson anchors; candidate scan only')
