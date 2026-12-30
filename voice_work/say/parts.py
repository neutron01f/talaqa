# Cut every spoken block of an original recording to its own wav, with silence around it, ready for the recogniser.
import sys; sys.path.insert(0,'voice_work/say')
from islands import *; from pad import pad,wr
def orig(n): return next((p for d in ('wav_backup','new_wav','new_wav2') if os.path.exists(p:=f'voice_work/{d}/{n}.wav')),None)
def cut(n,out,gap=18):
    x=wav(orig(n)); e=env(x); th=max(.0025,np.percentile(e,95)*.04); r=[]
    idx=np.flatnonzero(e>th); s=p=idx[0]; b=[]
    for i in idx[1:]:
        if i-p>gap: b.append((s,p+1)); s=i
        p=i
    b.append((s,p+1))
    for j,(s,q) in enumerate(b):
        if q-s<4: continue
        f=f'{out}/{n}_{j}.wav'; wr(f,pad(x[max(0,s-4)*160:(q+6)*160]*32768)); r.append((f,int(s)*10,int(q)*10))
    return r
