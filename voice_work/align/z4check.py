import numpy as np, wave
def rd(p):
    w=wave.open(p); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float64); return x,w.getframerate()
s,fr=rd('z4new/Z_004.wav')
def rms(a): return float(np.sqrt((a**2).mean())) if len(a) else 0
pk=np.percentile([rms(s[i:i+480]) for i in range(0,len(s)-480,480)],95)
names={l.split('\t')[1].strip():l.split('\t')[0] for l in open('../app/src/main/assets/voice.tsv',encoding='utf-8') if '\t' in l}
prev=0
for n in range(15511,15529):
    c,f2=rd(f'z4wav/v_{n}.wav')
    L=len(c); m=min(L,int(fr*.6)); k=int(np.argmax([rms(c[i:i+m]) for i in range(0,L-m+1,240)]))*240
    q=c[k:k+m]
    N=1<<int(np.ceil(np.log2(len(s)+m))); r=np.fft.irfft(np.fft.rfft(s,N)*np.conj(np.fft.rfft(q,N)),N)[:len(s)]
    at=int(np.argmax(r))-k
    corr=r.max()/(np.sqrt((q**2).sum())*np.sqrt((s[at+k:at+k+m]**2).sum())+1)
    ms=lambda a:f'{20*np.log10(max(rms(a),1)/pk):5.0f}'
    print(n,f'{f2}Hz {at/fr:6.2f}-{(at+L)/fr:6.2f} corr {corr:.2f} before300',ms(s[max(0,at-int(.3*fr)):max(at,1)]),'first40',ms(c[:960]),'last40',ms(c[-960:]),'after300',ms(s[at+L:at+L+int(.3*fr)]),names.get(f'v_{n}'))
