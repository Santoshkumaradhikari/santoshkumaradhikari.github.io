#!/usr/bin/env python3
"""Pre-build structural checks for every Canon chapter and key companion page."""
from __future__ import annotations

from html import unescape
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
import re
import json
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
CANON = ROOT / "investors-canon"
CHAPTERS = CANON / "chapters"
SUPPORT = [
    "index.html", "framework.html", "study-guide.html", "glossary.html",
    "first-purchase.html", "first-purchase-checklist.html", "formula-register.html",
    "canon-score-engine.html", "how-the-canon-is-tested.html", "book.html",
]


class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.ids: list[str] = []
        self.targets: list[str] = []
        self.h1 = 0
        self.tables = 0

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "h1":
            self.h1 += 1
        if tag == "table":
            self.tables += 1
        if attrs.get("id"):
            self.ids.append(attrs["id"])
        for key in ("href", "src"):
            value = attrs.get(key)
            if value:
                self.targets.append(value)


def fail(message):
    print(f"FAIL: {message}")
    return False


def local_target(source: Path, url: str):
    parts = urlsplit(url)
    if parts.scheme or parts.netloc or url.startswith("//"):
        return None, parts.fragment
    raw_path = unquote(parts.path)
    if not raw_path:
        return source, parts.fragment
    if raw_path.startswith("/"):
        target = ROOT / raw_path.lstrip("/")
    else:
        target = source.parent / raw_path
    target = target.resolve()
    if target.is_dir():
        target /= "index.html"
    return target, parts.fragment


def main():
    errors = []
    chapter_files = {p.name for p in CHAPTERS.glob("*.html")}
    index_text = (CANON / "index.html").read_text(encoding="utf-8")
    toc_files = set(re.findall(r'href="chapters/([^"]+\.html)"', index_text))
    if len(chapter_files) != 122:
        errors.append(f"expected 122 chapter HTML files; found {len(chapter_files)}")
    if toc_files != chapter_files:
        missing = sorted(chapter_files - toc_files)
        extra = sorted(toc_files - chapter_files)
        errors.append(f"TOC/file mismatch; missing from TOC={missing[:8]}, absent files={extra[:8]}")

    pages = [CHAPTERS / name for name in sorted(chapter_files)]
    pages.extend(CANON / name for name in SUPPORT)
    for path in pages:
        if not path.is_file():
            errors.append(f"required page missing: {path.relative_to(ROOT)}")
            continue
        source = path.read_text(encoding="utf-8", errors="replace")
        parser = Page()
        try:
            parser.feed(source)
        except Exception as exc:  # HTMLParser is tolerant; retain file-specific detail.
            errors.append(f"HTML parse error in {path.relative_to(ROOT)}: {exc}")
            continue
        dupes = sorted({x for x in parser.ids if parser.ids.count(x) > 1})
        if dupes:
            errors.append(f"duplicate IDs in {path.relative_to(ROOT)}: {dupes[:8]}")
        if parser.h1 != 1:
            errors.append(f"expected one h1 in {path.relative_to(ROOT)}; found {parser.h1}")
        if path.parent == CHAPTERS and parser.tables < 1:
            errors.append(f"chapter has no table/visual data summary: {path.name}")
        id_set = set(parser.ids)
        for url in parser.targets:
            if url.startswith("data:") or url.startswith("javascript:"):
                continue
            target, fragment = local_target(path, url)
            if target is None:
                continue
            if not target.is_file():
                errors.append(f"broken local target in {path.relative_to(ROOT)}: {url}")
                continue
            if fragment and target == path and fragment not in id_set and not fragment.startswith("load="):
                errors.append(f"broken local fragment in {path.relative_to(ROOT)}: {url}")

    # a link to a place inside another page must land on that place, not just on the page
    ids_of = {}
    for path in pages + [CANON / "book.html"]:
        if not path.is_file():
            continue
        for url in re.findall(r'href="([^"]*#[^"]+)"', path.read_text(encoding="utf-8", errors="replace")):
            target, fragment = local_target(path, url)
            if target is None or target.suffix != ".html" or not target.is_file() or fragment.startswith("load="):
                continue
            if target not in ids_of:
                ids_of[target] = set(re.findall(r'\bid="([^"]+)"', target.read_text(encoding="utf-8", errors="replace")))
            if unquote(fragment) not in ids_of[target]:
                errors.append(f"link lands on a missing place in {path.relative_to(ROOT)}: {url}")

    # mentions of other chapters are linked, and old lesson addresses still work
    check = subprocess.run([sys.executable, str(ROOT / "tools/link-chapters.py"), "--check"], capture_output=True, text=True)
    if check.returncode:
        errors.append("chapter and lesson links: " + (check.stdout + check.stderr).strip()[-400:])
    legacy = json.loads((CANON / "data/legacy-lesson-anchors.json").read_text(encoding="utf-8"))["anchors"]
    for name, old in legacy.items():
        have = set(re.findall(r'\bid="([^"]+)"', (CHAPTERS / name).read_text(encoding="utf-8")))
        if not set(old) <= have:
            errors.append(f"old lesson address lost: {name} {sorted(set(old) - have)[:3]}")

    score = (CHAPTERS / "ch-64-seven-dimension-score.html").read_text(encoding="utf-8")
    for required in ("Business Quality", "/75", "Share Attractiveness", "/25", "seven dimensions"):
        if required.lower() not in score.lower():
            errors.append(f"Chapter 64 missing official Canon Score architecture marker: {required}")

    book = (CANON / "book.html").read_text(encoding="utf-8")
    book_count = len(re.findall(r'<article class="chapter bk-chapter"', book))
    if book_count != 122:
        errors.append(f"whole book has {book_count} chapter articles; expected 122")

    sys.path.insert(0, str(ROOT))
    from build import parse_chapters_yaml
    titles = {c["slug"]: f'Chapter {c["num"]} — {c["title"]}' for v in parse_chapters_yaml((ROOT / "chapters.yml").read_text(encoding="utf-8"))["volumes"] for p in v["parts"] for c in p["chapters"]}
    first = json.loads((CANON / "data/chapter-reading-connections.json").read_text(encoding="utf-8"))["read_first"]
    if set(first) != chapter_files:
        errors.append("read-first lists do not match the chapter inventory")
    for name in sorted(chapter_files):
        source = (CHAPTERS / name).read_text(encoding="utf-8")
        panels = re.findall(r"<!-- chapter-links:start -->(.*?)<!-- chapter-links:end -->", source, re.S)
        if len(panels) != 1 or "reading-connections:start" in source:
            errors.append(f"expected exactly one connected-chapters panel: {name}")
            continue
        links = re.findall(r'<a href="([^"]+)">(.*?)</a>', panels[0])
        if len({t for t, _ in links}) != len(links):
            errors.append(f"a chapter appears twice in the panel: {name}")
        for target, text in links:
            if unescape(text) != unescape(titles.get(target, "")):
                errors.append(f"panel title out of date: {name} -> {target}")
        read_first = re.findall(r'<a href="([^"]+)"', panels[0].split("Used later in")[0])
        if set(read_first) != set(first.get(name, [])):
            errors.append(f"read-first list out of date: {name}")
    # a lesson link in a chapter must still reach that lesson in the whole book
    want = {f for name in chapter_files for f in re.findall(r'href="ch-[^"#]+\.html#((?:lesson-|0-\d-\d)[^"]*)"', (CHAPTERS / name).read_text(encoding="utf-8"))}
    lost = sorted(f for f in want if f'href="#{f}"' not in book or f'id="{f}"' not in book)
    if lost:
        errors.append(f"whole book loses lesson links: {lost[:5]}")
    book_ids = re.findall(r'\bid="([^"]+)"', book)
    twice = sorted({x for x in book_ids if x.startswith(("lesson-", "0-")) and book_ids.count(x) > 1})
    if twice:
        errors.append(f"lesson address used twice in the whole book: {twice[:5]}")
    if book.count("<!-- chapter-links:start -->") != len(chapter_files):
        errors.append("whole book connected-chapters panels do not match the chapter inventory")

    if errors:
        for e in errors:
            fail(e)
        print(f"Publication checks failed: {len(errors)} issue(s)")
        return 1
    print(f"Publication checks passed: 122 chapters, {len(SUPPORT)} companion pages, local links/fragments, IDs, headings, tables, and the 75/25 score split.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
