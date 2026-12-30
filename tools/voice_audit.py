"""python tools/voice_audit.py — تدقيق شامل للأصوات (قراءة فقط): نقص، قص، زيادة. يكتب voice_work/audit/*.tsv"""
import re,os,sys,wave,numpy as np
from multiprocessing import Pool
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); os.chdir(ROOT)
A='app/src/main/assets/'
key=lambda t:' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
tsv={}
for l in open(A+'voice.tsv',encoding='utf8'):
    p=l.rstrip('\n').split('\t')
    if len(p)>=2: tsv[p[0]]=p[1]
def find(n):
    for d in ('voice_work/wav_backup','voice_work/new_wav','voice_work/new_wav2'):
        f=f'{d}/{n}.wav'
        if os.path.exists(f): return f
def load(f):
    w=wave.open(f); a=np.frombuffer(w.readframes(w.getnframes()),dtype='<i2').astype(np.float32); r=w.getframerate()
    if w.getnchannels()==2: a=a[::2]
    return a,r
def analyse(args):
    k,n=args; f=find(n)
    if not f: return (k,n,'nowav')
    a,r=load(f)
    if len(a)<r//20: return (k,n,'empty')
    step=r//100; m=len(a)//step
    env=np.abs(a[:m*step]).reshape(m,step).max(axis=1)
    peak=env.max(); loud=env>max(400,peak*0.02)
    idx=np.flatnonzero(loud)
    if len(idx)==0: return (k,n,'silent')
    # islands (gap > 8 frames=80ms)
    isl=[];s=idx[0];p=idx[0]
    for i in idx[1:]:
        if i-p>8: isl.append((s,p+1)); s=i
        p=i
    isl.append((s,p+1)); isl=[x for x in isl if x[1]-x[0]>=4]
    dur=(isl[-1][1]-isl[0][0])/100.0
    words=len(k.split()); chars=len(k.replace(' ',''))
    flags=[]
    # قص: بداية أو نهاية مقطوعة (الإشارة عالية عند الحافة)
    first=np.abs(a[:r//100]).max(); last=np.abs(a[-r//100:]).max()
    s0=isl[0][0]*step; e0=isl[-1][1]*step
    if s0<r//50 and first>peak*0.25: flags.append('cutstart')
    if len(a)-e0<r//50 and last>peak*0.25: flags.append('cutend')
    if dur/ max(chars,1) < 0.035: flags.append('short')
    # زيادة
    if words==1:
        if len(isl)>1: flags.append('extra_island')
    else:
        if len(isl)>=2:
            g=(isl[-1][0]-isl[-2][1])/100.0; L=(isl[-1][1]-isl[-1][0])/100.0
            if g>=0.5 and L<=1.0: flags.append('extra_tail')
            g0=(isl[1][0]-isl[0][1])/100.0; L0=(isl[0][1]-isl[0][0])/100.0
            if g0>=0.5 and L0<=0.6: flags.append('extra_head')
    return (k,n,','.join(flags) if flags else 'ok',round(dur,2),chars)
if __name__=='__main__':
    items=list(tsv.items())
    with Pool(4) as p: res=p.map(analyse,items,chunksize=200)
    with open('voice_work/audit/result.tsv','w',encoding='utf8') as o:
        for r in res: o.write('\t'.join(map(str,r))+'\n')
    from collections import Counter
    c=Counter()
    for r in res:
        for f in r[2].split(','): c[f]+=1
    print(len(res),dict(c))
