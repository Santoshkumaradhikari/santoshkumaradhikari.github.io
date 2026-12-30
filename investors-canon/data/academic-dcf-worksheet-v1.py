"""Reproduce the fictional HFL example and a two-way sensitivity table.
Educational amounts in NPR crore, shares in crore. No forecast or stock data.
Run with --selftest, or without flags to print the fixed reference output.
"""
import argparse
import math

def pv(cashflows, r):
    if not math.isfinite(r) or r <= -1 or not cashflows or not all(math.isfinite(x) for x in cashflows):
        raise ValueError("invalid discount rate or flow")
    return sum(x / (1+r)**t for t,x in enumerate(cashflows,1))

def equity(cashflows, ke, g, shares):
    if (not math.isfinite(g) or g <= -1 or not math.isfinite(ke)
            or ke <= g or ke <= -1 or not math.isfinite(shares) or shares <= 0
            or not cashflows or cashflows[-1] <= 0):
        raise ValueError("Gordon assumption not supported")
    explicit = pv(cashflows, ke)
    tv = cashflows[-1] * (1+g) / (ke-g)
    terminal_pv = tv/(1+ke)**len(cashflows)
    total = explicit+terminal_pv
    return explicit, tv, terminal_pv, total, total/shares

def selftest():
    assert math.isclose(pv([110,121],.1),200)
    e,t,p,v,price=equity([12,15,18,20,21],.11,.04,3)
    assert math.isclose(t,312)
    assert round(e,2)==61.78 and round(p,2)==185.16 and round(v,2)==246.94 and round(price,2)==82.31
    assert equity([12,15,18,20,21],.12,.04,3)[4]<price<equity([12,15,18,20,21],.10,.04,3)[4]
    assert equity([12,15,18,20,21],.11,.03,3)[4]<price<equity([12,15,18,20,21],.11,.05,3)[4]
    for vals in [([21],.04,.04,3),([21],.04,.06,3),([21],.12,.04,0),([], .12,.04,3),([-21],.12,.04,3),([math.inf],.12,.04,3)]:
        try: equity(*vals)
        except ValueError: pass
        else: raise AssertionError("Invalid domain accepted")
    print("HFL baseline, present values, monotonic sensitivity and invalid domain tests passed.")

def report():
    cash=[12,15,18,20,21]
    e,t,p,v,price=equity(cash,.11,.04,3)
    print("Fictional HFL, end-year FCFE in NPR crore, share count 3 crore")
    print("Explicit PV %.2f | Year-5 terminal %.2f | PV terminal %.2f | total equity %.2f | Rs/share %.2f"%(e,t,p,v,price))
    print("Terminal share %.2f%%"% (100*p/v))
    print("Sensitivity (Rs/share), constant cash flows; each scenario reprices all discounted flows")
    print("Cost of equity | growth 2% | growth 3% | growth 4% | growth 5%")
    for r in [.09,.10,.11,.12,.13]:
        print("%2.0f%% | "%(r*100) + " | ".join(f"{equity(cash,r,g,3)[4]:.2f}" for g in [.02,.03,.04,.05]))
    print("The ratios and assumptions are illustrative; no NEPSE stock, recommendation or evidence of predictive validity.")

if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("--selftest",action="store_true");a=p.parse_args()
    selftest() if a.selftest else report()
