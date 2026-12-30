import sys,os; sys.path.insert(0,'voice_work/say')
from islands import wav,m4a,V
import numpy as np
f=np.fft.rfftfreq(400,1/16000)
def line(x,a=0,b=34):
    F=[np.abs(np.fft.rfft(x[i:i+400]*np.hanning(400)))**2 for i in range(0,max(1,len(x)-400),160)]
    return ' '.join(f'{int(10*np.log10(s.sum()+1e-9)):>3}' for s in F[a:b])+'\n      hi '+' '.join(f'{int(100*s[f>2500].sum()/(s.sum()+1e-12)):>3}' for s in F[a:b])
for k in sys.argv[1:]:
    n=V[k]; o=next((p for d in ('wav_backup','new_wav','new_wav2') if os.path.exists(p:=f'voice_work/{d}/{n}.wav')),None)
    x=m4a(n); print(f'{k} {n} {len(x)/16000:.2f}s\n  app dB '+line(x)); 
    if o: y=wav(o); print(f'  org {len(y)/16000:.2f}s '+line(y,0,34))
