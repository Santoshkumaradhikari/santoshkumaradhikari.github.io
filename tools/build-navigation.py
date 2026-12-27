#!/usr/bin/env python3
"""Put the same site-wide menu on every public page.

Edit MENU below, then run:   python3 tools/build-navigation.py
Check without writing:       python3 tools/build-navigation.py --check

build.py runs this too, so new pages get the menu on the next push.
Looks live in site-navigation.css, behaviour in site-navigation.js.
"""
from html import escape
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parent.parent
SITE = "https://santoshkumaradhikari.com.np"   # for the parts kept in other repositories
VERSION = "2"          # raise this when site-navigation.css or .js changes

# (label, address, icon) is a main link. (label, address) is a smaller link under it.
MENU = (
    ("Investing", "gold", (
        ("The Investor’s Canon", "/investors-canon/", "book"),
        ("Framework", "/investors-canon/framework.html"),
        ("Study guide", "/investors-canon/study-guide.html"),
        ("Glossary", "/investors-canon/glossary.html"),
        ("Explore the Canon", "/investors-canon/explore.html"),
        ("Whole book, one page", "/investors-canon/book.html"),
        ("Canon Android app", "/investors-canon/android.html"),
        ("First Purchase", "/investors-canon/first-purchase.html", "flag"),
        ("Pre-buy checklist", "/investors-canon/first-purchase-checklist.html"),
        ("Real example", "/investors-canon/first-purchase-real-example.html"),
    )),
    ("Research", "rose", (
        ("Company research", "/research/", "chart"),
        ("Nabil Bank", "/research/nabil-bank/"),
        ("Chilime Hydropower", "/research/chilime-hydropower/"),
        ("Canon Score engine", "/investors-canon/canon-score-engine.html", "gauge"),
        ("Formula register", "/investors-canon/formula-register.html"),
        ("Research lab", "/investors-canon/research-lab.html"),
        ("How it is tested", "/investors-canon/how-the-canon-is-tested.html"),
        ("What is proven", "/investors-canon/what-is-proven.html"),
        ("Nepal fit check", "/investors-canon/nepal-fit-check.html"),
        ("Canon and the world", "/investors-canon/canon-and-the-world.html"),
    )),
    ("Listen & watch", "sky", (
        ("Nepal FM Radio", "/radio/", "radio"),
        ("Station links", "/radio/links.html"),
        ("Radio Studio app", "/radio/studio.html"),
        ("Radio & Patro app", "/app/versions/"),
        ("Nepal Stream", "/stream/", "tv"),
        ("Stream versions", "/stream/versions/"),
        ("Nepal Video Player", "/video-player/", "play"),
    )),
    ("Everyday tools", "mint", (
        ("Nepali Patro", "/patro/", "calendar"),
        ("All festivals", "/patro/festivals/"),
        ("Culture & jatras", "/patro/culture/"),
        ("Nepali news", "/patro/news/"),
        ("Nepal Flight Finder", "/flights/", "plane"),
        ("Ganana Calculator", "/ganana/", "calc"),
        ("Scientific calculator", "/ganana/scientific.html"),
        ("Nepal Ask", "/ask/", "chat"),
        ("Nepal Scan", "/scanner/", "scan"),
        ("Nepal Print", "/print/", "print"),
    )),
    ("Browser & Android", "violet", (
        ("Nepal Browser", "/browser/", "shield"),
        ("Privacy Centre", "/browser/privacy-centre.html"),
        ("Browser privacy", "/browser/privacy.html"),
        ("Older versions", "/browser/archive.html"),
        ("Battery Monitor", "/battery/", "battery"),
        ("BudBridge", "/budbridge/", "buds"),
        ("Glass Home Launcher", "/glass-home/", "grid"),
        ("Ember Icons", "/ember/", "flame"),
    )),
    ("About", "gold", (
        ("Santosh Adhikari", "/", "person"),
        ("Strengths", "/#strengths"),
        ("Background", "/#background"),
        ("Projects & writing", "/#work"),
        ("Full CV", SITE + "/cv-website/"),
        ("Gosaikunda Field Atlas", SITE + "/gosaikunda-website/"),
        ("All apps", "/#apps", "apps"),
        ("Credits & licences", "/credits/"),
        ("Contact", "/#contact", "mail"),
    )),
)
# Shown in the bar itself on wide screens.
QUICK = (("Canon", "/investors-canon/"), ("Research", "/research/"), ("Radio", "/radio/"),
         ("Patro", "/patro/"), ("Flights", "/flights/"), ("Browser", "/browser/"))
# The "you are here" link next to the site name: longest matching address wins.
HUBS = {
    "/investors-canon/": "The Investor’s Canon", "/research/": "Company research",
    "/radio/": "Nepal FM Radio", "/radio-web/": "Nepal FM Radio", "/app/": "Radio & Patro app",
    "/stream/": "Nepal Stream", "/video-player/": "Nepal Video Player", "/patro/": "Nepali Patro",
    "/flights/": "Nepal Flight Finder", "/ganana/": "Ganana Calculator", "/ask/": "Nepal Ask",
    "/scanner/": "Nepal Scan", "/print/": "Nepal Print", "/browser/": "Nepal Browser",
    "/battery/": "Battery Monitor", "/budbridge/": "BudBridge", "/glass-home/": "Glass Home Launcher",
    "/ember/": "Ember Icons", "/credits/": "Credits & licences",
}
HUB_HOME = {"/radio-web/": "/radio/", "/app/": "/app/versions/"}

# Not public pages: source code, app shells, design samples, Google's check file.
SKIP_DIRS = {"android-app", "stream-repo", "radio-patro-app", "browser-app", "sait-watch", "radio-expo-app",
             "video-player-web-app", "video-player-web", "ask-app", "airpods-app", "battery-app", "ganana-app",
             "flight-finder-app", "patro-studio-app", "canon-android", "theme-app", "signing-kits", "tools"}
SKIP = {"app/inapp.html", "stream/welcome/index.html", "investors-canon/app/index.html",
        "googleac56e58fd6b87728.html"}

PRE, POST = "<!-- public-site-navigation:start -->", "<!-- public-site-navigation:end -->"
BLOCK = re.compile(re.escape(PRE) + ".*?" + re.escape(POST), re.S)
REFS = (f'<link rel="stylesheet" href="/site-navigation.css?v={VERSION}">\n'
        f'<script src="/site-navigation.js?v={VERSION}" defer></script>\n')
OLD_REFS = re.compile(r'<link rel="stylesheet" href="/site-navigation\.css(?:\?v=\w+)?">\s*'
                      r'<script src="/site-navigation\.js(?:\?v=\w+)?" defer></script>\n?')
INLINE = re.compile(r"<style data-sna>.*?</style>\s*<script data-sna-code>.*?</script>\n?", re.S)
SKIPLINK = re.compile(r'\s*(?:<!--[^>]*-->\s*)*<a\b(?=[^>]*\bhref\s*=\s*["\']#)[^>]*>\s*Skip\b[^<]*</a>', re.I)
HOME_ICON = ('<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">'
             '<path d="m3 10 9-7 9 7v10H3z"/><path d="M9 20v-7h6v7"/></svg>')


def link(label, href, here, cls="", icon=""):
    on = ' aria-current="page"' if href == here else ""
    cls = f' class="{cls}"' if cls else ""
    pic = f'<i class="sna-i" data-icon="{icon}" aria-hidden="true"></i>' if icon else ""
    return f'<a{cls} href="{escape(href)}"{on}>{pic}{escape(label)}</a>'


def hub(here):
    found = [h for h in HUBS if here.startswith(h)]
    return max(found, key=len) if found else None


def bar(here):
    h = hub(here)
    crumb = ""
    if h:
        crumb = '<span class="sna-here">' + link(HUBS[h], HUB_HOME.get(h, h), here) + "</span>\n"
    quick = []
    for label, href in QUICK:
        a = link(label, href, here)
        quick.append(a.replace("<a ", '<a class="is-section" ', 1) if h == href else a)
    groups = []
    for title, tone, links in MENU:
        rows = "\n".join(f'<li>{link(l[0], l[1], here, "sna-main" if len(l) == 3 else "sna-sub", l[2] if len(l) == 3 else "")}</li>'
                         for l in links)
        groups.append(f'<section data-tone="{tone}"><h2>{escape(title)}</h2><ul>\n{rows}\n</ul></section>')
    return f'''{PRE}
<nav class="sna sna-bar" id="site-menu" aria-label="Site-wide navigation">
<div class="sna-bar-inner">
<a class="sna-overview" href="/">{HOME_ICON}<span>Santosh Adhikari</span></a>
{crumb}<div class="sna-quick">{"".join(quick)}</div>
<details data-sna-group><summary class="sna-trigger">Menu</summary>
<div class="sna-panel">
<p class="sna-find" hidden><input type="search" placeholder="Find a page" aria-label="Find a page in the menu" autocomplete="off"></p>
<div class="sna-groups">
{chr(10).join(groups)}
</div>
<p class="sna-none" hidden>No page matches. Try a shorter word.</p>
</div>
</details>
</div>
</nav>
{POST}'''


def address(p):
    s = p.as_posix()
    return "/" + (s[:-10] if s.endswith("index.html") else s)


# ---- second menus: keep a section's own links, drop the ones now in the shared menu ----
SHARED = ("/radio/", "/patro/", "/stream/", "/browser/", "/battery/", "/budbridge/", "/investors-canon/",
          "/ember/", "/ganana/", "/ask/", "https://santoshkumaradhikari.com.np/", "{domain}/", "/")
ALL_PAGES = '<a href="#site-menu" data-sna-open>All pages</a>'


def drop(nav, keep=()):
    for href in SHARED:
        if href not in keep:
            nav = re.sub(r'[ \t]*<a\b[^>]*\bhref="' + re.escape(href) + r'"[^>]*>.*?</a>[ \t]*\n?', "", nav, flags=re.S)
    return nav


def tidy(t, here):
    if here.startswith("/patro/festival"):
        links = "".join(link(l, h, here) for l, h in (("Calendar", "/patro/"), ("All festivals", "/patro/festivals/"),
                                                      ("Culture & jatras", "/patro/culture/"), ("News", "/patro/news/")))
        return re.sub(r'<nav class="t">.*?</nav>', lambda _: f'<nav class="t" aria-label="Nepali Patro">{links}</nav>', t, count=1, flags=re.S)
    if here == "/patro/":
        return re.sub(r'<nav class="nav" aria-label="Main Navigation">.*?</nav>',
                      lambda m: drop(m[0], ("/patro/",)), t, count=1, flags=re.S)
    if 'class="header-links"' in t:
        def canon(m):
            nav = drop(m[0])
            if "data-sna-open" not in nav:
                nav = re.sub(r"(\n[ \t]*)(<button|</nav>)", lambda x: f"\n      {ALL_PAGES}{x[1]}{x[2]}", nav, count=1)
            return nav
        return re.sub(r'<nav class="header-links">.*?</nav>', canon, t, count=1, flags=re.S)
    if here == "/404.html" or here.startswith("/research/"):
        def site(m):
            nav = drop(m[0], ("/investors-canon/",))
            return re.sub(r'\s*<a\b[^>]*href="/#(?:apps|contact)"[^>]*>.*?</a>', "", nav).replace('class="nav-more" ', "")
        return re.sub(r'<nav class="site-nav" id="siteNav".*?</nav>', site, t, count=1, flags=re.S)
    if here in ("/battery/", "/budbridge/"):
        return re.sub(r'\s*<nav aria-label="Projects">.*?</nav>', "", t, count=1, flags=re.S)
    if here == "/":
        nav = '''<nav class="site-nav" id="siteNav" aria-label="On this page">
      <a href="#home" data-nav-link>Home</a>
      <a href="#explore" data-nav-link class="nav-explore">Explore</a>
      <a href="#apps" data-nav-link>Apps</a>
      <a href="#strengths" data-nav-link>Strengths</a>
      <a href="#background" data-nav-link>Background</a>
      <a href="#work" data-nav-link>Work</a>
      <a href="#contact" data-nav-link>Contact</a>
    </nav>'''
        return re.sub(r'<nav class="site-nav(?: sna)?" id="siteNav".*?</nav>', lambda _: nav, t, count=1, flags=re.S)
    # pages whose second menu only repeated the shared one
    return re.sub(r'<nav class="t"(?: aria-label="(?:Site navigation|Website)")?>(?:<a\b[^>]*>[^<]*</a>)+</nav>\n?', "", t, count=1)


def apply(t, here):
    body = re.search(r"<body(?:\s[^>]*)?>", t, re.I)
    if not body:
        return None
    if BLOCK.search(t):
        t = BLOCK.sub(lambda _: bar(here), t, count=1)
    else:
        at = body.end()
        cut = SKIPLINK.match(t, at)
        at = cut.end() if cut else at
        t = t[:at] + "\n" + bar(here) + "\n" + t[at:]
    t = INLINE.sub("", OLD_REFS.sub("", t))
    policy = re.search(r'http-equiv="Content-Security-Policy" content="([^"]*)"', t)
    if policy and "script-src 'self'" not in policy[1]:
        # this page refuses every outside file, so it carries its own copy
        css, js = ((ROOT / f"site-navigation.{x}").read_text(encoding="utf-8") for x in ("css", "js"))
        head = f"<style data-sna>{css}</style>\n<script data-sna-code>document.addEventListener('DOMContentLoaded',()=>{{{js}}});</script>\n"
    else:
        head = REFS
    end = (re.search(r"</head\s*>", t, re.I) or re.search(r"<body(?:\s[^>]*)?>", t, re.I)).start()
    t = t[:end] + head + t[end:]
    if policy and "img-src" not in policy[1]:
        t = t.replace('class="sna sna-bar"', 'class="sna sna-bar sna-plain"', 1)
    return tidy(t, here)


def check_links():
    seen = set()
    for _, _, links in MENU:
        for l in links:
            path, _, anchor = l[1].partition("#")
            if l[1] in seen:
                raise SystemExit(f"build-navigation: {l[1]} is in the menu twice")
            seen.add(l[1])
            if path.startswith(SITE):
                continue
            p = ROOT / (path.lstrip("/") + ("index.html" if path.endswith("/") else ""))
            if not p.is_file() or (anchor and f'id="{anchor}"' not in p.read_text(encoding="utf-8")):
                raise SystemExit(f"build-navigation: menu link {l[1]} does not lead anywhere")


def pages():
    out = subprocess.check_output(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard", "*.html"], cwd=ROOT).decode()
    for s in sorted(set(out.split("\0"))):
        p = Path(s)
        if (not s or s in SKIP or p.parts[0] in SKIP_DIRS or not (ROOT / p).is_file()
                or re.search(r"preview|studio-design", p.name, re.I)):
            continue
        yield p


def main():
    check_links()
    check, total, changed = "--check" in sys.argv, 0, []
    for p in pages():
        old = (ROOT / p).read_text(encoding="utf-8")
        new = apply(old, address(p))
        if new is None:
            print(f"  ! no <body>, left alone: {p}")
            continue
        total += 1
        if new != old:
            changed.append(p)
            if not check:
                (ROOT / p).write_text(new, encoding="utf-8")
    # the template that makes book.html
    p = Path("tools/build-book.py")
    old = (ROOT / p).read_text(encoding="utf-8")
    new = apply(old, "/investors-canon/book.html")
    if new != old:
        changed.append(p)
        if not check:
            compile(new, str(p), "exec")
            (ROOT / p).write_text(new, encoding="utf-8")
    print(f"  ✓ navigation: {total} pages carry the menu, {len(changed)} {'need updating' if check else 'updated'}")
    if check and changed:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
