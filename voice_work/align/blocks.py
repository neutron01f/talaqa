# python blocks.py list.tsv(n\tkey): يقطّع كل تسجيل عند السكتات ويكتب كل كتلة وحدها للتعرّف عليها
import io,subprocess,sys,wave,numpy as np
A='F:/school/english_app/voice_work/align/'
ff=open(A+'ffmpeg.txt').read().strip()
def audio(n,rate=16000):
    return np.frombuffer(subprocess.run([ff,'-v','error','-i',f'F:/school/english_app/app/src/main/assets/voice/{n}.m4a','-f','s16le','-ac','1','-ar',str(rate),'-'],capture_output=True,check=True).stdout,dtype='<i2')
def blocks(a,rate=16000,gap=25):
    s=rate//100; m=len(a)//s; e=np.sqrt((a[:m*s].astype(float).reshape(m,s)**2).mean(1)); th=max(80,np.percentile(e,95)*.04)
    idx=np.flatnonzero(e>=th)
    if len(idx)==0: return []
    bl=[]; st=p=idx[0]
    for i in idx[1:]:
        if i-p>gap: bl.append((st,p+1)); st=i
        p=i
    bl.append((st,p+1)); return [(int(x),int(y)) for x,y in bl if y-x>=8]
def save(path,x,rate=16000):
    w=wave.open(path,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(rate)
    w.writeframes(np.concatenate([np.zeros(rate//5,'<i2'),x,np.zeros(rate//2,'<i2')]).tobytes()); w.close()
if __name__=='__main__':
    out=[]
    for l in io.open(sys.argv[1],encoding='utf-8-sig').read().splitlines():
        n,k=l.split('\t')[:2]; a=audio(n); bl=blocks(a)
        for i,(x,y) in enumerate(bl[:12]):
            save(A+f'blk/{n}_{i}.wav',a[max(0,x*160-1600):y*160+1600])
            out.append(f'{n}_{i}\t{k}\t{x/100}\t{y/100}\n')
    io.open(sys.argv[2],'w',encoding='utf8').write(''.join(out))
    print('blocks',len(out))
