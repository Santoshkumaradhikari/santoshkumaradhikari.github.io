"""Year-by-year version of the made-up Sunkoshi Urja example in Lesson 102.5 (23 Dec 2026).
Inputs from the chapter: 30 MW; cost Rs 6,000 million; debt service Rs 620 million a year for 12 years; O&M Rs 90 million; tariff rises 3% of the first year's rate for eight years;
royalty Rs 100/kW + 2% of revenue to year 15, then Rs 1,000/kW + 10%; cost of equity 13%; 25 years; 18 million shares.
Added assumptions: O&M grows 5% a year; no income tax for ten years, half rate for five, then 20%; depreciation over 25 years; no value at the end.
Shortfalls count as money the owners must put in. Usage: python3 hydro_example_yearly.py
"""
def value(gwh, tariff=7.20, ke=.13):
    pv, flows = 0.0, []
    for y in range(1, 26):
        rev = gwh * tariff * (1 + .03 * min(y - 1, 8))
        ebitda = rev - 90 * 1.05 ** (y - 1) - ((3 + .02 * rev) if y <= 15 else (30 + .10 * rev))
        tax = max(0, ebitda - 240) * (0 if y <= 10 else .10 if y <= 15 else .20)
        f = ebitda - (620 if y <= 12 else 0) - tax
        flows.append(f); pv += f / (1 + ke) ** y
    return pv / 18, flows
for n, g, t in (("P50, 130 GWh, Rs 7.20", 130, 7.2), ("P90, 112 GWh, Rs 7.20", 112, 7.2), ("P50, 130 GWh, Rs 6.00", 130, 6.0), ("Nameplate x 90%, 236.5 GWh, Rs 7.20", 236.5, 7.2)):
    v, f = value(g, t); print(f"{n}: Rs {v:.0f} a share; cash to owners year 1 {f[0]:.0f}, year 8 {f[7]:.0f}, year 13 {f[12]:.0f}, year 20 {f[19]:.0f} (Rs million)")
