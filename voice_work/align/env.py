# python env.py v_016 ... : غلاف الطاقة كل 50ms
import sys,subprocess,io,numpy as np
A='F:/school/english_app/voice_work/align/'
ff=open(A+'ffmpeg.txt').read().strip()
al={l.split('\t')[0]:l.split('\t') for l in io.open(A+'align.tsv',encoding='utf8').read().splitlines()}
for n in sys.argv[1:]:
    a=np.frombuffer(subprocess.run([ff,'-v','error','-i',f'F:/school/english_app/app/src/main/assets/voice/{n}.m4a','-f','s16le','-ac','1','-ar','16000','-'],capture_output=True).stdout,dtype='<i2').astype(float)
    m=len(a)//800; e=np.sqrt((a[:m*800].reshape(m,800)**2).mean(1)); top=np.percentile(e,95) or 1
    print(n,al[n][1],al[n][10])
    print(''.join(' .:-=+*#%@'[min(9,int(9*v/top+ (0.99 if v>0.04*top else 0)))] for v in e))
    print(''.join(str(i//2%10) if i%2==0 else ' ' for i in range(m)))
