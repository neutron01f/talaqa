"""لكل مقطع سقط منه كلام: كتل المصدر، وما بقي منها، والفجوة بينها -> cand.tsv"""
import numpy as np,wave,os,sys
W='F:/school/english_app/voice_work/'
key={l.split('\t')[1].strip():l.split('\t')[0] for l in open('F:/school/english_app/app/src/main/assets/voice.tsv',encoding='utf8') if '\t' in l}
R={}
for f in ('srccmp_a.tsv','srccmp_b.tsv','srccmp_c.tsv'):
    for l in open(f):
        r=l.rstrip('\n').split('\t')
        if len(r)==11: R[r[0]]=r
def blocks(p,th=-34,join=60):
    w=wave.open(p); fr=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32); h=fr//200
    m=len(x)//h; e=np.sqrt((x[:m*h].reshape(m,h)**2).mean(1))+1; db=20*np.log10(e/np.percentile(e,97)); on=db>th
    B=[];i=0
    while i<m:
        if on[i]:
            j=i
            while j<m and on[j]: j+=1
            if B and (i-B[-1][1])*5<join: B[-1][1]=j; B[-1][2]=max(B[-1][2],db[i:j].max())
            else: B.append([i,j,db[i:j].max()])
            i=j
        else: i+=1
    return [(a*5,b*5,round(float(p))) for a,b,p in B if b-a>=3 or p>-20],fr,len(x)/fr*1000
if __name__=='__main__':
    out=[]
    for n,r in R.items():
        if float(r[1])<=.6 or n not in key: continue
        if int(r[5])<10 and int(r[6])<10: continue
        B,fr,L=blocks(W+'wav_backup/'+n+'.wav'); a=int(r[3]); b=a+int(r[4])
        ins=[k for k,(s,e,p) in enumerate(B) if min(e,b)-max(s,a)>.5*(e-s)]
        if not ins: ins=[k for k,(s,e,p) in enumerate(B) if min(e,b)-max(s,a)>0]
        if not ins: out.append((n,key[n],a,b,'','?')); continue
        lo,hi=ins[0],ins[-1]
        gp=B[lo][0]-B[lo-1][1] if lo else -1; gn=B[hi+1][0]-B[hi][1] if hi+1<len(B) else -1
        part=(B[lo][0]<a-15) or (B[hi][1]>b+15)
        out.append((n,key[n],a,b,' '.join(('*' if lo<=k<=hi else '')+f'{s}-{e}({p})' for k,(s,e,p) in enumerate(B)),f'gp={gp} gn={gn}'+(' INSIDE' if part else '')))
    open('cand.tsv','w',encoding='utf8').write('\n'.join('\t'.join(map(str,o)) for o in out)); print(len(out))
    g=lambda o,k:int(o[5].split(k+'=')[1].split()[0]) if '=' in o[5] else -1
    near=[o for o in out if 0<=g(o,'gp')<=250 or 0<=g(o,'gn')<=250 or 'INSIDE' in o[5]]; print('near',len(near)); 
    far=[o for o in out if o not in near]; print('far',len(far))
    for o in far[:200:4]: print(o[0],repr(o[1][:34]),o[2],o[3],o[4][:110],o[5])
