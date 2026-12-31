#!/usr/bin/env python3
"""Generate investors-canon/book.html — the whole Canon on one printable page.

Run from the repository root:

    python3 tools/build-book.py

Why a page rather than a committed PDF: a real PDF would be a ~10 MB binary in
git that silently goes stale the moment any chapter is edited, and there is no
PDF engine in this toolchain to regenerate it reliably. A single HTML page that
the browser prints gives the same result — one file, one PDF — stays in sync
because it is rebuilt from the chapters themselves, and costs the repository a
few hundred KB of text instead of megabytes of binary.

The per-chapter print buttons are untouched. This is purely additive.

Reads investors-canon/index.html for the authoritative order, then splices in
each chapter's <article> element. Nothing is retyped, so the merged book cannot
drift from the individual chapters.
"""

import html
import os
import re
import sys
from urllib.parse import urlsplit

CANON = "investors-canon"
OUT = os.path.join(CANON, "book.html")
DOMAIN = "https://santoshkumaradhikari.com.np"


def read(path):
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def build_structure(idx):
    """Walk the TOC in document order, yielding volumes, parts and chapters."""
    pattern = re.compile(
        r'<h2 class="volume-title">(?P<vol>.*?)</h2>'
        r'|<div class="toc-part-head"><span class="part-roman">(?P<roman>[^<]+)</span>'
        r'(?P<pname>[^<]*)</div>'
        r'|href="chapters/(?P<file>[^"]+)"><span class="ch-num">(?P<num>[^<]*)</span>'
        r'<span class="ch-title">(?P<title>[^<]*)</span>',
        re.S,
    )
    for m in pattern.finditer(idx):
        if m.group("vol") is not None:
            yield ("volume", re.sub(r"<[^>]+>", "", m.group("vol")).strip())
        elif m.group("roman") is not None:
            yield ("part", m.group("roman").strip(), m.group("pname").strip())
        else:
            yield ("chapter", m.group("file"), m.group("num"), m.group("title"))


def extract_article(path, anchors, retained):
    """Pull a chapter's <article> body, minus anything that is page furniture."""
    c = read(path)
    m = re.search(r'<article class="chapter">(.*?)</article>', c, re.S)
    if not m:
        return None
    body = m.group(1)
    # prev/next navigation is meaningless in a single continuous document
    body = re.sub(r'<div class="chapter-nav">.*?</div>', "", body, flags=re.S)
    # the per-chapter mini-TOC links to heading ids that are not unique once
    # 121 chapters share one page, so drop it and the ids it points at
    body = re.sub(r'<nav class="chapter-toc".*?</nav>', "", body, flags=re.S)
    # lesson ids carry the chapter number, so they stay unique; other heading ids may not
    body = re.sub(r'<h2 id="(?!lesson-|0-\d-\d)[^"]*">', "<h2>", body)
    body = re.sub(r'<span class="old-anchor"[^>]*></span>', "", body)
    # a document has one <h1>; chapter titles become styled <h2>s here
    body = re.sub(r"<h1>(.*?)</h1>", r'<h2 class="bk-ch-title">\1</h2>', body, flags=re.S)
    # Keep both relative and absolute same-site chapter links inside the book.
    # Only known retained fragments can become in-page links. If the target is
    # a legacy/non-retained fragment, keep its exact standalone address.
    def to_anchor(mm):
        quote, url = mm.groups()
        parts = urlsplit(html.unescape(url))
        if parts.scheme not in ("", "https", "http") or parts.netloc not in ("", urlsplit(DOMAIN).netloc):
            return mm.group(0)
        prefix = "/" + CANON + "/chapters/"
        if parts.path.startswith(prefix):
            name = parts.path[len(prefix):]
        elif not parts.netloc and parts.path in anchors:
            name = parts.path
        else:
            return mm.group(0)
        if name not in anchors:
            return mm.group(0)
        if parts.query or (parts.fragment and parts.fragment not in retained[name]):
            return f"href={quote}{prefix}{name}" + (f"?{parts.query}" if parts.query else "") + (f"#{parts.fragment}" if parts.fragment else "") + quote
        return f"href={quote}#{parts.fragment or anchors[name]}{quote}"

    body = re.sub(r"""href=(["'])([^"']+)\1""", to_anchor, body)
    # Chapters live in chapters/, the book one folder up, so "../x" from a
    # chapter is plain "x" from book.html.
    body = re.sub(r"""((?:href|src)=["'])\.\./""", r"\1", body)
    return body.strip()


def main():
    if not os.path.isdir(CANON):
        sys.exit("Run this from the repository root.")

    idx = read(os.path.join(CANON, "index.html"))
    pieces = []
    toc = []
    n_ch = n_vol = n_part = 0
    structure = list(build_structure(idx))
    anchors = {
        item[1]: "ch-" + item[2].replace(".", "-")
        for item in structure
        if item[0] == "chapter"
    }

    retained = {name: set(re.findall(r'\bid="((?:lesson-|0-\d-\d)[^"]*)"', re.sub(r'<span class="old-anchor"[^>]*></span>', "", read(os.path.join(CANON, "chapters", name))))) for name in anchors}

    for item in structure:
        if item[0] == "volume":
            n_vol += 1
            title = html.unescape(item[1])
            pieces.append(
                '<section class="bk-volume">\n'
                f'  <h2 class="bk-volume-title">{html.escape(title)}</h2>\n'
                "</section>"
            )
            toc.append(f'<li class="bk-toc-vol">{html.escape(title)}</li>')

        elif item[0] == "part":
            n_part += 1
            roman, name = item[1], html.unescape(item[2])
            pieces.append(
                '<section class="bk-part">\n'
                f'  <p class="bk-part-roman">{html.escape(roman)}</p>\n'
                f"  <h2>{html.escape(name)}</h2>\n"
                "</section>"
            )
            toc.append(
                f'<li class="bk-toc-part">{html.escape(roman)} &mdash; '
                f"{html.escape(name)}</li>"
            )

        else:
            _, fname, num, title = item
            path = os.path.join(CANON, "chapters", fname)
            body = extract_article(path, anchors, retained)
            if body is None:
                print("  skipped (no article): " + fname)
                continue
            n_ch += 1
            anchor = anchors[fname]
            pieces.append(
                f'<article class="chapter bk-chapter" id="{anchor}" data-contents="{html.escape(html.unescape(f"{num}. {title}"))}" '
                f'style="--n:{len(re.sub(r"<[^>]+>", "", body))}">\n{body}\n</article>'
            )
            toc.append(
                f'<li class="bk-toc-ch"><a href="#{anchor}">'
                f'<span class="bk-toc-num">{html.escape(num)}</span>'
                f"{title}</a></li>"
            )

    doc = TEMPLATE.format(
        domain=DOMAIN,
        toc="\n      ".join(toc),
        body="\n\n".join(pieces),
        n_ch=n_ch,
    )
    with open(OUT, "w", encoding="utf-8") as fh:
        fh.write(doc)

    size = os.path.getsize(OUT)
    print(f"  {OUT} written")
    print(f"  {n_vol} volumes, {n_part} parts, {n_ch} chapters")
    print(f"  {size / 1048576:.2f} MB")


TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>The Investor's Canon &mdash; Complete Book (Print Edition)</title>
<meta name="description" content="The complete Investor's Canon on a single page: all {n_ch} chapter pages across four volumes, including case study 64A and checklist 64B, formatted for printing or saving as one PDF.">
<link rel="canonical" href="{domain}/investors-canon/book.html">
<meta property="og:type" content="book">
<meta property="og:title" content="The Investor's Canon &mdash; Complete Book (Print Edition)">
<meta property="og:description" content="The complete Investor's Canon on a single page: all {n_ch} chapter pages across four volumes, including case study 64A and checklist 64B, formatted for printing or saving as one PDF.">
<meta property="og:url" content="{domain}/investors-canon/book.html">
<meta property="og:image" content="{domain}/og-image.png?v=2">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="The Investor's Canon &mdash; Nepal Edition, by Santosh Kumar Adhikari">
<meta property="og:site_name" content="Santosh Kumar Adhikari">
<meta property="og:locale" content="en_GB">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:image" content="{domain}/og-image.png?v=2">
<meta name="twitter:title" content="The Investor's Canon &mdash; Complete Book (Print Edition)">
<meta name="twitter:description" content="The complete Investor's Canon on a single page: all {n_ch} chapter pages across four volumes, including case study 64A and checklist 64B, formatted for printing or saving as one PDF.">
<meta name="author" content="Santosh Kumar Adhikari">
<meta name="robots" content="noindex, follow">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Fraunces:opsz,wght@9..144,500;9..144,600&family=Source+Serif+4:wght@400;600;700&family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
<link rel="icon" href="/favicon.svg?v=2" type="image/svg+xml">
<link rel="apple-touch-icon" href="/apple-touch-icon.png?v=2">
<meta name="theme-color" content="#c8102e">
<link rel="stylesheet" href="css/style.css">
<style>
  /* ---- single-document layout, screen ---- */
  .bk-hero {{ max-width: 820px; margin: 0 auto; padding: 64px 24px 32px; text-align: center; }}
  .bk-hero h1 {{ font-family: var(--display); font-size: 46px; line-height: 1.12; margin: 0 0 18px; font-weight: 500; }}
  .bk-actions {{ display: flex; flex-wrap: wrap; justify-content: center; align-items: center; gap: 8px 18px; margin: 26px 0 12px; font-family: var(--sans); }}
  .bk-actions .btn {{ display: inline-flex; align-items: center; min-height: 48px; font: 600 16px/1.3 var(--sans); }}
  .bk-actions .btn-primary {{ padding: 0 22px; border: 0; border-radius: 10px; background: var(--navy); color: #fffdf8; cursor: pointer; }}
  .bk-note {{ font-family: var(--sans); font-size: 13.5px; color: var(--ink-soft); max-width: 60ch; margin: 0 auto; }}

  .bk-toc {{ max-width: 820px; margin: 0 auto 40px; padding: 0 24px; font-family: var(--sans); }}
  .bk-toc ul {{ list-style: none; padding: 0; margin: 0; }}
  .bk-toc li {{ padding: 3px 0; }}
  .bk-toc-vol {{ font-weight: 700; text-transform: uppercase; letter-spacing: 0.08em;
                font-size: 12.5px; margin-top: 22px; color: var(--gold); }}
  .bk-toc-part {{ font-weight: 600; font-size: 13.5px; margin-top: 12px; color: var(--ink-soft); }}
  .bk-toc-ch a {{ display: flex; gap: 12px; font-size: 14px; color: var(--ink); text-decoration: none; }}
  .bk-toc-ch a:hover {{ color: var(--gold); }}
  .bk-toc-num {{ min-width: 42px; color: var(--ink-faint); font-variant-numeric: tabular-nums; }}

  .bk-volume {{ max-width: 820px; margin: 0 auto; padding: 56px 24px 8px; text-align: center; }}
  .bk-volume .bk-volume-title {{ font-family: var(--display); font-size: 34px; font-weight: 500; margin: 0;
                  border-top: 2px solid var(--gold); border-bottom: 2px solid var(--gold); padding: 18px 0; }}
  .bk-chapter .bk-ch-title {{ font-family: var(--display); font-size: 38px; line-height: 1.22;
                  margin: 0 0 34px; font-weight: 500; letter-spacing: -0.01em; border: 0; padding: 0; }}
  /* the merged page repeats each chapter's dates + sources note; keep them,
     they are correct per chapter */
  .bk-part {{ max-width: 820px; margin: 0 auto; padding: 34px 24px 4px; }}
  .bk-part-roman {{ font-family: var(--sans); font-size: 12px; font-weight: 700;
                   letter-spacing: 0.16em; text-transform: uppercase; color: var(--gold); margin: 0 0 6px; }}
  .bk-part h2 {{ font-family: var(--display); font-size: 25px; font-weight: 500; margin: 0; border: 0; padding: 0; }}
  .bk-chapter {{ border-top: 1px solid var(--rule); }}

  .bk-toc-ch a {{ padding: 7px 0; }}

  /* On screen a chapter is laid out only when it comes near, so this very long page opens and scrolls
     like a short one. --n is its number of letters, for a good guess at its height before that. */
  @media screen {{ .bk-chapter {{ content-visibility: auto; contain-intrinsic-height: auto calc(var(--n) * var(--k)); --k: .47px; }} }}
  @media screen and (max-width: 640px) {{ .bk-chapter {{ --k: .71px; }} }}
  @media screen and (max-width: 410px) {{ .bk-chapter {{ --k: .77px; }} }}
  @media screen and (max-width: 370px) {{ .bk-chapter {{ --k: .84px; }} }}

  /* ---- print: one continuous PDF ---- */
  @media print {{
    .skip-link, .site-header, .site-footer, .bk-actions, .print-bar,
    .audio-bar, .audio-player-bar, .nav-audio-btn, .nav-print-btn,
    .reading-progress-container {{ display: none !important; }}

    /* each volume, part and chapter starts on a fresh sheet */
    .bk-volume, .bk-part, .bk-chapter {{ break-before: page; page-break-before: always; }}
    .bk-hero, .bk-toc {{ break-after: page; page-break-after: always; }}
    .bk-hero {{ padding-top: 22vh; }}

    .bk-toc-ch a {{ color: #000 !important; }}
    .bk-chapter {{ border-top: 0; }}

    /* keep headings with the text that follows them */
    h1, h2, h3 {{ break-after: avoid; page-break-after: avoid; }}
    table, .callout, .recap, blockquote {{ break-inside: avoid; page-break-inside: avoid; }}
    p, li {{ orphans: 3; widows: 3; }}
  }}

  @page {{ margin: 18mm 16mm; }}
  @media (max-width: 640px) {{ #main table.figures td, #main table.figures th {{ overflow-wrap: anywhere; }} }}
</style>
<link rel="stylesheet" href="/site-navigation.css?v=4">
<script src="/site-navigation.js?v=4" defer></script>
</head>
<body>

<a href="#main" class="skip-link">Skip to main content</a>
<!-- public-site-navigation:start -->
<nav class="sna sna-bar" id="site-menu" aria-label="Site-wide navigation">
<div class="sna-bar-inner">
<a class="sna-overview" href="/"><svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="m3 10 9-7 9 7v10H3z"/><path d="M9 20v-7h6v7"/></svg><span>Santosh Adhikari</span></a>
<span class="sna-here"><a href="/investors-canon/">The Investor’s Canon</a></span>
<div class="sna-quick"><a class="is-section" href="/investors-canon/">Canon</a><a href="/research/">Research</a><a href="/radio/">Radio</a><a href="/patro/">Patro</a><a href="/flights/">Flights</a><a href="/browser/">Browser</a></div>
<button type="button" class="sna-search-open" aria-label="Search this site" hidden><svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="10.5" cy="10.5" r="6.5"/><path d="m15.5 15.5 5 5"/></svg><span>Search</span></button>
<details data-sna-group><summary class="sna-trigger">Menu</summary>
<div class="sna-panel">
<p class="sna-find" hidden><input type="search" placeholder="Find a page" aria-label="Find a page in the menu" autocomplete="off"></p>
<div class="sna-groups">
<section data-tone="gold"><h2>Investing</h2><ul>
<li><a class="sna-main" href="/investors-canon/"><i class="sna-i" data-icon="book" aria-hidden="true"></i>The Investor’s Canon</a></li>
<li><a class="sna-sub" href="/investors-canon/framework.html">Framework</a></li>
<li><a class="sna-sub" href="/investors-canon/study-guide.html">Study guide</a></li>
<li><a class="sna-sub" href="/investors-canon/glossary.html">Glossary</a></li>
<li><a class="sna-sub" href="/investors-canon/explore.html">Explore the Canon</a></li>
<li><a class="sna-sub" href="/investors-canon/book.html" aria-current="page">Whole book, one page</a></li>
<li><a class="sna-sub" href="/investors-canon/android.html">Canon Android app</a></li>
<li><a class="sna-main" href="/investors-canon/first-purchase.html"><i class="sna-i" data-icon="flag" aria-hidden="true"></i>First Purchase</a></li>
<li><a class="sna-sub" href="/investors-canon/first-purchase-checklist.html">Pre-buy checklist</a></li>
<li><a class="sna-sub" href="/investors-canon/first-purchase-real-example.html">Real example</a></li>
</ul></section>
<section data-tone="rose"><h2>Research</h2><ul>
<li><a class="sna-main" href="/research/"><i class="sna-i" data-icon="chart" aria-hidden="true"></i>Company research</a></li>
<li><a class="sna-sub" href="/research/nabil-bank/">Nabil Bank</a></li>
<li><a class="sna-sub" href="/research/chilime-hydropower/">Chilime Hydropower</a></li>
<li><a class="sna-main" href="/investors-canon/canon-score-engine.html"><i class="sna-i" data-icon="gauge" aria-hidden="true"></i>Canon Score engine</a></li>
<li><a class="sna-sub" href="/investors-canon/formula-register.html">Formula register</a></li>
<li><a class="sna-sub" href="/investors-canon/research-lab.html">Research lab</a></li>
<li><a class="sna-sub" href="/investors-canon/how-the-canon-is-tested.html">How it is tested</a></li>
<li><a class="sna-sub" href="/investors-canon/what-is-proven.html">What is proven</a></li>
<li><a class="sna-sub" href="/investors-canon/nepal-fit-check.html">Nepal fit check</a></li>
<li><a class="sna-sub" href="/investors-canon/canon-and-the-world.html">Canon and the world</a></li>
</ul></section>
<section data-tone="sky"><h2>Listen &amp; watch</h2><ul>
<li><a class="sna-main" href="/radio/"><i class="sna-i" data-icon="radio" aria-hidden="true"></i>Nepal FM Radio</a></li>
<li><a class="sna-sub" href="/radio/links.html">Station links</a></li>
<li><a class="sna-sub" href="/radio/studio.html">Radio Studio app</a></li>
<li><a class="sna-sub" href="/app/versions/">Radio &amp; Patro app</a></li>
<li><a class="sna-main" href="/stream/"><i class="sna-i" data-icon="tv" aria-hidden="true"></i>Nepal Stream</a></li>
<li><a class="sna-sub" href="/stream/versions/">Stream versions</a></li>
<li><a class="sna-main" href="/video-player/"><i class="sna-i" data-icon="play" aria-hidden="true"></i>Nepal Video Player</a></li>
</ul></section>
<section data-tone="mint"><h2>Everyday tools</h2><ul>
<li><a class="sna-main" href="/patro/"><i class="sna-i" data-icon="calendar" aria-hidden="true"></i>Nepali Patro</a></li>
<li><a class="sna-sub" href="/patro/festivals/">All festivals</a></li>
<li><a class="sna-sub" href="/patro/culture/">Culture &amp; jatras</a></li>
<li><a class="sna-sub" href="/patro/news/">Nepali news</a></li>
<li><a class="sna-main" href="/flights/"><i class="sna-i" data-icon="plane" aria-hidden="true"></i>Nepal Flight Finder</a></li>
<li><a class="sna-main" href="/ganana/"><i class="sna-i" data-icon="calc" aria-hidden="true"></i>Ganana Calculator</a></li>
<li><a class="sna-sub" href="/ganana/scientific.html">Scientific calculator</a></li>
<li><a class="sna-main" href="/ask/"><i class="sna-i" data-icon="chat" aria-hidden="true"></i>Nepal Ask</a></li>
<li><a class="sna-main" href="/scanner/"><i class="sna-i" data-icon="scan" aria-hidden="true"></i>Nepal Scan</a></li>
<li><a class="sna-main" href="/print/"><i class="sna-i" data-icon="print" aria-hidden="true"></i>Nepal Print</a></li>
</ul></section>
<section data-tone="violet"><h2>Browser &amp; Android</h2><ul>
<li><a class="sna-main" href="/browser/"><i class="sna-i" data-icon="shield" aria-hidden="true"></i>Nepal Browser</a></li>
<li><a class="sna-sub" href="/browser/privacy-centre.html">Privacy Centre</a></li>
<li><a class="sna-sub" href="/browser/privacy.html">Browser privacy</a></li>
<li><a class="sna-sub" href="/browser/archive.html">Older versions</a></li>
<li><a class="sna-main" href="/battery/"><i class="sna-i" data-icon="battery" aria-hidden="true"></i>Battery Monitor</a></li>
<li><a class="sna-main" href="/budbridge/"><i class="sna-i" data-icon="buds" aria-hidden="true"></i>BudBridge</a></li>
<li><a class="sna-main" href="/glass-home/"><i class="sna-i" data-icon="grid" aria-hidden="true"></i>Glass Home Launcher</a></li>
<li><a class="sna-main" href="/ember/"><i class="sna-i" data-icon="flame" aria-hidden="true"></i>Ember Icons</a></li>
</ul></section>
<section data-tone="gold"><h2>About</h2><ul>
<li><a class="sna-main" href="/"><i class="sna-i" data-icon="person" aria-hidden="true"></i>Santosh Adhikari</a></li>
<li><a class="sna-sub" href="/#about">About me</a></li>
<li><a class="sna-sub" href="https://santoshkumaradhikari.com.np/cv-website/">Full CV</a></li>
<li><a class="sna-sub" href="https://santoshkumaradhikari.com.np/gosaikunda-website/">Gosaikunda Field Atlas</a></li>
<li><a class="sna-main" href="/#apps"><i class="sna-i" data-icon="apps" aria-hidden="true"></i>All apps</a></li>
<li><a class="sna-sub" href="/credits/">Credits &amp; licences</a></li>
<li><a class="sna-main" href="/#contact"><i class="sna-i" data-icon="mail" aria-hidden="true"></i>Contact</a></li>
</ul></section>
</div>
<p class="sna-none" hidden>No page matches. Try a shorter word.</p>
</div>
</details>
</div>
</nav>
<!-- public-site-navigation:end -->

<header class="site-header">
  <div class="wrap">
    <a class="brand" href="index.html">The Investor's <span>Canon</span></a>
    <nav class="header-links">
      <a href="index.html">Contents</a>
      <a href="framework.html">Framework</a>
      <a href="study-guide.html">Study Guide</a>
      <a href="first-purchase.html" title="Your first share purchase: an 8-step buying guide">First Purchase</a>
      <a href="glossary.html">Glossary</a>
      <a href="explore.html" class="is-explore">Explore</a>
      <a href="#site-menu" data-sna-open>All pages</a>
      <button type="button" class="nav-search-btn" aria-label="Search chapters and lessons">Search</button>
      <button type="button" class="nav-translate-btn notranslate" aria-pressed="false" aria-label="Read this page in Nepali (Google Translate)" title="Read this page in Nepali (Google Translate)">नेपाली</button>
    </nav>
  </div>
</header>

<main id="main" tabindex="-1">

  <div class="bk-hero">
    <h1>The Investor's Canon</h1>
    <p class="bk-note">
      The complete book on one page &mdash; all 121 chapters plus Case Study 64A and Checklist 64B ({n_ch} chapter pages) across four volumes,
      in reading order. Use your browser's Print command and choose
      <strong>Save as PDF</strong> to get the whole Canon as a single file.
    </p>
    <p class="bk-actions">
      <button type="button" class="btn btn-primary" data-print="">Save the whole book as PDF</button>
      <a class="btn btn-ghost" href="index.html">Back to Contents</a>
    </p>
    <p class="bk-note">
      This is a large document. Give the page a moment to finish laying out
      before printing, and expect the PDF to run to several hundred pages.
      Individual chapters can still be printed on their own from any chapter page.
    </p>
  </div>

  <nav class="bk-toc" aria-label="Table of contents">
    <ul>
      {toc}
    </ul>
  </nav>

{body}

</main>

<footer class="site-footer">
  <div class="wrap" style="max-width:920px;">
    Every chapter is published, and the Canon keeps being revised as Nepal's rules and data change. Have a question, correction, or a
    topic you want covered? Reach out via
    <a href="{domain}/">santoshkumaradhikari.com.np</a>.
    <p class="footer-disclaimer">Educational material only. The investors and families in this book's stories are examples, not real people. Nothing on this site is investment advice, a solicitation, or a
    recommendation to buy or sell any security. Markets carry risk &mdash; always do your own research and consult a
    licensed professional before acting.</p>
    <p class="copyright-line">&copy; <span class="copyright-year">2026</span> Santosh Kumar Adhikari. All rights reserved.</p>
  </div>
</footer>

<script>
  (function () {{
    var y = document.querySelector('.copyright-year');
    if (y) {{ y.textContent = new Date().getFullYear(); }}
    document.addEventListener('click', function (e) {{
      var el = e.target;
      while (el && el !== document) {{
        if (el.hasAttribute && el.hasAttribute('data-print')) {{ window.print(); return; }}
        el = el.parentNode;
      }}
    }});
  }})();
</script>
<script src="js/canon-charts.js" defer></script>
<script src="js/translate.js" defer></script>
<script src="js/search.js" defer></script>
<!-- Visitor counting: GoatCounter, no cookies (see /analytics.js) -->
<script src="/analytics.js" defer></script>
<script data-goatcounter="https://santoshcanon.goatcounter.com/count" async src="https://gc.zgo.at/count.js"></script>

</body>
</html>
"""


if __name__ == "__main__":
    main()
