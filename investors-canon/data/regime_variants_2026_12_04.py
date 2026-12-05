"""Nepal fit check of the cycle rule (Chapter 0.3), 4 Dec 2026 (18 Mangsir 2083).

Runs the tested decision rule of regime_test_2015_2026.py next to the obvious "Nepal fixes", on the same
2015-2026 quarterly NRB data, with the same settings (two readings to change phase, act next quarter,
cash earns the treasury-bill rate, dividends left out). This is hindsight: the result can only say whether
a fix would have helped in the past, not that it will help again.

  A  current rule
  B  "late Expansion": credit growth of 20% or more (the chapter's own late-phase warning line, written
     before the test) caps the active part at 75%   [also tried at 50%]
  C  the same at 25% credit growth (a line picked AFTER seeing the data, so it proves nothing)
  D  leave Repair when the yearly rise in the NPL ratio is smaller than the year before
  E  B and D together
Run: python3 regime_variants_2026_12_04.py
"""
import regime_test_2015_2026 as R
BASE = R.phase

def make(late=None, repair_slowing=False):
    def ph(r):
        p = BASE(r)
        if p == 1 and late and float(r["cg"]) >= late:
            return 5
        if p == 3 and repair_slowing:
            y = R.npl_latest(r["month"])
            if R.NPL[y] - R.NPL[y - 1] < R.NPL[y - 1] - R.NPL[y - 2]:
                return 4
        return p
    return ph

WIN = [("2016-07", "2018-07"), ("2016-10", "2019-10"), ("2021-07", "2022-10"), ("2022-10", "2026-07")]
for name, late, cap, slow in [("A current rule", None, .75, False),
                              ("B late Expansion at 20%, cap 75%", 20, .75, False),
                              ("B' late Expansion at 20%, cap 50%", 20, .50, False),
                              ("C late Expansion at 25%, cap 75% (fitted)", 25, .75, False),
                              ("D leave Repair when NPL rise slows", None, .75, True),
                              ("E B and D together", 20, .75, True)]:
    R.phase = make(late, slow); R.CAP[5] = cap
    o = R.run(); n = (len(o) - 1) / 4; v = o[-1]["v"]
    print(f"{name:42s} Rs 100 -> Rs {v*100:.0f} ({(v**(1/n)-1)*100:+.1f}% a year); worst fall {R.dd([x['v'] for x in o])*100:.0f}%; "
          + "; ".join(f"{a}->{b} {R.window(o, a, b, 'v')*100:+.0f}%" for a, b in WIN))
bh = o[-1]["bh"]
print(f"{'Fully invested':42s} Rs 100 -> Rs {bh*100:.0f} ({(bh**(1/n)-1)*100:+.1f}% a year); worst fall {R.dd([x['bh'] for x in o])*100:.0f}%; "
      + "; ".join(f"{a}->{b} {R.window(o, a, b, 'bh')*100:+.0f}%" for a, b in WIN))
