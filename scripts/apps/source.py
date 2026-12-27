#!/usr/bin/env python3
"""Puts one app's update together: published source + checked repairs + fixes.patch. Usage: source.py APP OUTDIR (run in the repo)"""
import base64, hashlib, io, json, pathlib, subprocess, sys, tarfile, zipfile
HERE = pathlib.Path(__file__).resolve().parent
name, out = sys.argv[1], pathlib.Path(sys.argv[2]); app = json.loads((HERE / "apps.json").read_text())[name]; d = app["dir"]
W = pathlib.Path(".github/workflows")
PAYLOAD = {"portfolio-tools-repair-payload.b64": None, "portfolio-measurements-payload.b64": "e32107f72289d76cbcda16519132acb46b2d36f48d366593450b23faae6ce009"}
sha = lambda b: hashlib.sha256(b).hexdigest()
out.mkdir(parents=True)
def tree(commit):
    t = subprocess.run(["git", "archive", commit, d], capture_output=True, check=True).stdout
    tarfile.open(fileobj=io.BytesIO(t)).extractall(out, filter="data")
measured = name in ("battery", "budbridge")
f = "portfolio-measurements-payload.b64" if measured else "portfolio-tools-repair-payload.b64"
raw = base64.b64decode((W / f).read_bytes()); assert PAYLOAD[f] in (None, sha(raw)), "repair file changed"
z = zipfile.ZipFile(io.BytesIO(raw)); m = json.loads(z.read("manifest.json"))
if name == "battery": tree("7309b3337b3872e7d9da67246c7b6eb57b4fe392")
elif name == "budbridge":
    p = pathlib.Path("budbridge/BudBridge-0.2.7-Live-Battery-Source.zip").read_bytes()
    assert sha(p) == "403e1b092fce15230287018c62ac5cee786766e0587f087cdd047fbeb7eb6be4"
    s = zipfile.ZipFile(io.BytesIO(p)); assert all(n.startswith(d + "/") and ".." not in n for n in s.namelist()); s.extractall(out)
else: tree(m["base_commit"])
items = {d + "/" + k: v for k, v in m[d]["changes"].items()} if measured else {k: v for k, v in m["files"].items() if k.startswith(d + "/")}
assert items
for rel, i in sorted(items.items()):
    assert ".." not in rel; t = out / rel; data = z.read(rel)
    assert (sha(t.read_bytes()) if t.exists() else None) == i["old"] and sha(data) == i["new"], rel
    t.parent.mkdir(parents=True, exist_ok=True); t.write_bytes(data)
parts, cur = [], None                                  # only this app's part of the patch
for line in (HERE / "fixes.patch").read_text().splitlines(keepends=True):
    if line.startswith("--- new/"): cur = line.startswith("--- new/%s/" % d)
    if cur: parts.append(line)
if parts: subprocess.run(["patch", "-p1", "--batch", "--forward", "--fuzz=0", "-d", str(out)], input="".join(parts), text=True, check=True)
g = out / d / "app/build.gradle"; s = g.read_text()
def sub(a, b):
    global s
    assert s.count(a) == 1, a; s = s.replace(a, b)
if name == "battery": sub("versionCode 10", "versionCode 11"); sub("versionName '0.2.8'", "versionName '0.2.9'")
if name == "budbridge": sub("versionCode 14", "versionCode 15"); sub("'0.2.7-live-battery' : '0.2.7'", "'0.2.8-live-battery' : '0.2.8'"); sub("'BudBridge 0.2.7'", "'BudBridge 0.2.8'")
assert "versionCode %d\n" % app["code"] in s and "'%s'" % app["version"] in s; g.write_text(s)
print(name, app["version"], len(items), "repaired files,", sum(p.startswith("+++ ") for p in parts), "with further fixes")
