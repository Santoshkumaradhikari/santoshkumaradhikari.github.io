#!/usr/bin/env python3
"""Make app/src/main/assets/patro.txt from the website's patro/data.js (same calendar as /patro/).

Format, one item per line:
  1 first BS year   2 AD date of its Baisakh 1   3 month lengths (digit + 29, 12 per year)
  4 source per year (p/o = published tables, c = calculated)   5 tithi at Kathmandu sunrise per day (A=1 .. d=30)
  6 lunar months: delta-day,name,adhik triples   7 festival days: delta-day,festival index pairs
  then one festival per line: key TAB english TAB nepali TAB type TAB description
Run from ganana-app/:  python3 tools/gendata.py ../patro/data.js app/src/main/assets/patro.txt
"""
import json, sys
src, out = sys.argv[1], sys.argv[2]
s = open(src, encoding="utf-8").read()
d = json.loads(s[s.index("{"):s.rindex("}") + 1])
lines = [str(d["Y0"]), d["D0"], d["ML"], d["SRC"], d["TI"],
         ",".join(map(str, d["LM"])), ",".join(map(str, d["EV"]))]
for f in d["FE"]:
    desc = (f[4] or "").replace("\t", " ").replace("\n", " ")
    lines.append("\t".join([f[0], f[1], f[2], f[3], desc]))
open(out, "w", encoding="utf-8").write("\n".join(lines) + "\n")
print("wrote", out, len(d["FE"]), "festivals")
