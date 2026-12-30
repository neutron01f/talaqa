import io,subprocess,numpy as np
A='F:/school/english_app/voice_work/align/'
ff=open(A+'ffmpeg.txt').read().strip()
rows=[l.split('\t') for l in io.open(A+'leak3_out.tsv',encoding='utf8').read().splitlines()]
def blocks(n):
    a=np.frombuffer(subprocess.run([ff,'-v','error','-i',f'F:/school/english_app/app/src/main/assets/voice/{n}.m4a','-f','s16le','-ac','1','-ar','16000','-'],capture_output=True).stdout,dtype='<i2').astype(float)
    m=len(a)//160; e=np.sqrt((a[:m*160].reshape(m,160)**2).mean(1)); th=max(80,np.percentile(e,95)*.04)
    idx=np.flatnonzero(e>=th); bl=[]; s=p=idx[0]
    for i in idx[1:]:
        if i-p>12: bl.append((s,p+1)); s=i
        p=i
    bl.append((s,p+1)); return [(x/100,y/100) for x,y in bl if y-x>=4]
for i in range(0,len(rows),3):
    a,h,t=rows[i:i+3]
    c=[float(x[9]) for x in (a,h,t)]
    best=['ok','head','tail'][int(np.argmin(c))]
    print(a[0],a[1][:40],'| cost ok %.2f head %.2f tail %.2f ->'%tuple(c),best,'| blocks',' '.join('%.2f-%.2f'%b for b in blocks(a[0])),'| head@',h[10].split(',')[:3],'tail@',t[10].split(',')[-2:])
