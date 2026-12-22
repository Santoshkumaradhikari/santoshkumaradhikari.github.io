#!/usr/bin/env python3
"""Pre-build structural checks for every Canon chapter and key companion page."""
from __future__ import annotations

from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
import re
import json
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

    score = (CHAPTERS / "ch-64-seven-dimension-score.html").read_text(encoding="utf-8")
    for required in ("Business Quality", "/75", "Share Attractiveness", "/25", "seven dimensions"):
        if required.lower() not in score.lower():
            errors.append(f"Chapter 64 missing official Canon Score architecture marker: {required}")

    book = (CANON / "book.html").read_text(encoding="utf-8")
    book_count = len(re.findall(r'<article class="chapter bk-chapter"', book))
    if book_count != 122:
        errors.append(f"whole book has {book_count} chapter articles; expected 122")

    reading = json.loads((CANON / "data/chapter-reading-connections.json").read_text(encoding="utf-8"))["chapters"]
    if set(reading) != chapter_files:
        errors.append("reading connections do not match the chapter inventory")
    for name, rec in reading.items():
        path = CHAPTERS / name
        if not path.is_file():
            continue
        source = path.read_text(encoding="utf-8")
        match = re.findall(r"<!-- reading-connections:start -->(.*?)<!-- reading-connections:end -->", source, re.S)
        if len(match) != 1:
            errors.append(f"expected one reading-connection panel: {name}")
            continue
        for target in rec["recommended"] + rec["applied_by"]:
            if target not in chapter_files or f'href="{target}"' not in match[0]:
                errors.append(f"missing reading-connection target: {name} -> {target}")
    if book.count("<!-- reading-connections:start -->") != len(chapter_files):
        errors.append("whole book reading-connection panels do not match chapter inventory")

    if errors:
        for e in errors:
            fail(e)
        print(f"Publication checks failed: {len(errors)} issue(s)")
        return 1
    print(f"Publication checks passed: 122 chapters, {len(SUPPORT)} companion pages, local links/fragments, IDs, headings, tables, and the 75/25 score split.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
