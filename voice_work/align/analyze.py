# يصنّف المقاطع: أخطاء، سكوت زائد (تأخير)، احتمال بتر، احتمال نقص أو زيادة
import io,sys,collections
A='F:/school/english_app/voice_work/align/'
rows=[l.split('\t') for l in io.open(A+'align.tsv',encoding='utf8').read().splitlines()]
bad=[r for r in rows if len(r)<11]; rows=[r for r in rows if len(r)>=11]
print('total',len(rows),'errors',len(bad),bad[:3])
def pct(x,q): s=sorted(x); return s[min(len(s)-1,int(len(s)*q))]
lead=[int(r[3]) for r in rows]; tail=[int(r[4]) for r in rows]
for name,x in (('lead_ms',lead),('tail_ms',tail),('first_amp',[int(r[5]) for r in rows]),('last_amp',[int(r[6]) for r in rows])):
    print(name,'med',pct(x,.5),'p90',pct(x,.9),'p99',pct(x,.99),'max',max(x))
ratio=[(int(r[7])/max(1,int(r[8])),r) for r in rows]
rr=[a for a,_ in ratio]
print('voice/ref p01',round(pct(rr,.01),2),'p05',round(pct(rr,.05),2),'med',round(pct(rr,.5),2),'p95',round(pct(rr,.95),2),'p99',round(pct(rr,.99),2))
cost=[float(r[9]) for r in rows]; print('cost med',pct(cost,.5),'p95',pct(cost,.95),'p99',pct(cost,.99))
flags=collections.defaultdict(list)
for q,r in ratio:
    n,k=r[0],r[1]; w=len(k.split()); voice=int(r[7]); lead_=int(r[3]); la=int(r[6]); fa=int(r[5])
    if lead_>250: flags['late_start'].append(n)
    if int(r[4])>700: flags['long_tail'].append(n)
    if la>=20: flags['cut_end'].append(n)
    if fa>=35: flags['cut_start'].append(n)
    if q<0.55 or voice<max(160,110*w): flags['too_short'].append(n)
    if q>2.2 and voice>1200: flags['too_long'].append(n)
for k,v in flags.items(): print(k,len(v),v[:6])
io.open(A+'flags.tsv','w',encoding='utf8').write(''.join(f'{k}\t{n}\n' for k,v in flags.items() for n in v))
