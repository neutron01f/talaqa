# For each single word whose original recording holds more than one spoken block: which block did the app get?
import wave,subprocess,imageio_ffmpeg,numpy as np,os,json,sys
from concurrent.futures import ThreadPoolExecutor
ff=imageio_ffmpeg.get_ffmpeg_exe(); A='app/src/main/assets/'
V=dict(l.rstrip('\n').split('\t')[:2] for l in open(A+'voice.tsv',encoding='utf8') if '\t' in l)
rows=[l.rstrip('\n').split('\t') for l in open('voice_work/audit/result.tsv',encoding='utf8')]
todo=[(r[0],r[1]) for r in rows if r[2]!='ok' and r[2]!='nowav' and len(r[0].split())==1]
def wav(p):
    w=wave.open(p); r=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16)[::w.getnchannels()].astype(np.float32)/32768
    return np.interp(np.arange(0,len(x),r/16000),np.arange(len(x)),x)
def m4a(n): return np.frombuffer(subprocess.run([ff,'-v','error','-i',A+f'voice/{n}.m4a','-ac','1','-ar','16000','-f','s16le','-'],capture_output=True).stdout,np.int16).astype(np.float32)/32768
def env(x): m=len(x)//160; return np.sqrt((x[:m*160].reshape(m,160)**2).mean(1)+1e-12)
def blocks(e,gap=18):
    th=max(.0025,np.percentile(e,95)*.05); idx=np.flatnonzero(e>th); out=[]
    if len(idx)==0: return out
    s=p=idx[0]
    for i in idx[1:]:
        if i-p>gap: out.append((int(s),int(p)+1)); s=i
        p=i
    out.append((int(s),int(p)+1)); return [b for b in out if b[1]-b[0]>=9]
def one(t):
    k,n=t; o=next((p for d in ('wav_backup','new_wav','new_wav2') if os.path.exists(p:=f'voice_work/{d}/{n}.wav')),None)
    if not o: return None
    x=wav(o); e=env(x); b=blocks(e)
    if len(b)<2: return None
    y=m4a(V.get(k,n)); f=env(y); g=np.log(f+1e-4); g=g-g.mean(); h=np.log(e+1e-4); best=(-9,0)
    for s in range(-15,max(1,len(h)-len(g)+15)):
        a,z=max(0,s),min(len(h),s+len(g))
        if z-a<len(g)*.6: continue
        u=h[a:z]; v=g[a-s:z-s]; c=float(np.corrcoef(u,v)[0,1]); best=max(best,(c,s))
    c,s=best; inside=[i for i,(p,q) in enumerate(b) if min(q,s+len(g))-max(p,s)>.5*(q-p)]
    return dict(key=k,name=n,ship=V.get(k),blocks=b,used=inside,corr=round(c,2),orig=o,shipblocks=blocks(f))
if __name__=='__main__':
    with ThreadPoolExecutor(3) as ex: R=[r for r in ex.map(one,todo) if r]
    json.dump(R,open('voice_work/say/islands.json','w'))
    from collections import Counter
    print('words cut before',len(todo),'with 2+ blocks',len(R),Counter((len(r['blocks']),tuple(r['used'])) for r in R).most_common(20))
    print([ (r['key'],r['blocks'],r['used'],r['corr']) for r in R if r['key'] in('pot','dog','led','set')])
