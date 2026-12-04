import QuantLib as ql, csv, sys, collections
def d(s):
    y,m,x=map(int,s.split('-')); return ql.Date(x,m,y)
res=collections.defaultdict(list)
for row in csv.reader(open(sys.argv[1])):
    if len(row)!=9: continue
    iss,mat,f,dc,c,y,s,clean,acc=row
    f=int(f);c=float(c);y=float(y)
    freq={1:ql.Annual,2:ql.Semiannual,4:ql.Quarterly,12:ql.Monthly}[f]
    sch=ql.Schedule(d(iss),d(mat),ql.Period(freq),ql.NullCalendar(),ql.Unadjusted,ql.Unadjusted,ql.DateGeneration.Backward,ql.Date.isEndOfMonth(d(mat)))
    day={'THIRTY_360':ql.Thirty360(ql.Thirty360.BondBasis),'ACT_ACT_ICMA':ql.ActualActual(ql.ActualActual.ISMA,sch),'ACT_365F':ql.Actual365Fixed(),'ACT_360':ql.Actual360()}[dc]
    b=ql.FixedRateBond(0,100.0,sch,[c],day,ql.Unadjusted,100.0)
    rate=ql.InterestRate(y,day,ql.Compounded,freq)
    q=ql.BondFunctions.cleanPrice(b,rate,d(s))
    a=b.accruedAmount(d(s))
    res[dc].append((abs(q-float(clean)),abs(a-float(acc)),row))
for k,v in res.items():
    p=sorted(x[0] for x in v); a=sorted(x[1] for x in v)
    print(k,len(v),'price median %.2e p95 %.2e max %.2e'%(p[len(p)//2],p[int(len(p)*.95)],p[-1]),'accrued max %.2e'%a[-1])
    print('  worst',max(v)[2])
