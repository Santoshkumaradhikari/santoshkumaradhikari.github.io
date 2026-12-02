"""The Investor's Canon - margin-of-safety x cost-of-equity calibration for commercial banks (2 Dec 2026).
Hypotheses and decision rule written first: mos-calibration-hypotheses-2026-12-02.txt.

  python3 canon_mos_calibration.py <nepse-data/data/company-wise>

Uses the same data, price adjustment and merger handling as canon_valuation_snapshots.py and Lesson 80.7.
"""
import statistics as st, sys
from datetime import date, timedelta
from pathlib import Path
HERE = Path(__file__).parent
sys.path.insert(0, str(HERE))
import canon_sensitivity_2021 as S
import bank_fundamentals_2020_2021 as B
import record_1_inputs_2026_11_17 as R

END, G = "2026-11-13", 0.05
COES, MOSS = [0.10, 0.11, 0.12, 0.13, 0.14], [0.35, 0.30, 0.25, 0.20]


def snapshot(pub, fund):
    rows = []
    for s, (eps, bvps) in fund.items():
        first = S.after(s, pub)
        if first is None or first[0] > (date.fromisoformat(pub) + timedelta(days=7)).isoformat():
            continue
        d0 = first[0]; yr = (date.fromisoformat(d0) + timedelta(days=365)).isoformat()
        rows.append(dict(s=s, price=first[1], bvps=bvps, roe=eps / bvps, r12=S.value(s, d0, yr, True), r5=S.value(s, d0, END)))
    return rows


def today():
    rows = []
    for s in S.L26:
        np_, np_r, loans, dep, eps, nwps, car, cap = R.FY8283[s]; cap1, np1, dep1, loans1, nwps1 = R.FY8182[s]
        roe = (np_r / (nwps1 * cap1 / 100) + np_ / (nwps * cap / 100)) / 2
        rows.append(dict(s=s, price=S.P26[s], bvps=nwps, roe=roe, r12=None, r5=None))
    return rows


def qualifies(r, coe, mos):
    value = max((r["roe"] - G) / (coe - G), 0) * r["bvps"]
    return value > 0 and r["price"] <= (1 - mos) * value


def avg(g, k):
    v = [r[k] for r in g if r[k]]
    return f"{(st.mean(v) - 1) * 100:+.0f}%" if v else "—"


def main():
    lines = []
    say = lambda t: (print(t), lines.append(t))
    snaps = [("16 Aug 2020", snapshot("2020-08-16", {s: (v[11], v[12]) for s, v in B.Q4_7677.items()})),
             ("19 Aug 2021", snapshot("2021-08-19", {s: (v[8], v[10]) for s, v in B.Q4_7778.items()})),
             ("13 Nov 2026", today())]
    for label, rows in snaps:
        say(f"\n{label}: {len(rows)} banks; median ROE {st.median(r['roe'] for r in rows) * 100:.1f}%, "
            f"median P/B {st.median(r['price'] / r['bvps'] for r in rows):.2f}")
        say("  qualifying banks (CoE across, margin of safety down)")
        say("  MOS  " + "".join(f"{c:>7.0%}" for c in COES))
        for m in MOSS:
            say(f"  {m:.0%}" + "".join(f"{sum(1 for r in rows if qualifies(r, c, m)):>7}" for c in COES))
        if label == "13 Nov 2026":
            continue
        say("  cells with any qualifier: qualifiers vs rejected, 12 months | to 13 Nov 2026; qualifiers that later lost over half")
        for c in COES:
            for m in MOSS:
                q = [r for r in rows if qualifies(r, c, m)]
                if not q:
                    continue
                rej = [r for r in rows if not qualifies(r, c, m)]
                bad = [r["s"] for r in q if r["r5"] and r["r5"] < 0.5]
                say(f"  CoE {c:.0%} MOS {m:.0%}: {len(q)} ({', '.join(r['s'] for r in q)}) "
                    f"{avg(q, 'r12')} vs {avg(rej, 'r12')} | {avg(q, 'r5')} vs {avg(rej, 'r5')}; lost over half: {', '.join(bad) or 'none'}")
    need = {}
    for label, rows in snaps:
        for r in rows:
            for c in COES:
                v = max((r["roe"] - G) / (c - G), 0) * r["bvps"]
                need.setdefault((label, c), []).append(r["price"] / v if v else float("inf"))
    say("\nHow far prices would have to fall for the typical (median) bank to pass the 35% margin of safety")
    for (label, c), v in need.items():
        if c in (0.10, 0.12):
            med = st.median(v)
            say(f"  {label}, CoE {c:.0%}: price is {med:.1f}x value; a fall of {max(0, 1 - 0.65 / med) * 100:.0f}% would be needed")
    say("\nAdded after the run (not in the written plan): banks priced at or below their value with NO margin of safety, and the cost of equity each price implies")
    for label, rows in snaps:
        at = {c: [r["s"] for r in rows if qualifies(r, c, 0.0)] for c in COES}
        imp = sorted(G + (r["roe"] - G) / (r["price"] / r["bvps"]) for r in rows)
        say(f"  {label}: at or below value — " + "; ".join(f"CoE {c:.0%}: {len(v)}" + (f" ({', '.join(v)})" if v else "") for c, v in at.items())
            + f". Implied cost of equity: median {st.median(imp) * 100:.1f}%, highest {imp[-1] * 100:.1f}%")
    (HERE / "mos-calibration-results-2026-12-02.txt").write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
