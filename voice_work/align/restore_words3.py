"""يرجّع أول/آخر الكلمة الذي حذفه تنظيف السكوت القديم: من wav_backup إلى words_fixed/*.m4a"""
import numpy as np,wave,subprocess,os,sys
from cand import R,key,blocks,W
from split_story import encode,RATE,ff
from multiprocessing.dummy import Pool
OUT=W+'words_fixed3/'; os.makedirs(OUT,exist_ok=True)
SKIP={'v_1107','v_481','v_10359','v_757'}
plan=[]
for n,r in R.items():
    if n not in key or ' ' in key[n] or float(r[1])<=.6 or n in SKIP: continue
    a=int(r[3]); b=a+int(r[4]); L=int(r[2])
    if a<=15 and L-b<=25: continue
    B,fr,_=blocks(W+'wav_backup/'+n+'.wav',-38,50)
    ins=[k for k,(s,e,p) in enumerate(B) if min(e,b)-max(s,a)>.5*(e-s) and p>-15] or [k for k,(s,e,p) in enumerate(B) if min(e,b)-max(s,a)>0]
    if not ins: continue
    lo,hi=ins[0],ins[-1]; s0,e0=B[lo][0],B[hi][1]
    na,nb=a,b
    while hi+1<len(B) and B[hi+1][0]-B[hi][1]<=160 and B[hi+1][1]-B[hi+1][0]<=400: hi+=1
    if B[hi][1]>b-20: nb=min(L,B[hi][1]+120)
    w=key[n]; sclus=w[0]!='s' or (len(w)>1 and w[1] in 'ptkc')
    if w[0] not in 'aeiou' and sclus:
        # قبل الكلمة: انفجار حرف قوي، أو حرف انفجاري قريب؛ وما عداه نَفَس أو طقّة تبقى محذوفة
        while lo>0 and B[lo][0]-B[lo-1][1]<=180 and (B[lo-1][2]>=-14 or (key[n][0] in 'ptkc' and B[lo][0]-B[lo-1][1]<=125 and B[lo-1][2]>=-28)): lo-=1
    if lo<ins[0]: na=max(0,B[lo][0]-60)
    if (B[hi][1]>b-5 or B[lo][0]<a+5) and (nb-b>15 or a-na>15): plan.append((n,a,b,na,nb,' '.join(f'{x}-{y}({z})' for x,y,z in B)))
def do(p):
    n,a,b,na,nb,_=p
    x=np.frombuffer(subprocess.run([ff,'-v','error','-i',W+'wav_backup/'+n+'.wav','-f','s16le','-ac','1','-ar',str(RATE),'-'],capture_output=True,check=True).stdout,dtype='<i2')
    encode(x[int(na*RATE/1000):int(nb*RATE/1000)],OUT+n+'.m4a')
if __name__=='__main__':
    print(len(plan)); print(' | '.join(f'{key[p[0]]} {p[1]}-{p[2]}>{p[3]}-{p[4]}' for p in plan))
    open('restored3.tsv','w',encoding='utf8').write('\n'.join('\t'.join(map(str,p)) for p in plan))
    if '--go' in sys.argv:
        with Pool(4) as q: q.map(do,plan)
        print('written',len(os.listdir(OUT)))
