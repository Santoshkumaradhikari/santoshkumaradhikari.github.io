#!/usr/bin/env python3
"""Synthetic price/time-priority snapshot exercise; not a NEPSE simulator,
supported order-type assertion, execution guarantee or live trading tool."""
from dataclasses import dataclass
from decimal import Decimal as D
@dataclass(frozen=True)
class Offer:
    key:str
    price:D
    qty:int
    ts:int
def fill_buy(orders, qty, limit):
    if not isinstance(qty,int) or qty<=0 or not isinstance(limit,D) or not limit.is_finite() or limit<=0:
        raise ValueError("Invalid buy")
    if any(not o.key or not isinstance(o.qty,int) or o.qty<=0 or not o.price.is_finite() or o.price<=0 for o in orders):
        raise ValueError("Invalid offer")
    if len({o.key for o in orders})!=len(orders) or len({(o.price,o.ts) for o in orders})!=len(orders):
        raise ValueError("Ambiguous synthetic priority")
    left=qty; fills=[]
    for o in sorted(orders,key=lambda o:(o.price,o.ts)):
        if not left or o.price>limit:break
        take=min(left,o.qty);fills.append((o.key,take,o.price));left-=take
    return fills,left
def shortfall(fills,left,decision,mark,fees):
    # Signed implementation shortfall in NPR for a hypothetical buy.
    assert left>=0 and min(decision,mark)>0 and fees>=0
    return sum((p-decision)*q for _,q,p in fills)+(mark-decision)*left+fees
def exercise():
    offers=[Offer('C',D('102'),100,3),Offer('B',D('101'),80,2),Offer('A',D('101'),60,1)]
    return fill_buy(offers,170,D('101'))
def selftest():
    f,left=exercise()
    assert f==[('A',60,D('101')),('B',80,D('101'))] and left==30
    assert shortfall(f,left,D('100'),D('103'),D('30'))==D('260')
    assert fill_buy([],10,D('1'))==([],10)
    try:fill_buy([Offer('1',D('1'),0,0)],1,D('1'))
    except ValueError:pass
    else:raise AssertionError('accepted invalid quantity')
    print('Synthetic ordering, partial fill, no offer, shortfall and input checks pass.')
if __name__=='__main__':
    import sys
    if '--selftest' in sys.argv:selftest()
    else:
        f,left=exercise()
        print('SYNTHETIC WORKSHEET — no actual orders; snapshot, not live exchange matching')
        print('Buy 170 with limit NPR 101; decision reference NPR 100')
        print('Offers: A 60 @101 earlier, B 80 @101 later, C 100 @102')
        for k,q,p in f: print(f'Fill {k}: {q} @ {p}')
        n=sum(q for _,q,_ in f);v=sum(q*p for _,q,p in f)
        print(f'Filled {n}; not filled {left}; average filled price {v/n:.2f}')
        print('At hypothetical terminal mark 103 and fees 30, buy implementation shortfall NPR',shortfall(f,left,D('100'),D('103'),D('30')))
        print('Unfilled mark is an opportunity-cost convention, not a paid transaction cost.')
        print('Actual queue, cancellations, order types, price bands, timing, fees and matching rules require current exchange evidence.')
