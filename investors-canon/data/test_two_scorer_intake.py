#!/usr/bin/env python3
"""Synthetic CLI integration tests. No real bank scores or evidence."""
import csv, pathlib, shutil, subprocess, sys, tempfile
HERE = pathlib.Path(__file__).resolve().parent
S = HERE / "two_scorer_agreement.py"
T = HERE / "two-scorer-form-record-2.csv"
with T.open(encoding="utf-8-sig", newline="") as f:
    reader=csv.DictReader(f); F=reader.fieldnames; template=list(reader)
assert len(template)==323 and len({(x["bank"],x["check"]) for x in template})==323
count=0
def run(a,b):
    return subprocess.run([sys.executable,str(S),str(a),str(b)],capture_output=True,text=True)
def write(path, rows, fields=F):
    with path.open("w",newline="",encoding="utf-8-sig") as f:
        w=csv.DictWriter(f,fieldnames=fields);w.writeheader();w.writerows(rows)
def fresh():
    out=[]
    for i, t in enumerate(template):
        r=dict(t)
        if r["check"]=="cap":r["cap_applies_yes_no"]="yes" if r["bank"]=="ADBL" else "no"
        else:
            r["points"]=str(int(r["max_points"]) if i%2 else 0)
            r["reason_and_page"]="Invented row for a synthetic test (not an actual source)"
        out.append(r)
    return out
def require_reject(a,b,match):
    global count
    p=run(a,b)
    assert p.returncode!=0 and match.lower() in p.stderr.lower(),(match,p.stdout,p.stderr)
    assert "Average gap between totals" not in p.stdout
    count+=1
with tempfile.TemporaryDirectory() as tmp:
    d=pathlib.Path(tmp); a=d/"first.csv"; b=d/"second.csv"
    x=fresh();write(a,x);write(b,x)
    r=run(a,b);assert r.returncode==0 and "323 entries per form" in r.stdout
    assert "Average gap between totals: 0.0 points." in r.stdout
    count+=1
    # A different cap is retained, never silently harmonised.
    y=fresh();next(r for r in y if r["bank"]=="ADBL" and r["check"]=="cap")["cap_applies_yes_no"]="no"
    write(b,y);r=run(a,b);assert r.returncode==0 and "only one applied the 54 cap" in r.stdout;count+=1
    # Both forms share an omission, including an entire bank plus a check.
    y=[r for r in fresh() if r["bank"]!="ADBL" and r["check"]!="capital"]
    write(a,y);write(b,y);require_reject(a,b,"missing 35 canonical entries")
    write(a,fresh())
    for field,value,match in [
        ("max_points","9","maximum must equal"),
        ("max_points","inf","maximum must equal"),
        ("points","NaN","points must be finite"),
        ("points","inf","points must be finite"),
        ("points","-1","points must be finite"),
        ("points","100","points must be finite"),
        ("points","","missing/not numeric"),
        ("reason_and_page","  ","reason/source/page"),
        ("check","other","unexpected bank or check"),
        ("bank","BAD","unexpected bank or check"),
        ("name","different","check name"),
        ("cap_applies_yes_no","yes","cap decision belongs"),
    ]:
        y=fresh();y[0][field]=value;write(b,y);require_reject(a,b,match)
    y=fresh();y[0]["reason_and_page"]="missing — invented missing-data disposition";write(b,y)
    assert run(a,b).returncode==0;count+=1
    for field,value,match in [("cap_applies_yes_no","","write yes or no"),("cap_applies_yes_no","maybe","write yes or no"),("points","0","cap row must not contain"),("max_points","54","cap row must not contain")]:
        y=fresh();next(r for r in y if r["check"]=="cap")[field]=value;write(b,y);require_reject(a,b,match)
    for check in ["roe","cap"]:
        y=fresh();y.append(dict(next(r for r in y if r["check"]==check)));write(b,y);require_reject(a,b,"duplicate entry")
    y=fresh();y.remove(next(r for r in y if r["check"]=="cap"));write(b,y);require_reject(a,b,"missing 1 canonical entries")
    y=fresh();write(b,y,fields=F[::-1]);require_reject(a,b,"header")
    y=fresh();write(b,y);s=b.read_text(encoding="utf-8-sig");b.write_text(s.replace("\n","\n",1)+",extra,columns\n");require_reject(a,b,"wrong number of columns")
    write(b,fresh())
    # Canonical file is pinned: a copied script refuses a changed or absent template.
    copy=d/S.name;shutil.copyfile(S,copy);tt=d/T.name
    for data in [None,T.read_bytes()+b"\n"]:
        if data is not None:tt.write_bytes(data)
        p=subprocess.run([sys.executable,str(copy),str(a),str(b)],capture_output=True,text=True)
        assert p.returncode!=0 and ("Missing canonical" if data is None else "fingerprint differs") in p.stderr;count+=1
print(f"{count} synthetic CLI intake checks passed; not a real scoring run.")
