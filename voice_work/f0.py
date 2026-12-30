import wave,array,os,sys,statistics
def f0(path):
    w=wave.open(path); r=w.getframerate(); a=array.array('h'); a.frombytes(w.readframes(w.getnframes())); w.close()
    st=r//8000; a=a[::st]; r8=r//st
    n=len(a); fl=int(0.04*r8); res=[]
    # frames by energy
    fr=[(sum(abs(x) for x in a[i:i+fl]),i) for i in range(0,max(1,n-fl),fl//2)]
    fr.sort(reverse=True)
    for e,i in fr[:6]:
        x=a[i:i+fl]
        if len(x)<fl: continue
        m=sum(x)/fl; x=[v-m for v in x]
        e0=sum(v*v for v in x)
        if e0<1e6: continue
        best=0;bl=0
        for lag in range(int(r8/400),int(r8/60)):
            c=sum(x[j]*x[j+lag] for j in range(fl-lag))
            if c>best: best=c;bl=lag
        if bl and best/e0>0.5: res.append(r8/bl)
    return statistics.median(res) if len(res)>=2 else None
d='voice_work/wav_backup'
names=sorted(os.listdir(d))
import re
out=[]
for f in names:
    m=re.match(r'v_(\d+)\.wav',f)
    if m and int(m.group(1))%90==0: out.append((int(m.group(1)),f))
for idx,f in sorted(out):
    p=f0(f'{d}/{f}')
    print(idx,round(p) if p else None,end=' | ')
print()
for f in names:
    if f.startswith('ph_') and f[3:5] in ('d.','uh','ae','s.'): print(f,f0(f'{d}/{f}'))
