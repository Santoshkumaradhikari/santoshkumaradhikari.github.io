#!/usr/bin/env python3
"""Builds Nepal Ask's offline data from the website's own files.

Run from the repository root:  python3 ask-app/tools/build-assets.py

  investors-canon/data/glossary-terms.json  ->  ask-app/app/src/main/assets/glossary.json
  patro/data.js                             ->  ask-app/app/src/main/assets/patro.json

facts.json (general and Nepal facts) is written by hand and is not touched here.
Re-run this whenever the glossary or the Patro data changes.
"""
import json
import os
import sys

ROOT = os.getcwd()
OUT = os.path.join(ROOT, "ask-app", "app", "src", "main", "assets")


def glossary():
    terms = json.load(open(os.path.join(ROOT, "investors-canon", "data", "glossary-terms.json"), encoding="utf-8"))
    keep = []
    for t in terms:
        keep.append({k: t.get(k, "") for k in ("id", "term", "full", "nepali", "definition", "example")})
    json.dump(keep, open(os.path.join(OUT, "glossary.json"), "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    return len(keep)


def patro():
    src = open(os.path.join(ROOT, "patro", "data.js"), encoding="utf-8").read()
    pd = json.loads(src[src.index("{"):src.rindex("}") + 1])
    out = {
        "D0": pd["D0"], "Y0": pd["Y0"], "Y1": pd["Y1"], "ML": pd["ML"], "TI": pd["TI"],
        # Festivals: [key, English name, Nepali name, type]; EV: day offsets (delta-coded) and festival indexes.
        "FE": [f[:4] for f in pd["FE"]], "EV": pd["EV"],
    }
    json.dump(out, open(os.path.join(OUT, "patro.json"), "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    return pd["Y0"], pd["Y1"], len(pd["FE"])


if __name__ == "__main__":
    if not os.path.isdir(os.path.join(ROOT, "patro")):
        sys.exit("Run this from the repository root.")
    os.makedirs(OUT, exist_ok=True)
    print("glossary terms:", glossary())
    print("patro years, festivals:", patro())
