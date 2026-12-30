# Does the app clip hold everything that the original recording holds? Prints sound left out before / after the used part.
import sys; sys.path.insert(0,'voice_work/say')
from islands import *; from res import K,load
def job(n):
    o=next((p for d in ('wav_backup','new_wav','new_wav2') if os.path.exists(p:=f'voice_work/{d}/{n}.wav')),None)
    if not o: return (n,None)
    e=env(wav(o)); f=env(m4a(n)); g=np.log(f+1e-4); g=g-g.mean(); h=np.log(e+1e-4); best=(-9,0)
    for s in range(-15,max(1,len(h)-len(g)+15)):
        a,z=max(0,s),min(len(h),s+len(g))
        if z-a<len(g)*.6: continue
        c=float(np.corrcoef(h[a:z],g[a-s:z-s])[0,1]); best=max(best,(c,s))
    c,s=best; pk=np.percentile(e[max(0,s):s+len(g)],95); th=max(.0025,pk*.04)
    pre=e[:max(0,s)]; post=e[s+len(g):]
    return (n,dict(c=round(c,2),s=s*10,app=len(g)*10,org=len(e)*10,pre=int((pre>th).sum()*10),post=int((post>th).sum()*10),gap=int(10*(len(pre)-1-np.flatnonzero(pre>th)[-1])) if (pre>th).any() else None))
if __name__=='__main__':
    import time; t=time.time()
    N=sorted({n for pre in('wout','pout') for n,h in load(pre).items() if not h or h[0][0]!=K[n]},key=lambda n:int(n[2:]))
    N=N[int(sys.argv[1])::int(sys.argv[2])]
    with ThreadPoolExecutor(2) as ex: R=dict(ex.map(job,N))
    json.dump(R,open(f'voice_work/say/cover{sys.argv[1]}.json','w')); print(len(R),'no original',sum(v is None for v in R.values()),int(time.time()-t),'s')
