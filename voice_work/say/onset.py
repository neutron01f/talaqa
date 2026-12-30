# How long is the unvoiced sound (burst, breath, hiss) before the vowel starts? 0 ms on a word that begins with P T K S F SH CH TH H = missing first letter.
import sys,os,wave,numpy as np,pickle
sys.path.insert(0,'voice_work/say'); from res import V,K,load
D='voice_work/align/now16/'; W='voice_work/say/w16/'
f=np.fft.rfftfreq(256,1/16000); win=np.hanning(256); lo=(f>80)&(f<1000); hi=f>1500
def feat(n):
    p=W+n+'.wav'; p=p if os.path.exists(p) else D+n+'.wav'
    w=wave.open(p); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    F=np.stack([np.abs(np.fft.rfft(x[i:i+256]*win))**2 for i in range(0,max(1,len(x)-256),80)])
    return 10*np.log10(F[:,lo].sum(1)+1e-9),10*np.log10(F[:,hi].sum(1)+1e-9)
def vot(n):
    L,H=feat(n); T=np.maximum(L,H); pk=T.max()
    on=int(np.argmax(T>pk-32)); v=int(np.argmax(L>L.max()-12))   # first sound, first strong low-frequency (voiced) frame
    seg=slice(on,v); noise=float(np.max(H[seg]-L[seg])) if v>on else -99
    return (v-on)*5,round(noise),on*5
if __name__=='__main__':
    words=[k for k in V if len(k.split())==1]; R={k:vot(V[k]) for k in words}; pickle.dump(R,open('voice_work/say/onset.pkl','wb'))
    print({k:R[k] for k in ('pot','rock','top','cake','computing','get','cook','hint','dusk','tube','hot','box','leash')})
