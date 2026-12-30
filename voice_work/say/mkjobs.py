import json,sys,wave,random,numpy as np
sys.path.insert(0,'voice_work/say'); from islands import wav,V
R=json.load(open('voice_work/say/islands.json')); W=[k for k in V if len(k.split())==1 and k.isalpha() and len(k)>1]
def lev(a,b):
    p=list(range(len(b)+1))
    for i,x in enumerate(a,1):
        q=[i]
        for j,y in enumerate(b,1): q.append(min(p[j]+1,q[-1]+1,p[j-1]+(x!=y)))
        p=q
    return p[-1]
random.seed(4); common=random.sample([w for w in W if len(w)<=6],80); J=[]
for r in R:
    k=r['key']; near=sorted((w for w in W if w!=k and abs(len(w)-len(k))<=2),key=lambda w:(lev(k,w),abs(len(w)-len(k))))[:35]
    x=wav(r['orig'])
    for i,(p,q) in enumerate(r['blocks']):
        c=np.concatenate([np.zeros(4800),x[max(0,p*160-960):q*160+960],np.zeros(8000)]); f=f'voice_work/say/b/{r["name"]}_{i}.wav'
        o=wave.open(f,'w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(16000); o.writeframes((c*32767).astype('<i2').tobytes()); o.close()
        J.append(f"F:/school/english_app/{f}\t"+'|'.join(dict.fromkeys([k,'next','item','next item','number',*near,*common])))
for t in range(2): open(f'voice_work/say/jobs{t}.tsv','w',encoding='utf8').write('\n'.join(J[t::2]))
print(len(J))
