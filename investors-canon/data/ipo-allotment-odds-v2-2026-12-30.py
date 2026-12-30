"""Dated correction to selected IPO odds examples. No forecast or strategy test.
Retains prior playbook output unmodified. Reproduces conditional arithmetic
from source allotment notices/modules reviewed on 29 Dec 2026.
"""
import csv,sys
from decimal import Decimal
from math import comb
ROWS=[
("Palpa, Falgun12–15 2082",2413517,2376705,450000,"https://nabilinvest.com.np/wp-content/uploads/2026/03/Allotment-Notice-General-Public-Palpa.pdf"),
("Sanigad, Jestha18–21 2083",2759490,2727515,467400,"https://content.sharesansar.com/photos/00%20Ranjana/JUNE/june%2011/june%2015/WhatsApp%20Image%202026-06-15%20at%2012.35.20%20PM-1.jpeg"),
("Bikash, Asar18–22 2082",2150672,2043686,294276,"https://content.sharesansar.com/photos/00%20Ranjana/Jan%2021%20market%20sum/Jan%2026-31/NewFolder/Apr%2024/july%2006-11/bikasahs.jpg"),
("Beni, Bhadra22–26 2083",2351560,2305233,86320,"https://content.sharesansar.com/photos/00%20Manita/april%2026/beni-module.jpeg")
]
assert 2150672-94465-12521==2043686
def odds(n,k,d=3):
    assert n>=d>0 and 0<=k<=n
    return Decimal(100)*Decimal(k)/n,Decimal(100)*(1-Decimal(comb(n-k,d) if n-k>=d else 0)/Decimal(comb(n,d)))
assert round(odds(2043686,294276)[0],4)==Decimal("14.3993")
assert round(odds(2043686,294276)[1],4)==Decimal("37.2762")
w=csv.writer(sys.stdout,lineterminator="\n")
w.writerow(["issue","reported_stage_applications","final_valid","ten_share_winners","conditional_probability_pct","at_least_one_of_three_distinct_valid_uniform_draw_pct","rejected_between_reported_stages","source"])
for name,initial,n,k,source in ROWS:
    single,any3=odds(n,k)
    w.writerow([name,initial,n,k,f"{single:.6f}",f"{any3:.6f}",initial-n,source])
