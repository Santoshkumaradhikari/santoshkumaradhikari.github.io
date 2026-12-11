#!/usr/bin/env python3
"""
Daily foreign exchange rates for the Nepali Patro, from Nepal Rastra Bank's public forex API.

Writes patro/forex.json: the latest published day, the day before it (for the up/down arrows),
and every currency NRB lists (buy and sell, per unit as NRB gives it).

Safety: if the API fails or the numbers look wrong, the script stops WITHOUT changing the file,
so the Patro keeps the last good rates.
"""
import json, os, sys, urllib.request
from datetime import datetime, timedelta, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "patro", "forex.json")
API = "https://www.nrb.org.np/api/forex/v1/rates?from={a}&to={b}&per_page=100&page=1"
NPT = timezone(timedelta(hours=5, minutes=45))


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": "NepaliPatroForex/1.0 (+https://santoshkumaradhikari.com.np/patro/)", "Accept": "application/json"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read().decode("utf-8"))


def num(x):
    try:
        return round(float(x), 4)
    except Exception:
        return None


def main():
    today = datetime.now(NPT).date()
    a, b = today - timedelta(days=12), today
    data = fetch(API.format(a=a.isoformat(), b=b.isoformat()))
    days = [d for d in (data.get("data") or {}).get("payload") or [] if d.get("rates")]
    if not days:
        sys.exit("FATAL: NRB returned no rates")
    days.sort(key=lambda d: d["date"])
    last = days[-1]
    prev = days[-2] if len(days) > 1 else None
    pm = {}
    if prev:
        for r in prev["rates"]:
            pm[r["currency"]["iso3"]] = (num(r.get("buy")), num(r.get("sell")))
    rates = []
    for r in last["rates"]:
        c = r.get("currency") or {}
        iso, buy, sell = c.get("iso3"), num(r.get("buy")), num(r.get("sell"))
        if not iso or buy is None or sell is None:
            continue
        p = pm.get(iso, (None, None))
        rates.append({"iso3": iso, "name": c.get("name", iso), "unit": int(c.get("unit") or 1), "buy": buy, "sell": sell,
                      "prevBuy": p[0], "prevSell": p[1]})
    by = {r["iso3"]: r for r in rates}
    # Plausibility checks: the Indian rupee is pegged (about 160 for 100 INR), the US dollar sits far from 0 or 1000
    if "INR" not in by or not (150 <= by["INR"]["buy"] / by["INR"]["unit"] * 100 <= 170):
        sys.exit("FATAL: INR rate looks wrong")
    if "USD" not in by or not (60 <= by["USD"]["buy"] <= 400) or by["USD"]["sell"] < by["USD"]["buy"]:
        sys.exit("FATAL: USD rate looks wrong")
    if len(rates) < 10:
        sys.exit("FATAL: too few currencies")
    out = {
        "date": last["date"], "published_on": last.get("published_on"), "prev_date": prev["date"] if prev else None,
        "source": "Nepal Rastra Bank (nrb.org.np)", "source_url": "https://www.nrb.org.np/forex/",
        "note": "Rates fixed by Nepal Rastra Bank for the day. Banks and money changers may use slightly different rates.",
        "rates": rates,
    }
    old = None
    if os.path.exists(OUT):
        try:
            old = json.load(open(OUT, encoding="utf-8"))
        except Exception:
            old = None
    if old and old.get("date") == out["date"] and old.get("rates") == out["rates"]:
        print("[forex] unchanged:", out["date"])
        return
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8") as f:
        json.dump(out, f, ensure_ascii=False, indent=1)
    print("[forex] saved", out["date"], "USD", by["USD"]["buy"], by["USD"]["sell"], "currencies", len(rates))


if __name__ == "__main__":
    main()
