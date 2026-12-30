"""كل مقطع بيه كتلة كلام منفصلة (سكوت 280ms فأكثر) -> وظائف تعرّف: next item؟"""
import numpy as np,wave
from multiprocessing import Pool
from cand import key,blocks,W
def f(n):
    try: B,fr,L=blocks(W+'align/now16/'+n+'.wav',-30,60)
    except Exception as e: return n,None
    G=[]
    for s,e,p in B:
        if G and s-G[-1][1]<280: G[-1][1]=e
        else: G.append([s,e])
    return n,[(s,e) for s,e in G if e-s>=150]
if __name__=='__main__':
    with Pool(4) as p: R=p.map(f,list(key),chunksize=200)
    print('unread',[n for n,g in R if g is None][:20])
    out=[];multi=0
    for n,g in R:
        if not g or len(g)<2: continue
        multi+=1
        c=[(s,e) for s,e in g if 250<=e-s<=1000]
        if not c: continue
        w=key[n].split(); alt=['next','item','the next item']+[' '.join(w[:i]) for i in range(1,min(7,len(w)))]+[' '.join(w[-i:]) for i in range(1,min(7,len(w)))]+[' '.join(w[i:j]) for i in range(len(w)) for j in range(i+1,min(i+5,len(w))+1)]
        out.append(f'{n}\t{key[n]}\t{"|".join(dict.fromkeys(alt))}\t'+','.join(f'{s//10}-{e//10}' for s,e in c)+'\n')
    print('multi',multi,'jobs',len(out),'blocks',sum(o.count('-') for o in out))
    k=(len(out)+2)//3
    for i in range(3): open(f'extra_{i}.tsv','w',encoding='utf8').write(''.join(out[i*k:(i+1)*k]))
