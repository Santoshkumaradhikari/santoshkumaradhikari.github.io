#!/usr/bin/env python3
"""Regenerate offline website search and companion counts from the current book.
Run after the canonical TOC is rebuilt. No network access or financial rule changes.
"""
from pathlib import Path
import csv, html, importlib.util, json, re
from html.parser import HTMLParser

ROOT = Path(__file__).resolve().parent.parent
CANON = ROOT / "investors-canon"
spec = importlib.util.spec_from_file_location("canon_build", ROOT / "build.py")
build = importlib.util.module_from_spec(spec)
spec.loader.exec_module(build)

def plain(value):
    return " ".join(html.unescape(re.sub(r"<[^>]+>", "", value)).split())

def put(path, value):
    if path.read_text(encoding="utf-8") != value:
        path.write_text(value, encoding="utf-8")

def text(path):
    return path.read_text(encoding="utf-8")

def csv_rows(name):
    with (CANON/"data"/name).open(encoding="utf-8", newline="") as stream:
        return sum(1 for _ in csv.DictReader(line for line in stream if not line.startswith("#") and line.strip()))

def main():
    data=build.parse_chapters_yaml(text(ROOT/"chapters.yml"))
    chapters=[]; lessons=[]
    heading=re.compile(r'<h2 id="([^"]+)">(.*?)</h2>',re.S)
    for volume, part, c in build.iter_chapters(data):
        slug=c["slug"]
        source=text(CANON/"chapters"/slug)
        actual=re.search(r'<article class="chapter">.*?<h1>(.*?)</h1>',source,re.S)
        if not actual or plain(actual[1]) != c["title"]:
            raise ValueError(f"Chapter title mismatch: {slug}")
        ch=dict(n=c["num"],t=c["title"],s=slug,p=part["roman"])
        chapters.append(ch)
        for m in heading.finditer(source):
            tail=source[m.end():].lstrip()
            label=plain(m[2])
            if tail.startswith('<details class="callout" data-academic-revision='):
                match=re.fullmatch(r"(?:Lesson )?([\d.]+[AB]?(?:\.\d+)?)\s+—\s+(.*)",label)
                if not match:
                    raise ValueError(f"Missing numbered lesson heading: {slug}#{m[1]}")
                n,title=match.groups()
                lessons.append(dict(n=n,t=title,s=slug,a=m[1],p=part["roman"],c=c["num"],k="Lesson"))
            elif re.match(r'<(?:p|details)\b[^>]*\bdata-academic-supplement="[^"]+"',tail):
                lessons.append(dict(n=c["num"],t=label,s=slug,a=m[1],p=part["roman"],c=c["num"],k="Supplement"))
    if len({c["s"] for c in chapters})!=len(chapters) or len({(l["s"],l["a"]) for l in lessons})!=len(lessons):
        raise ValueError("Duplicate chapter or lesson target")
    if {c["s"] for c in chapters}!={p.name for p in (CANON/"chapters").glob("*.html")}:
        raise ValueError("Chapter inventory differs from canonical TOC")
    # Index only verified titles and actual fragment IDs, never user-supplied HTML.
    def serialized(rows): return json.dumps(rows,ensure_ascii=False,separators=(",",":")).replace("<","\\u003c")
    js=CANON/"js/search.js"; s=text(js)
    for name, values in (("CHAPTERS",chapters),("LESSONS",lessons)):
        s,n=re.subn(r"(?m)^  var "+name+r" = .*?;$",lambda _:f"  var {name} = {serialized(values)};",s)
        if n!=1: raise ValueError(f"Missing generated {name} slot")
    put(js,s)
    glossary=len(re.findall(r'<article class="gl-term\b',text(CANON/"glossary.html")))
    numbered=sum(l["k"]=="Lesson" for l in lessons); supplements=len(lessons)-numbered
    values={"pages":len(chapters),"volumes":len(data["volumes"]),"parts":sum(len(v["parts"]) for v in data["volumes"])-1,
            "numbered":numbered,"supplements":supplements,"glossary":glossary,
            "hours":round(sum(c["minutes"] for c in build.flatten(data))/60),
            "evidence":csv_rows("evidence-register-ch64.csv"),"formulas":csv_rows("formula-register.csv"),
            "evidence-pages":csv_rows("what-is-proven-2026-12-24.csv"),"fit-pages":len({r["chapter"] for r in csv.DictReader((CANON/"data/nepal-fit-review.csv").open(encoding="utf-8"))})}
    for file in (CANON/"index.html",CANON/"explore.html",CANON/"study-guide.html",CANON/"framework.html"):
        content=text(file)
        def replace(m):
            key=m[2]
            if key not in values: raise ValueError(f"Unknown navigation count {key}")
            return m[1]+str(values[key])+m[3]
        content=re.sub(r'(<span data-canon-count="([^"]+)">)\d+(</span>)',replace,content)
        put(file,content)
    # Keep the compact common navigation label timeless as the single page grows.
    # The actual file size can vary with revisions, and is not the download size on compressed HTTP.
    old='title="The whole book on one page (about 5 MB — best on Wi-Fi or desktop), ready to save as a single PDF">Whole Book <span aria-hidden="true">(~5 MB)</span><span class="visually-hidden">, about five megabytes</span>'
    new='title="The complete book on one large page — best on Wi-Fi or desktop; save as PDF">Whole Book'
    for file in list(CANON.glob("*.html"))+list((CANON/"chapters").glob("*.html")):
        content=text(file)
        if old in content: put(file,content.replace(old,new))
    print(f"Canon navigation: {len(chapters)} pages, {numbered} lessons, {supplements} supplements, {glossary} glossary terms")
if __name__=="__main__": main()
