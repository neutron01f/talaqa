"""يقارن كل مقطع حالي بمصدره في wav_backup: ما الكلام الذي سقط قبله وبعده؟ -> srccmp.tsv"""
import numpy as np, wave, os, sys
from scipy.signal import resample_poly
from scipy.fft import rfft, irfft, next_fast_len
from multiprocessing import Pool
W='F:/school/english_app/voice_work/'
def rd(p):
    w=wave.open(p); fr=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32); w.close()
    if w.getnchannels()==2: x=x.reshape(-1,2).mean(1)
    return x if fr==8000 else resample_poly(x,1,fr//8000)
def one(n):
    try:
        c=rd(W+'align/now16/'+n+'.wav'); s=rd(W+'wav_backup/'+n+'.wav')
    except Exception as e: return n,'ERR '+str(e)[:60]
    if len(s)<len(c): s=np.pad(s,(0,len(c)-len(s)+400))
    N=next_fast_len(len(s)+len(c)); r=irfft(rfft(s,N)*np.conj(rfft(c,N)),N)
    k=int(np.argmax(r)); at=k if k<len(s) else k-N
    a=max(at,0); b=min(len(s),at+len(c)); cc=c[a-at:b-at]; ss=s[a:b]
    q=float((cc*ss).sum()/(np.sqrt((cc**2).sum()*(ss**2).sum())+1))
    h=40
    def env(x): m=len(x)//h; return np.sqrt((x[:m*h].reshape(m,h)**2).mean(1))+1 if m else np.ones(1)
    ref=np.percentile(env(ss),97)
    db=20*np.log10(env(s)/ref); i0=a//h; i1=b//h
    pre=db[:i0]; post=db[i1:]
    f=lambda z,t:int((z>t).sum()*5)
    return n,f'{q:.3f}\t{len(s)/8:.0f}\t{at/8:.0f}\t{len(c)/8:.0f}\t{f(pre,-30)}\t{f(post,-30)}\t{(pre[-30:].max() if len(pre) else -99):.0f}\t{(post[:30].max() if len(post) else -99):.0f}\t{(pre.max() if len(pre) else -99):.0f}\t{(post.max() if len(post) else -99):.0f}'
if __name__=='__main__':
    L=open('srccmp_a.tsv').read().split('\n')[:-1]; done={l.split('\t')[0] for l in L if l.count('\t')==10}
    names=sorted(f[:-4] for f in os.listdir(W+'align/now16') if os.path.exists(W+'wav_backup/'+f) and f[:-4] not in done)
    with Pool(4) as p, open('srccmp.tsv','w') as f:
        for n,t in p.imap_unordered(one,names,64): f.write(n+'\t'+t+'\n')
    print(len(names))
