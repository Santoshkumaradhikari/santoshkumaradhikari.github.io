"""FT-3 blind input archive, separate from registered program. No outcomes.
For a finished sizing month, archive all source CSV rows dated on or before
the independently confirmed final market date. Do not calculate eligibility,
position sizes, stress status, or exits. Keep original source commit ID.
"""
import argparse
import csv
import datetime as dt
import hashlib
import json
from pathlib import Path
import re
import tempfile
import os

MONTHS = {(2026, 12)} | {(2027, m) for m in range(1, 12)}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def archive(src, out, cutoff, commit, now=None):
    now = now or dt.date.today()
    if (cutoff.year, cutoff.month) not in MONTHS:
        raise ValueError("Not an FT-3 sizing month")
    if (now.year, now.month) <= (cutoff.year, cutoff.month):
        raise ValueError("Sizing month has not ended")
    if not re.fullmatch(r"[0-9a-f]{40}", commit):
        raise ValueError("Provide full source commit SHA")
    if out.exists():
        raise FileExistsError("Refusing to overwrite a locked archive")
    files = sorted(src.glob("*.csv"))
    if not files:
        raise ValueError("No source CSV files")
    out.parent.mkdir(parents=True, exist_ok=True)
    # Stage atomically on the same filesystem; reject missing/ambiguous data.
    with tempfile.TemporaryDirectory(dir=out.parent) as stage:
        folder = Path(stage)/"archive"
        folder.mkdir()
        manifest = {"sizing_cutoff": cutoff.isoformat(), "source_commit": commit,
                    "scope": "input rows through cutoff only; no outcome calculations",
                    "files": {}}
        for source in files:
            # The input tree must be a verified source checkout, not a link.
            if source.is_symlink():
                raise ValueError(f"Linked input: {source.name}")
            target = folder/source.name
            count = 0
            with source.open(encoding="utf-8-sig", newline="") as i, target.open("w", encoding="utf-8", newline="") as o:
                reader = csv.DictReader(i)
                names = reader.fieldnames
                if not names or "published_date" not in names or len(set(names)) != len(names):
                    raise ValueError(f"Invalid source schema: {source.name}")
                writer = csv.DictWriter(o, fieldnames=names, lineterminator="\n")
                writer.writeheader()
                for row in reader:
                    if None in row or any(v is None for v in row.values()):
                        raise ValueError(f"Malformed row: {source.name}")
                    date = dt.date.fromisoformat(row["published_date"])
                    if date <= cutoff:
                        writer.writerow(row)
                        count += 1
            if count:
                manifest["files"][source.name] = {"rows": count, "sha256": sha(target.read_bytes())}
            else:
                target.unlink()
        if not manifest["files"]:
            raise ValueError("No rows on or before cutoff")
        (folder/"manifest.json").write_text(json.dumps(manifest, sort_keys=True, indent=2)+"\n")
        os.rename(folder, out)
    return out/"manifest.json"


def self_test():
    with tempfile.TemporaryDirectory() as temp:
        root = Path(temp)
        src = root/"src"; src.mkdir()
        (src/"A.csv").write_text("published_date,close,traded_amount\n2026-12-29,30,20\n2027-01-01,999,888\n")
        (src/"B.csv").write_text("published_date,close,traded_amount\n2027-01-01,999,888\n")
        cutoff=dt.date(2026,12,31); now=dt.date(2027,1,1); fake="a"*40
        path=archive(src,root/"archive",cutoff,fake,now)
        manifest=json.loads(path.read_text())
        assert list(manifest["files"])==["A.csv"]
        assert "999" not in (path.parent/"A.csv").read_text()
        assert manifest["files"]["A.csv"]["rows"]==1
        for output, date, commit in [(root/"archive",now,fake),(root/"early",cutoff,fake),(root/"bad",now,"short")]:
            try: archive(src,output,cutoff,commit,date)
            except (ValueError, FileExistsError): pass
            else: raise AssertionError("Unsafe archive accepted")
        print("FT-3 input archive: synthetic cutoff, future-row exclusion, source ID and overwrite checks passed")


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--self-test",action="store_true")
    p.add_argument("--source",type=Path); p.add_argument("--output",type=Path)
    p.add_argument("--cutoff",type=dt.date.fromisoformat); p.add_argument("--commit")
    a=p.parse_args()
    if a.self_test:
        self_test()
    elif all([a.source,a.output,a.cutoff,a.commit]):
        print("Input-only archive created:", archive(a.source,a.output,a.cutoff,a.commit))
    else:
        p.error("Provide source, output, cutoff and commit; confirm official last market day externally")


if __name__=="__main__":
    main()
