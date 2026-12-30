#!/usr/bin/env python3
"""Academic scenario arithmetic. Assumptions are illustrative; no trading or price feeds."""
import math
def pos(*xs):
    if not all(math.isfinite(x) and x>0 for x in xs): raise ValueError('positive finite input required')
def terp(n,p,m,s):
    pos(n,p,m,s);return (n*p+m*s)/(n+m)
def holding_return(buy,sell,cash=0):
    pos(buy)
    if not all(map(math.isfinite,[sell,cash])) or sell<0:raise ValueError('invalid proceeds')
    return (sell-buy+cash)/buy
def bond(face,coupon_rate,years,y):
    pos(face)
    if not isinstance(years,int) or years<1 or not math.isfinite(y) or y<=-1 or not math.isfinite(coupon_rate) or coupon_rate<0:raise ValueError('invalid bond')
    cash=[face*coupon_rate]*years;cash[-1]+=face
    pv=[c/(1+y)**t for t,c in enumerate(cash,1)]
    p=sum(pv);dur=sum(t*x for t,x in enumerate(pv,1))/p
    return p,dur,dur/(1+y)
def ytm(face,coupon,years,price):
    pos(price)
    lo=-.95;hi=1.
    while bond(face,coupon,years,hi)[0]>price:
        hi*=2
        if hi>1e6:raise ValueError('no bracket')
    if bond(face,coupon,years,lo)[0]<price:raise ValueError('no bracket')
    for _ in range(160):
        mid=(lo+hi)/2
        if bond(face,coupon,years,mid)[0]>price:lo=mid
        else:hi=mid
    return (lo+hi)/2
def selftest():
    assert math.isclose(terp(5,250,2,100),207.14285714285714)
    assert math.isclose(holding_return(8,8.5,.4),.1125)
    for y in (-.05,0,.09,.15):
        p,_,_=bond(1000,.09,5,y)
        assert math.isclose(ytm(1000,.09,5,p),y,abs_tol=1e-11)
    assert math.isclose(bond(1000,.09,5,.09)[0],1000)
    assert math.isclose(bond(1000,.09,5,.1)[0],962.0921323059155)
    try:bond(1000,.09,0,.09)
    except ValueError:pass
    else:raise AssertionError('invalid maturity accepted')
    print('Rights, return, bond PV, duration, inverse-yield and domain tests pass.')
if __name__=='__main__':
    import sys
    if '--selftest' in sys.argv:selftest()
    else:
        print('ILLUSTRATIVE INSTRUMENT SCENARIOS — no market quotation or trade instruction')
        print(f'Rights 5 old @250, 2 new @100: TERP {terp(5,250,2,100):.4f}')
        print(f'Fund purchase 8, sell 8.5, cash .4: gross holding return {100*holding_return(8,8.5,.4):.4f}%')
        p,d,md=bond(1000,.09,5,.09);p2,_,_=bond(1000,.09,5,.10)
        print(f'Bond face 1000, annual 9% coupon, 5 years, yield 9%: price {p:.4f}, Macaulay duration {d:.4f}, modified duration {md:.4f}')
        print(f'Yield rises to 10%: exact price {p2:.4f}, exact change {100*(p2/p-1):.4f}%, duration approximation {-md:.4f}%')
        print(f'If clean price 950 exactly on coupon date: current yield {100*90/950:.4f}%, annual YTM {100*ytm(1000,.09,5,950):.4f}%')
        print('No default, no tax, no fees, annual coupons on time, realised compound return at YTM would require coupon reinvestment at that rate; no accrued interest at purchase.')
        print('TERP and cash returns are conditional arithmetic, not exchange reference prices or forecasts.')
