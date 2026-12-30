"""قياسات كل مقطع من now16: كتل الكلام، الحواف، المدة مقابل النص -> feats.tsv"""
import numpy as np, wave, os, re, sys
from multiprocessing import Pool
A='F:/school/english_app/'; D=A+'voice_work/align/now16/'
def one(n):
    w=wave.open(D+n+'.wav'); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32); w.close()
    h=80; m=len(x)//h                       # إطار 5ms
    if m<4: return n,None
    e=np.sqrt((x[:m*h].reshape(m,h)**2).mean(1))+1
    db=20*np.log10(e/np.percentile(e,97))
    on=db>-32
    blocks=[];i=0
    while i<m:
        if on[i]:
            j=i
            while j<m and on[j]: j+=1
            if blocks and i-blocks[-1][1]<24: blocks[-1][1]=j
            else: blocks.append([i,j])
            i=j
        else: i+=1
    blocks=[b for b in blocks if b[1]-b[0]>=6]
    if not blocks: return n,None
    peaks=[float(db[a:b].max()) for a,b in blocks]
    return n,(m*5,blocks[0][0]*5,(m-blocks[-1][1])*5,sum(b-a for a,b in blocks)*5,float(db[:3].max()),float(db[-3:].max()),float(20*np.log10(np.percentile(e,97)/32768)),';'.join(f'{a*5}-{b*5}:{p:.0f}' for (a,b),p in zip(blocks,peaks)))
if __name__=='__main__':
    key={l.split('\t')[1].strip():l.split('\t')[0] for l in open(A+'app/src/main/assets/voice.tsv',encoding='utf8') if '\t' in l}
    names=[f[:-4] for f in os.listdir(D) if f.endswith('.wav')]
    print('orphans',[n for n in names if n not in key])
    with Pool(4) as p, open('feats.tsv','w',encoding='utf8') as f:
        for n,r in p.imap_unordered(one,sorted(names),64):
            f.write(n+'\t'+key.get(n,'?')+'\t'+('\t'.join(f'{v:.1f}' if isinstance(v,float) else str(v) for v in r) if r else 'EMPTY')+'\n')
