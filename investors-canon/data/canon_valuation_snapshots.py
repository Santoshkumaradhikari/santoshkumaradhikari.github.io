"""The Investor's Canon - first valuation back-test: P/B and the 35% margin of safety on commercial banks at two dates.
Hypotheses written first: sensitivity-valuation-hypotheses-2026-12-02.txt (part C).

  python3 canon_valuation_snapshots.py <nepse-data/data/company-wise>

Book value per share (BVPS) and EPS come from Sharesansar's bank tables for mid-July 2020 (published 16 Aug 2020)
and mid-July 2021 (published 19 Aug 2021), in bank_fundamentals_2020_2021.py. Prices are bonus/rights-adjusted and
merged banks are followed into the new bank, exactly as in Lesson 80.7. Cash dividends are not counted.
"""
import statistics as st, sys
from datetime import date, timedelta
from pathlib import Path
HERE = Path(__file__).parent
sys.path.insert(0, str(HERE))
import canon_sensitivity_2021 as S          # same price, merger and rank-correlation code
import bank_fundamentals_2020_2021 as B

END = "2026-11-13"
SNAPS = [("16 Aug 2020", "2020-08-16", {s: (v[11], v[12]) for s, v in B.Q4_7677.items()}),
         ("19 Aug 2021", "2021-08-19", {s: (v[8], v[10]) for s, v in B.Q4_7778.items()})]


def main():
    lines = []
    say = lambda t: (print(t), lines.append(t))
    verdict = []
    for label, pub, fund in SNAPS:
        rows = []
        for s, (eps, bvps) in fund.items():
            first = S.after(s, pub)
            if first is None or first[0] > (date.fromisoformat(pub) + timedelta(days=7)).isoformat():
                continue                                   # suspended around the date: could not be bought
            d0 = first[0]; price = first[1]
            yr = (date.fromisoformat(d0) + timedelta(days=365)).isoformat()
            r12 = S.value(s, d0, yr, True); r5 = S.value(s, d0, END)
            roe = eps / bvps * 100; jpb = max((roe - 5) / 7, 0); val = jpb * bvps
            rows.append(dict(s=s, d0=d0, pb=price / bvps, roe=roe, mos=1 - price / val if val else -9, r12=r12, r5=r5))
        mpb = st.median(r["pb"] for r in rows)
        cheap = [r for r in rows if r["pb"] < mpb]; dear = [r for r in rows if r["pb"] >= mpb]
        m = lambda g, k: st.mean(r[k] for r in g if r[k]) - 1
        k12 = [r for r in rows if r["r12"]]; k5 = [r for r in rows if r["r5"]]
        rho12 = S.spearman([r["pb"] for r in k12], [r["r12"] for r in k12])
        rho5 = S.spearman([r["pb"] for r in k5], [r["r5"] for r in k5])
        q = [r for r in rows if r["mos"] >= 0.35]; nq = [r for r in rows if r["mos"] < 0.35]
        say(f"\n{label}: {len(rows)} banks, median P/B {mpb:.2f}, median ROE {st.median(r['roe'] for r in rows):.1f}%")
        say(f"  P/B below median: 12 months {m(cheap, 'r12') * 100:+.1f}%, to {END} {m(cheap, 'r5') * 100:+.1f}%")
        say(f"  P/B at/above median: 12 months {m(dear, 'r12') * 100:+.1f}%, to {END} {m(dear, 'r5') * 100:+.1f}%")
        say(f"  rank correlation of P/B with return: 12 months {rho12:+.2f}, to {END} {rho5:+.2f}")
        say(f"  35% margin of safety (price <= 65% of justified value): {len(q)} of {len(rows)} qualify"
            + (f" ({', '.join(r['s'] for r in q)}): 12 months {m(q, 'r12') * 100:+.1f}%, to {END} {m(q, 'r5') * 100:+.1f}%; rest "
               f"{m(nq, 'r12') * 100:+.1f}% and {m(nq, 'r5') * 100:+.1f}%" if q else ""))
        say(f"  justified P/B (ROE-5)/7 vs actual P/B: median actual is {st.median(r['pb'] / max((r['roe'] - 5) / 7, 0.01) for r in rows):.1f} times the justified level")
        verdict.append((m(cheap, 'r12') > m(dear, 'r12'), rho12))
    # today (no returns yet): Forward Record 1 inputs, 13 Nov 2026
    import record_1_inputs_2026_11_17 as R
    today = []
    for s in S.L26:
        np_, np_r, loans, dep, eps, nwps, car, cap = R.FY8283[s]; cap1, np1, dep1, loans1, nwps1 = R.FY8182[s]
        roe = (np_r / (nwps1 * cap1 / 100) + np_ / (nwps * cap / 100)) / 2 * 100
        today.append((s, S.P26[s] / nwps, roe))
    for r_, g_ in [(0.12, 0.05), (0.09, 0.03)]:
        q = [s for s, pb, roe in today if pb <= 0.65 * max((roe / 100 - g_) / (r_ - g_), 0)]
        say(f"\n13 Nov 2026: {len(today)} banks; with cost of equity {r_:.0%} and growth {g_:.0%}, {len(q)} qualify for the 35% margin of safety")
    ratios = sorted(pb / max((roe - 5) / 7, 0.01) for s, pb, roe in today)
    say(f"  price / justified value (12%, 5%): cheapest bank {ratios[0]:.1f}x, median {st.median(ratios):.1f}x")
    mroe = st.median(r for _, _, r in today); mpb = st.median(p for _, p, _ in today)
    say(f"  cost of equity implied by the median bank (ROE {mroe:.1f}%, P/B {mpb:.2f}): "
        f"{(0.03 + (mroe / 100 - 0.03) / mpb) * 100:.1f}% with 3% growth, {(0.05 + (mroe / 100 - 0.05) / mpb) * 100:.1f}% with 5%")
    ok = all(a and r <= -0.2 for a, r in verdict); bad = all((not a) and r >= 0.2 for a, r in verdict)
    say(f"\nV1 verdict: {'SUPPORTED at both dates' if ok else 'AGAINST at both dates' if bad else 'MIXED'} "
        f"(cheap beat dear over 12 months: {[a for a, _ in verdict]}; rho: {[round(r, 2) for _, r in verdict]})")
    (HERE / "valuation-results-2026-12-02.txt").write_text("\n".join(lines) + "\n")


if __name__ == "__main__":
    main()
