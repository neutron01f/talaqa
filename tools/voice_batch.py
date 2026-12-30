"""python -I -X utf8 tools/voice_batch.py <مجلد الأصوات> <مجلد عمل مؤقت>
يقطّع كل ملف صوتي إلى أسطره، ولا يُبقي إلا ما أكده التعرف على الكلام أو سكتات واضحة بين مؤكدين."""
import sys,glob,os,re,wave,array,pickle,subprocess
from concurrent.futures import ThreadPoolExecutor
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0,ROOT+'/tools')
from seg import *
audio,work=sys.argv[1],sys.argv[2]; os.makedirs(work,exist_ok=True)
RAW=ROOT+'/voice_work/new_wav'; TSV=ROOT+'/app/src/main/assets/voice.tsv'
if os.environ.get('VOICE_TRIAL'): RAW=work+'/out'; os.makedirs(RAW,exist_ok=True); TSV=RAW+'/voice.tsv'; open(TSV,'a').close()
def norm(t): return ' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
def read(n):
    p=f'{ROOT}/gemini_voice/{n.rsplit("_",1)[0]}/{n}.txt'
    return p,[l for l in open(p,encoding='utf-8-sig').read().split('\n') if l and norm(l)!='next item']
def save(path,clip,r):
    w=wave.open(path,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(r); w.writeframes(clip.tobytes()); w.close()
files={os.path.basename(f)[:-4]:f for f in sorted(glob.glob(audio+'/**/*.wav',recursive=True))}
def prepare(n):
    a,r,_=load(files[n]); seg,step=segments(a,r,400,15); quiet=array.array('h',[0]*(r//3))
    with open(f'{work}/{n}.tsv','w') as out:
        for p in range(len(seg)):
            for j in range(p,min(p+6,len(seg))):
                if (seg[j][1]-seg[p][0])*step/r>12: break
                save(f'{work}/{n}_{p}_{j}.wav',quiet+a[max(0,seg[p][0]*step-step*6):seg[j][1]*step+step*12]+quiet,r)
                out.write(f'{p}\t{j}\n')
    subprocess.run(['powershell','-NoProfile','-ExecutionPolicy','Bypass','-File',ROOT+'/tools/rec.ps1',work,read(n)[0],n],check=True)
    for f in glob.glob(f'{work}/{n}_*_*.wav'): os.remove(f)   # المقاطع المرشحة تملأ القرص
if not os.environ.get('VOICE_REUSE'):
    with ThreadPoolExecutor(4) as pool: list(pool.map(prepare,files))
index=dict(l.split('\t') for l in open(TSV,encoding='utf8').read().split('\n') if l)
number=1+max((int(v[2:]) for v in index.values()),default=-1); total=added=0
for n,f in files.items():
    lines=read(n)[1]; a,r,_=load(f); seg,step=segments(a,r,400,15); N,M=len(lines),len(seg); nl=[norm(l) for l in lines]; total+=N
    rec={}
    for l in open(f'{work}/{n}.rec',encoding='utf-8-sig').read().split('\n'):
        if l: p,j,c,t=l.split('\t'); rec[int(p),int(j)]=(float(c.replace(',','.')),norm(t))
    def keep(found):
        global number,added
        print(n,len(found),'/',N,flush=True)
        for i,(p,q) in sorted(found.items()):
            key=norm(lines[i])
            if len(key)<2 or key in index: continue
            index[key]=f'v_{number:03d}'; number+=1; added+=1
            save(f'{RAW}/{index[key]}.wav',a[max(0,seg[p][0]*step-step*6):seg[q][1]*step+step*12],r)
    # ملفات الفاصل: سطر ثم «Next item» ثم سطر... نوزّع المقاطع على هذا التناوب
    if any(t=='next item' for _,t in rec.values()):
        units=[]   # (أول مقطع، آخر مقطع): تُضم السكتات القصيرة وتُهمل النقرات
        for i,(x,y) in enumerate(seg):
            if y-x<10: continue
            if units and x-seg[units[-1][1]][1]<30: units[-1][1]=i
            else: units.append([i,i])
        U=len(units); tokens=[]
        for i in range(N): tokens+=[i]+([None] if i<N-1 else [])
        T=len(tokens); W=8
        def score(tok,u,v):
            p,q=units[u][0],units[v][1]; dur=(seg[q][1]-seg[p][0])*0.01
            c,t=rec.get((p,q),(0,''))
            extra=-0.15*(v-u)
            if tok is None:
                return extra+(1.6*c+0.6 if t=='next item' else 0)-abs(dur-0.6)*0.8
            chars=len(nl[tok].replace(' ','')); want=0.3+0.065*chars
            return extra+(1.6*c+0.4 if t==nl[tok] else (-1.2*c if t=='next item' else 0))-abs(dur-want)/(want+0.5)
        D=[[-1e9]*(U+1) for _ in range(T+1)]; D[0][0]=0; P={}
        for k in range(T):
            for u in range(U+1):
                if D[k][u]<-1e8: continue
                if u<U and D[k][u]-0.6>D[k][u+1]: D[k][u+1]=D[k][u]-0.6; P[k,u+1]=(k,u,None)
                if D[k][u]-1.5>D[k+1][u]: D[k+1][u]=D[k][u]-1.5; P[k+1,u]=(k,u,None)
                for v in range(u,min(u+W,U)):
                    sc=D[k][u]+score(tokens[k],u,v)
                    if sc>D[k+1][v+1]: D[k+1][v+1]=sc; P[k+1,v+1]=(k,u,(u,v))
        k,u=T,U; span={}
        while (k,u)!=(0,0):
            pk,pu,got_=P[k,u]
            if got_: span[pk]=got_
            k,u=pk,pu
        def heard(k):
            if k<0 or k>=T: return True
            if k not in span: return False
            a_,b_=span[k]; c,t=rec.get((units[a_][0],units[b_][1]),(0,''))
            return t==('next item' if tokens[k] is None else nl[tokens[k]]) and c>=0.2
        found={}
        for k,tok in enumerate(tokens):
            # يُقبل السطر إن سُمع هو، أو سُمع الفاصلان اللذان يحدّانه
            if tok is None or k not in span or not (heard(k) or (heard(k-1) and heard(k+1))): continue
            a_,b_=span[k]; p,q=units[a_][0],units[b_][1]; dur=(seg[q][1]-seg[p][0])*0.01; chars=len(nl[tok].replace(' ',''))
            if 0.04*chars<=dur<=0.2*chars+1.2 and (heard(k) or rec.get((p,q),(0,''))[1]!='next item'): found[tok]=(p,q)
        keep(found); continue
    best=[[-1e9]*(M+1) for _ in range(N+1)]; back={}; best[0][0]=0
    for x in range(N+1):
        for j in range(M+1):
            v=best[x][j]
            if v<-1e8: continue
            def up(x2,j2,s,tag):
                if s>best[x2][j2]: best[x2][j2]=s; back[x2,j2]=(x,j,tag)
            if x<N: up(x+1,j,v-0.02,None)
            if j<M: up(x,j+1,v-0.05,None)
            if x<N:
                for q in range(j,min(j+6,M)):
                    c,t=rec.get((j,q),(0,''))
                    if t and t==nl[x] and c>=0.3: up(x+1,q+1,v+c+min(len(t),30)/60,(j,q))
    x,j=N,M; anchors=[]
    while (x,j)!=(0,0):
        px,pj,tag=back[x,j]
        if tag: anchors.append((px,*tag))
        x,j=px,pj
    anchors.reverse()
    def ok(i,p,q):
        ch=len(nl[i].replace(' ','')); return 0.04*ch<=(seg[q][1]-seg[p][0])*0.01<=0.2*ch+1.2
    anchors=[t for t in anchors if ok(*t)]; found={i:(p,q) for i,p,q in anchors}
    edges=[(-1,0,-1)]+anchors+[(N,M,M-1)]
    for (i0,_,q0),(i1,p1,_) in zip(edges,edges[1:]):
        k=i1-i0-1; first,last=q0+1,p1-1
        if k<1 or last<first: continue
        for T in (200,150,120,100,85,70,60,50,40,30):
            groups=[[first,first]]
            for s in range(first+1,last+1):
                if seg[s][0]-seg[s-1][1]>=T: groups.append([s,s])
                else: groups[-1][1]=s
            if len(groups)==k:
                if all(ok(i0+1+g,*groups[g]) for g in range(k)): found.update({i0+1+g:tuple(groups[g]) for g in range(k)})
                break
    keep(found)
open(TSV,'w',encoding='utf8').write(''.join(f'{k}\t{v}\n' for k,v in index.items()))
print('added',added,'of',total,'• total lines',len(index))
