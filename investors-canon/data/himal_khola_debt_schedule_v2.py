"""Debt-only schedule, imaginary Himal Khola plant (30 December 2026).
All amounts Rs million. Opening loan at COD 4,400, annual rate 10.5%.
Scenario A 480 per year with residual principal; scenario B 15-year full amortisation.
No tax, refinancing, project-specific financing eligibility or actual cash-flow claims.
Usage: python3 himal_khola_debt_schedule_v2.py > himal-khola-debt-schedule-v2.csv
"""
import csv, math, sys
P,R=4400., .105
PAYMENT=P*R/(1-(1+R)**-15)
def schedule(payment, years=30):
 balance=P
 rows=[]
 for y in range(1,years+1):
  opening=balance;interest=opening*R
  service=min(payment,opening+interest)
  principal=service-interest;balance=max(0.,opening-principal)
  rows.append((opening,interest,service,principal,balance))
 return rows
def main():
 a,b=schedule(480),schedule(PAYMENT)
 assert abs(a[14][-1]-3805.1)<.2, a[14][-1]
 assert abs(a[29][-1]-1144.4)<2, a[29][-1]
 assert math.isclose(b[14][-1],0.,abs_tol=1e-8)
 assert math.isclose(sum(x[3] for x in b),P,abs_tol=1e-8)
 out=csv.writer(sys.stdout,lineterminator='\n')
 out.writerow(['operating_year','original_480_opening_m','original_480_interest_m','original_480_service_m','original_480_principal_m','original_480_closing_m','full_15yr_opening_m','full_15yr_interest_m','full_15yr_service_m','full_15yr_principal_m','full_15yr_closing_m'])
 for i,(x,z) in enumerate(zip(a,b),1):out.writerow([i]+[f'{v:.6f}' for v in x+z])
if __name__=='__main__':main()
