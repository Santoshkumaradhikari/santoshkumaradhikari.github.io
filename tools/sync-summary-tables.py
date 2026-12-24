#!/usr/bin/env python3
"""Keep "The Nepal Fit Check" and "The Canon and the World" the same as the chapters.

Each chapter carries its own verdict table (or, in a few chapters, a short note), and
corrections are made there. This tool copies them into the two summary pages and their CSV
files, so a corrected claim cannot live on in a summary. build.py runs it on every build.
  --check  reports what is out of step and changes nothing.
"""
import csv, html, io, re, sys
from collections import Counter
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT))
from build import strip_generated  # noqa: E402
C = ROOT / "investors-canon"
SETS = [("nepal-fit", "nepal-fit-check.html", "nepal-fit-review.csv", "nf", "tool"),
        ("canon-world", "canon-and-the-world.html", "canon-and-the-world.csv", "cw", "canon_method")]
ROW = re.compile(r"<tr>(?:(?!</tr>).)*<td.*?</tr>", re.S)
CELL = re.compile(r"<td\b[^>]*>(.*?)</td>", re.S)


def text(x):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", x))).strip()


def moved(x):
    """Links written for a page in chapters/ made right for a page one folder up."""
    x = re.sub(r'href="(ch-[^"]+)"', r'href="chapters/\1"', x)
    return x.replace('href="../', 'href="')


stale = []
for key, page_name, csv_name, tag, first_col in SETS:
    page_path, csv_path = C / page_name, C / "data" / csv_name
    page = old_page = page_path.read_text(encoding="utf-8")
    raw = csv_path.read_text(encoding="utf-8")
    reader = csv.DictReader(io.StringIO(raw))
    fields, old = reader.fieldnames, {}
    for r in reader:
        old.setdefault(r["chapter"], []).append(r)
    recs, count, own, notes = [], Counter(), 0, 0
    for stem, was in old.items():
        ch = strip_generated((C / "chapters" / f"{stem}.html").read_text(encoding="utf-8"))
        box = re.search(rf'<section[^>]*id="{key}-{re.escape(stem)}".*?</section>', ch, re.S)
        k = page.find(f'<h3><a href="chapters/{stem}.html#{key}-{stem}"')
        a = page.find("</h3>", k) + 5
        nxt = re.compile(r"\s*<(?:h2|h3|div class=\"chapter-nav\")").search(page, a)
        if not box or k < 0 or not nxt:
            sys.exit(f"STOP {stem}: its {key} section is missing in the chapter or in {page_name}")
        table = re.search(r"<table\b.*?</table>", box[0], re.S)
        rows = ROW.findall(table[0]) if table else []
        if rows:
            body = f'\n  <div style="overflow-x:auto;">\n  {moved(table[0])}\n  </div>'
        else:
            paras = re.findall(r"<p\b.*?</p>", box[0], re.S)
            body = "".join("\n  " + re.sub(r"\s*(?:See|The whole book.s list is on) <a [^>]*>[^<]*</a>\.", "", moved(p)) for p in paras)
            notes += 1
        page = page[:a] + body + page[nxt.start():]
        made = []
        for r in rows:
            cells = CELL.findall(r)
            v = re.search(rf"{tag}-tag {tag}-(\w+)", r)
            if v:
                count[v[1]] += 1
            else:
                own += 1
            name = text(cells[0])
            rec = dict.fromkeys(fields, "")
            base = next((w for w in was if text(w[first_col]) == name), {})
            rec.update({f: base.get(f, "") for f in ("text_change", "checked") if f in fields})
            why = text(re.sub(rf'<span class="{tag}-tag[^>]*>.*?</span>', "", cells[-1], flags=re.S))
            rec.update({"chapter": stem, first_col: name, "verdict": v[1] if v else (text(cells[1]) if key == "nepal-fit" else "own-words"), "why": why})
            if key == "canon-world":
                rec["international_counterpart"] = text(cells[1]) if len(cells) > 2 else ""
            made.append(rec)
        if not rows:
            made = [dict.fromkeys(fields, "") | {"chapter": stem, first_col: "(whole chapter)", "verdict": "note", "why": text(body)}]
        # keep notes about past text changes even when their row was renamed
        kept = {m.get("text_change") for m in made}
        for w in was:
            if w.get("text_change", "").strip() and w["text_change"] not in kept:
                spot = next((m for m in made if not m["text_change"]), None)
                if spot:
                    spot["text_change"] = w["text_change"]
                    kept.add(w["text_change"])
        recs += made
    total = sum(count.values()) + own
    extra = f", and {own} judged in the chapter's own words" if own else ""
    extra += f". {notes} more chapters give a short note instead of a table" if notes else ""
    if key == "nepal-fit":
        line = (f'{len(old)} chapter pages checked, {total} tools in all: {count["keep"]} kept as the best version for Nepal, {count["changed"]} changed for Nepal, '
                f'{count["added"]} added, {count["limits"]} kept with stated limits, {count["unproven"]} not proven yet{extra}.')
        page, n = re.subn(r"\d+ chapter pages checked, \d+ tools in all: .*?\.(?= The full list)", lambda m: line, page, flags=re.S)
    else:
        line = (f'{len(old)} of {len(list((C / "chapters").glob("*.html")))} chapter pages compared, {total} methods in all: {count["world"]} where the international way is better (and the text now uses it), '
                f'{count["both"]} where the two work best together, {count["canon"]} where the Canon\'s way suits Nepal better, '
                f'{count["same"]} where the Canon already uses the international method{extra}.')
        page, n = re.subn(r"\d+ of \d+ chapter pages compared, \d+ methods in all: .*?\.(?= The full list)", lambda m: line, page, flags=re.S)
    if n != 1:
        sys.exit(f"STOP {page_name}: the totals sentence was not found")
    buf = io.StringIO()
    w = csv.DictWriter(buf, fields, lineterminator="\n")
    w.writeheader()
    w.writerows(recs)
    for path, before, now in ((page_path, old_page, page), (csv_path, raw, buf.getvalue())):
        if before != now:
            stale.append(path.name)
            if "--check" not in sys.argv:
                path.write_text(now, encoding="utf-8")
    print(f"{page_name}: {line}")
if "--check" in sys.argv and stale:
    sys.exit("out of step with the chapters: " + ", ".join(stale))
