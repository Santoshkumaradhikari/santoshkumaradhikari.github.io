"""Verify browser calendars stay aligned and BS 2083 Gazette overrides remain attached to the right dates."""
from datetime import date
from pathlib import Path
from zipfile import ZipFile
import sys

root = Path(__file__).resolve().parents[1]
regular = (root / "app/assets/patro.txt").read_bytes()
gecko = (root / "gecko-preview/app/src/main/assets/patro.txt").read_bytes()
assert regular == gecko, "Regular and Gecko calendar assets differ"
lines = regular.decode("utf-8").splitlines()
origin = date.fromisoformat(lines[1])
events = {int(parts[0]): parts[1:] for line in lines[5:] if len(parts := line.split("\t")) >= 3}

def check(day, flag, include=(), exclude=()):
    index = (date.fromisoformat(day) - origin).days
    assert lines[4][index] == flag, day
    labels = " ".join(events.get(index, []))
    assert all(x in labels for x in include) and not any(x in labels for x in exclude), (day, labels)

check("2026-09-04", "h", ("Janmashtami", "Gaura", "गौरा"))
check("2026-09-19", "h", ("Constitution Day",), ("Gaura", "गौरा"))
check("2026-12-25", "h", ("Christmas",))
check("2026-12-28", "0")
check("2027-01-15", "h")
check("2027-03-08", "h", ("Women",))
# Ministry of Home Affairs supplementary notices for BS 2083, as shown on /patro/ (see patro/data-version.json).
check("2026-05-28", "h", ("Eid",))
check("2026-11-16", "h")
check("2027-03-10", "h")
for apk in sys.argv[1:]:
    with ZipFile(apk) as archive:
        assert archive.read("assets/patro.txt") == regular, apk
print("Browser Patro copies agree; nine calendar fixtures passed.")
