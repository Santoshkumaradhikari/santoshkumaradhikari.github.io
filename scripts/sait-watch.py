#!/usr/bin/env python3
"""
Watches the Nepal Panchang Nirnayak Bikas Samiti website (npns.gov.np) for new muhurta / saait files
(wedding, bratabandha and other auspicious dates).

NPNS publishes these as pages, PDFs or scanned images, not as data, so they cannot be copied automatically
without mistakes. This script therefore:
  1. opens the NPNS pages in a real browser (Playwright), so pages filled by scripts are seen too,
  2. lists every PDF or picture attached to them, and remembers which ones it has already seen,
  3. reads the text of new files (OCR for scans, in Nepali) and saves it in sait-watch/ for checking,
  4. picks out lines that look like wedding or bratabandha dates into sait-watch/draft-<file>.json,
  5. opens a GitHub issue "New NPNS saait file", so the dates can be checked and added to patro/sait.json.

The Patro only shows dates from patro/sait.json, after they have been checked against the official file.
Nothing from NPNS is copied onto the website: only links, fingerprints and the checked dates (facts).
"""
import hashlib, json, os, re, subprocess, sys, tempfile, urllib.parse, urllib.request
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "sait-watch")
SEEN = os.path.join(OUT, "seen.json")
UA = "NepaliPatroSaaitWatch/1.0 (+https://santoshkumaradhikari.com.np/patro/)"
PAGES = ["https://npns.gov.np/", "https://npns.gov.np/pages/moments-9", "https://npns.gov.np/category/notices",
         "https://npns.gov.np/category/publications", "https://npns.gov.np/category/useful-information"]
WORDS = re.compile(r"(मुहूर्त|मुहुर्त|साइत|साईत|विवाह|बिबाह|व्रतबन्ध|ब्रतबन्ध|पञ्चाङ्ग|पञ्चांग|पात्रो)")
FILE = re.compile(r"\.(pdf|jpe?g|png|webp)(\?|$)", re.I)
CHROME = re.compile(r"(Emblem_of_Nepal|Nepal-flag|topbg_|/static/)", re.I)
MONTHS = ["बैशाख|वैशाख", "जेठ|जेष्ठ|ज्येष्ठ", "असार|आषाढ", "साउन|श्रावण", "भदौ|भाद्र", "असोज|आश्विन", "कात्तिक|कार्तिक", "मंसिर|मङ्सिर|मार्गशीर्ष", "पुस|पौष", "माघ", "फागुन|फाल्गुन", "चैत|चैत्र"]
DIG = str.maketrans("०१२३४५६७८९", "0123456789")


def log(*a):
    print("[saait]", *a, flush=True)


def links_from_pages():
    """Open each page in a browser and collect file links and links to further NPNS pages about saait."""
    from playwright.sync_api import sync_playwright
    files, more = {}, set()
    with sync_playwright() as p:
        b = p.chromium.launch()
        pg = b.new_page(user_agent=UA)
        queue, done = list(PAGES), set()
        while queue and len(done) < 25:
            u = queue.pop(0)
            if u in done:
                continue
            done.add(u)
            try:
                pg.goto(u, timeout=60000, wait_until="networkidle")
            except Exception as e:
                log("could not open", u, e)
                continue
            items = pg.eval_on_selector_all("a[href], img[src], iframe[src], embed[src], object[data]",
                "els => els.map(e => [e.href || e.src || e.data || '', (e.innerText || e.alt || e.title || '').trim().slice(0, 200)])")
            title = pg.title()
            for href, text in items:
                if not href or CHROME.search(href):
                    continue
                if FILE.search(href):
                    files.setdefault(href, {"page": u, "text": text or title})
                elif "npns.gov.np" in href and WORDS.search(text or "") and href not in done:
                    queue.append(href)
        b.close()
    return files


def download(url):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read(40_000_000)


def ocr(path, kind):
    """Text of a PDF (its own text if any, otherwise OCR of each page) or of a picture (OCR), in Nepali and English."""
    try:
        if kind == "pdf":
            t = subprocess.run(["pdftotext", "-layout", path, "-"], capture_output=True, text=True, timeout=300).stdout
            if len(t.strip()) > 200:
                return t
            d = tempfile.mkdtemp()
            subprocess.run(["pdftoppm", "-r", "250", "-png", path, os.path.join(d, "p")], check=True, timeout=600)
            out = []
            for f in sorted(os.listdir(d)):
                out.append(subprocess.run(["tesseract", os.path.join(d, f), "-", "-l", "nep+hin+eng"], capture_output=True, text=True, timeout=600).stdout)
            return "\n".join(out)
        return subprocess.run(["tesseract", path, "-", "-l", "nep+hin+eng"], capture_output=True, text=True, timeout=600).stdout
    except Exception as e:
        log("could not read", path, e)
        return ""


def draft(text):
    """Lines that name a month and a day under a wedding or bratabandha heading. A draft only: always checked by a person."""
    out, kind = {"bibaha": [], "bratabandha": []}, None
    for line in text.splitlines():
        l = line.strip()
        if re.search(r"विवाह|बिबाह", l):
            kind = "bibaha"
        elif re.search(r"व्रतबन्ध|ब्रतबन्ध|उपनयन", l):
            kind = "bratabandha"
        if not kind:
            continue
        for mi, mp in enumerate(MONTHS):
            for m in re.finditer(r"(" + mp + r")\s*[:\-–]?\s*([०-९0-9 ,\.\-–]+)", l):
                for d in re.findall(r"[०-९0-9]{1,2}", m.group(2)):
                    d = int(d.translate(DIG))
                    if 1 <= d <= 32:
                        out[kind].append([mi + 1, d])
    return out


def main():
    os.makedirs(os.path.join(OUT, "text"), exist_ok=True)
    seen = {}
    if os.path.exists(SEEN):
        seen = json.load(open(SEEN, encoding="utf-8"))
    files = links_from_pages()
    log("files found:", len(files))
    new = []
    for url, meta in files.items():
        if url in seen:
            continue
        try:
            data = download(url)
        except Exception as e:
            log("download failed", url, e)
            continue
        h = hashlib.sha256(data).hexdigest()[:16]
        kind = "pdf" if url.lower().split("?")[0].endswith(".pdf") or data[:4] == b"%PDF" else "image"
        with tempfile.NamedTemporaryFile(suffix=".pdf" if kind == "pdf" else ".img", delete=False) as tf:
            tf.write(data)
            tmp = tf.name
        text = ocr(tmp, kind)
        os.unlink(tmp)
        about = (meta["text"] + " " + text[:3000])
        rec = {"url": url, "page": meta["page"], "title": meta["text"][:200], "sha": h, "kind": kind,
               "found": datetime.now(timezone.utc).strftime("%Y-%m-%d"), "about_saait": bool(WORDS.search(about))}
        seen[url] = rec
        if text.strip():
            open(os.path.join(OUT, "text", h + ".txt"), "w", encoding="utf-8").write(text)
        if rec["about_saait"]:
            d = draft(text)
            json.dump({"source": url, "found": rec["found"], "draft": d, "note": "Draft read by OCR. Check every date against the official file before adding it to patro/sait.json."},
                      open(os.path.join(OUT, "draft-" + h + ".json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
            new.append(rec)
    json.dump(seen, open(SEEN, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    if new and os.environ.get("GH_TOKEN"):
        body = "New files on npns.gov.np that may list auspicious dates (saait):\n\n" + "\n".join(
            f"- {r['title'] or 'file'}: {r['url']} (found on {r['page']}; text in sait-watch/text/{r['sha']}.txt; draft in sait-watch/draft-{r['sha']}.json)" for r in new) \
            + "\n\nCheck the dates against the official file, then add them to patro/sait.json. The Patro shows only checked dates."
        subprocess.run(["gh", "issue", "create", "--title", "New NPNS saait file found", "--body", body], check=False)
    log("new saait-looking files:", len(new))


if __name__ == "__main__":
    main()
