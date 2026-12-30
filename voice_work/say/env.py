# loudness (dB) and brightness (share of energy above 2.5 kHz) every 10 ms of a clip: a P is a silent gap then a burst, an R is a low hum
import sys,subprocess,imageio_ffmpeg,numpy as np
ff=imageio_ffmpeg.get_ffmpeg_exe()
for n in sys.argv[1:]:
    x=np.frombuffer(subprocess.run([ff,'-v','error','-i',f'app/src/main/assets/voice/{n}.m4a','-ac','1','-ar','16000','-f','s16le','-'],capture_output=True).stdout,np.int16)/32768
    F=[np.abs(np.fft.rfft(x[i:i+400]*np.hanning(400)))**2 for i in range(0,len(x)-400,160)]; f=np.fft.rfftfreq(400,1/16000)
    db=[10*np.log10(s.sum()+1e-9) for s in F]; hi=[int(100*s[f>2500].sum()/(s.sum()+1e-12)) for s in F]
    print(n,len(x)/16000); print(' dB',' '.join(f'{int(v)}' for v in db)); print(' hi',' '.join(map(str,hi)))
