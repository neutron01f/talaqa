import numpy as np,subprocess
from split_story import encode,RATE,ff
import os
A='F:/school/english_app/app/src/main/assets/voice/'; W='F:/school/english_app/voice_work/'; OUT=W+'stage85/'
key={l.split('\t')[0]:l.split('\t')[1].strip() for l in open(A[:-6]+'voice.tsv',encoding='utf8') if '\t' in l}
def load(n):
    p=next(q for q in (W+f'words_fixed3/{n}.m4a',A+n+'.m4a') if os.path.exists(q))
    x=np.frombuffer(subprocess.run([ff,'-v','error','-i',p,'-f','s16le','-ac','1','-ar',str(RATE),'-'],capture_output=True,check=True).stdout,dtype='<i2').astype(np.float32)
    h=RATE//200; m=len(x)//h; e=np.sqrt((x[:m*h].reshape(m,h)**2).mean(1))+1; pk=np.percentile(e,97); on=np.where(e>pk*10**(-38/20))[0]
    s=max(0,on[0]*h-int(.03*RATE)); t=min(len(x),(on[-1]+1)*h+int(.06*RATE)); y=x[s:t]; y=y*min(11000/pk,30000/np.abs(y).max())
    f=int(.008*RATE); y[:f]*=np.linspace(0,1,f); y[-f:]*=np.linspace(1,0,f); return y
sil=lambda ms:np.zeros(int(ms*RATE/1000),np.float32)
J={'v_1352':(['like','=v_1352'],380),'v_1355':(['drop','=v_1355'],380),'v_601':(['bath','=v_601'],380),'v_646':(['age','village','age','cage'],380),'v_081':(['lips','=v_081'],260),'v_15023':(['summer','=v_15023'],110)}
inv={v:k for k,v in key.items()}
T=[]
for n,(ws,gap) in J.items():
    miss=[w for w in ws if w[0]!='=' and w not in key]
    if miss: print('missing word',n,miss); continue
    parts=[sil(60)]
    for i,w in enumerate(ws):
        if i: parts.append(sil(gap))
        parts.append(load(w[1:] if w[0]=='=' else key[w]))
    y=np.concatenate(parts+[sil(120)]); y=np.clip(y,-32000,32000).astype('<i2'); encode(y,OUT+n+'.m4a'); k=inv[n]; w=k.split()
    T.append(f'{n}\t{k}\t{"|".join(dict.fromkeys([" ".join(w[i:]) for i in range(1,len(w))]+[" ".join(w[:i]) for i in range(1,len(w))]))}\t0-{int(len(y)/RATE*100)}\n'); print(n,k,round(len(y)/RATE,2),'peak',int(np.abs(y).max()))
open('pairs.tsv','w',encoding='utf8').write(''.join(T))
