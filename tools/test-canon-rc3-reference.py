#!/usr/bin/env python3
"""Python reference 1.6.1-rc3: published cases, refused inputs, and point-by-point agreement with the JavaScript engine."""
import json, random, subprocess, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "investors-canon/data"))
import canon_score_reference_v1_6_1_rc3 as R
cases = json.load(open(ROOT / "investors-canon/data/canon-score-test-cases-v1.6.0.json"))["cases"]
same = lambda g: list(g) if isinstance(g, tuple) else g
assert all(same(R.FUNCS[c["function"]](**c["inputs"])) == c["expected"] for c in cases)
def refuses(f):
    try: f()
    except ValueError: return True
    return False
assert refuses(lambda: R.roe_points([30, 30])) and refuses(lambda: R.de_points(-1)) and refuses(lambda: R.total_with_limits({"dur": 192}, 15, 6, 5))
assert R.valuation_points(pb=-1, pre_cod=True) == 0 and R.valuation_points(pb=0.7, pre_cod=True) == 11
rnd = random.Random(1); u = rnd.uniform; b = lambda: rnd.random() < .5; J = []
for _ in range(400):
    six = [round(u(-20, 100), 2) for _ in range(6)]; pos = [round(u(1, 100), 2) for _ in range(6)]
    J += [("roe_points", dict(roes=[round(u(-5, 25), 1) for _ in range(3)])), ("car_points", dict(car=round(u(5, 18), 2), minimum=11, all_components_met=b(), breach_in_last_3y=b())),
          ("insurer_points", dict(solvency_pct=round(u(50, 260)))), ("de_points", dict(de=round(u(0, 4), 1))), ("cover_points", dict(cover=round(u(0, 7), 1))),
          ("earnings_quality", dict(profits=six, sector="lender", writeback_share_max=round(u(0, 50)))), ("promoter_points", dict(fall_points_unexplained=round(u(-2, 8)), pledged_pct=round(u(0, 80)))),
          ("board_points", dict(late_filings=rnd.randrange(3), independents=rnd.randrange(3), legal_min=1, tests_met=b())), ("turnover_points", dict(avg_rs=round(u(0, 9e6)), median_rs=round(u(1, 6e6)), share_of_days_traded=round(u(0, 1), 2))),
          ("float_points", dict(pct=round(u(0, 60)))), ("pe_points", dict(rel=round(u(-.5, 2), 2), roe_ge_median=b())), ("pb_points", dict(rel=round(u(-.5, 2), 2), roe_ge_median=b())),
          ("valuation_points", dict(pb=round(u(-.5, 2), 2), pre_cod=True)), ("concentration_points", dict(largest_pct=round(u(0, 100)))), ("revenue_points", dict(revenue=pos)),
          ("lender_growth_points", dict(lender_cagr=round(u(-5, 30)), system_cagr=round(u(0, 20)), deposit_cagr=round(u(0, 25)), credit_peak=b(), gross_npl=round(u(0, 9)), class_gross_npl=5, adj_npl=round(u(0, 9)), adj_npl_prev=4, restructured_pct=round(u(0, 9)))),
          ("eps_points", dict(eps=six)), ("dividend_consistency", dict(real_cash=[b() for _ in range(5)], payout=[rnd.choice([None, 20, 50, 90]) for _ in range(5)]))]
js = "const E=require(process.argv[1]);const J=JSON.parse(require('fs').readFileSync(0,'utf8'));console.log(JSON.stringify(J.map(([f,x])=>E[f](x))))"
out = json.loads(subprocess.run(["node", "-e", js, str(ROOT / "investors-canon/js/canon-engine-v1.6.1-rc3.js")], input=json.dumps(J), capture_output=True, text=True, check=True).stdout)
bad = [(f, x, R.FUNCS[f](**x), o) for (f, x), o in zip(J, out) if R.FUNCS[f](**x) != o]
assert not bad, bad[:3]
print(f"Python reference 1.6.1-rc3: {len(cases)} published cases; {len(J)} random inputs score the same in Python and JavaScript")
