"""Revised fictional Sunkoshi Urja teaching sensitivity (30 December 2026).
All currency Rs million, shares million. Not a project valuation or tax ruling.
The December 23 version remains archived; this one corrects its debt schedule
and includes interest in a simplified assumed taxable-income calculation.
Assume 4,200 debt at COD, 12 equal operating-year end payments, no new debt.
Assume 240 tax depreciation, zero/10/20% illustrative tax rates, no loss carry.
Assume no incremental capex, working capital or restricted cash movements.
Actual project cash available for distribution and CFADS may be lower.
"""
from math import isclose

PRINCIPAL, RATE, YEARS = 4200.0, .105, 12
PAYMENT = PRINCIPAL * RATE / (1 - (1 + RATE) ** -YEARS)
CASES = (
    ("P50, 130 GWh, Rs 7.20", 130, 7.2),
    ("Sustained P90 sensitivity, 112 GWh, Rs 7.20", 112, 7.2),
    ("P50, 130 GWh, Rs 6.00", 130, 6.0),
    ("Nameplate x 90%, 236.5 GWh, Rs 7.20", 236.5, 7.2),
)


def value(gwh, tariff=7.2, ke=.13):
    balance, pv, rows = PRINCIPAL, 0., []
    for y in range(1, 26):
        opening = balance
        interest = opening * RATE if y <= YEARS else 0.
        repayment = min(opening, PAYMENT - interest) if y <= YEARS else 0.
        balance = max(0., opening - repayment)
        service = interest + repayment
        rev = gwh * tariff * (1 + .03 * min(y - 1, 8))
        ebitda = rev - 90 * 1.05 ** (y - 1) - ((3 + .02 * rev) if y <= 15 else (30 + .10 * rev))
        # Teaching assumption only; actual permitted deductions and tax periods must be verified.
        tax = max(0., ebitda - 240 - interest) * (0 if y <= 10 else .10 if y <= 15 else .20)
        cfads_proxy = ebitda - tax
        cash = cfads_proxy - service
        pv += cash / (1 + ke) ** y
        rows.append(dict(year=y, opening=opening, interest=interest, principal=repayment,
                         balance=balance, service=service, revenue=rev, ebitda=ebitda,
                         tax=tax, cash=cash, proxy_dscr=cfads_proxy/service if service else None))
    assert isclose(rows[YEARS - 1]["balance"], 0, abs_tol=1e-8)
    assert isclose(sum(r["principal"] for r in rows), PRINCIPAL, abs_tol=1e-8)
    return pv / 18, rows


def main():
    print(f"Fully amortising annual debt service: Rs {PAYMENT:.2f} million for {YEARS} operating years.")
    for name, generation, tariff in CASES:
        v, rows = value(generation, tariff)
        print(f"{name}: Rs {v:.2f} per share; year 1 simplified owner cash {rows[0]['cash']:.2f}m; "
              f"year 1 coverage proxy {rows[0]['proxy_dscr']:.3f}x; "
              f"year 13 cash {rows[12]['cash']:.2f}m; year 12 closing debt {rows[11]['balance']:.6f}m.")
    expected = [149.08057, 93.08041, 81.67297, 480.41484]
    assert all(isclose(value(g,t)[0], v, abs_tol=0.00001) for (_,g,t),v in zip(CASES,expected))
    print("Debt reconciliation and four independently calculated scenario checks passed.")


if __name__ == "__main__":
    main()
