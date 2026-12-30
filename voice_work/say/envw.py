import sys,wave,numpy as np
for p in sys.argv[1:]:
    w=wave.open(p); r=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16)[::w.getnchannels()]/32768; h=r//100; n=r//40; f=np.fft.rfftfreq(n,1/r)
    F=[np.abs(np.fft.rfft(x[i:i+n]*np.hanning(n)))**2/(r/16000)**2 for i in range(0,len(x)-n,h)]
    print(p,round(len(x)/r,2)); print(' dB',' '.join(f'{int(10*np.log10(s.sum()+1e-9))}' for s in F)); print(' hi',' '.join(str(int(100*s[f>2500].sum()/(s.sum()+1e-12))) for s in F))
