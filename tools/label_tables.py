#!/usr/bin/env python3
"""Make the Canon's wordy tables easy to read on a phone.

A table with three or more columns and sentences in its cells is squeezed into columns one or two
words wide on a phone. This tool writes each column's heading on the cells of such tables
(data-th="..."; data-n marks a cell that only numbers its row); css/style.css then shows every row as a
short block on narrow screens. The table and row tags stay as they are. Wide screens, print and the words themselves do not change, and build.py ignores these marks
when it decides whether a chapter was revised. build.py runs this on every build.
  --check  reports what would change and writes nothing.
"""
import html, re, sys
from pathlib import Path
C = Path(__file__).resolve().parent.parent / "investors-canon"
TABLE = re.compile(r"<table\b([^>]*)>(.*?)</table>", re.S)
ROW = re.compile(r"<tr\b[^>]*>.*?</tr>", re.S)
CELL = re.compile(r"<(t[hd])\b([^>]*)>(.*?)</\1>", re.S)
MARK = re.compile(r'(?: data-n)? data-th="[^"]*"')
CLASS = re.compile(r'(<table\b[^>]*class="[^"]*?) stk(?: stk-n)?(?=["\s])')   # an earlier way of marking them


def text(x):
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", " ", x))).strip()


def clean(page):
    return CLASS.sub(r"\1", MARK.sub("", page))


def mark(m):
    attrs, inner = m[1], m[2]
    if 'class="figures"' not in attrs or "rowspan" in inner or "colspan" in inner:
        return m[0]
    rows = [CELL.findall(r) for r in ROW.findall(inner)]
    if len(rows) < 2 or any(t != "th" for t, _, _ in rows[0]):
        return m[0]
    cols, body = len(rows[0]), rows[1:]
    if any(len(r) != cols for r in body) or any(t == "th" for r in body for t, _, _ in r[1:]):
        return m[0]
    heads = [text(c) for _, _, c in rows[0]]
    longest = [max(len(text(r[i][2])) for r in body) for i in range(cols)]
    if not (cols >= 3 and max(longest) > 44 or cols == 2 and max(longest) > 170):
        return m[0]
    index = [text(r[0][2]) for r in body]
    numbered = cols > 2 and any(index) and all(re.fullmatch(r"(?:\d{1,3}\.?)?", x) for x in index)
    first = True

    def row(r):
        nonlocal first
        if first:
            first = False
            return r[0]
        n = iter(enumerate(heads))

        def cell(c):
            i, head = next(n)
            return f'<{c[1]}{c[2]}{" data-n" if numbered and i == 0 else ""} data-th="{html.escape(head)}">{c[3]}</{c[1]}>'
        return CELL.sub(cell, r[0])
    return f"<table{attrs}>{ROW.sub(row, inner)}</table>"


def label(page):
    return TABLE.sub(mark, clean(page))


def main():
    check, changed, tables = "--check" in sys.argv, 0, 0
    for p in sorted([*C.glob("*.html"), *(C / "chapters").glob("*.html")]):
        if p.name == "book.html":        # tools/build-book.py copies the chapters
            continue
        page = p.read_text(encoding="utf-8")
        new = label(page)
        tables += sum(" data-th=" in t[0] for t in TABLE.finditer(new))
        if new != page:
            changed += 1
            if not check:
                p.write_text(new, encoding="utf-8")
    print(f"  ✓ {tables} wordy tables read as rows on phones" + (f" ({changed} pages {'would change' if check else 'updated'})" if changed else ""))
    if check and changed:
        sys.exit(1)


if __name__ == "__main__":
    main()
