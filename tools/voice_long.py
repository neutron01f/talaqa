"""python -I -X utf8 tools/voice_long.py <الصوت الطويل.wav> <مجلد عمل> <نص1.txt> [نص2.txt ...]
لملف صوتي طويل فيه أسطر كثيرة بينها «Next item»: يتعرف على كل مقطع بقواعد الأسطر القريبة من موضعه فقط،
ولا يُبقي سطرًا إلا إذا سُمع هو أو سُمع الفاصلان اللذان يحدّانه. VOICE_TRIAL=1 للتجربة دون لمس التطبيق."""
import sys,os,re,wave,array,glob,subprocess
from concurrent.futures import ThreadPoolExecutor
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0,ROOT+'/tools')
from seg import *
audio,work,texts=sys.argv[1],sys.argv[2],sys.argv[3:]; os.makedirs(work,exist_ok=True)
def norm(t): return ' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
def save(path,clip,r):
    w=wave.open(path,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(r); w.writeframes(clip.tobytes()); w.close()
lines=[l for f in texts for l in open(f,encoding='utf-8-sig').read().split('\n') if l and norm(l)!='next item']
nl=[norm(l) for l in lines]; N=len(lines)
a,r,_=load(audio); seg,step=segments(a,r,400,15)
units=[]
for x,y in seg:
    if y-x<10: continue
    if units and x-units[-1][1]<30: units[-1][1]=y
    else: units.append([x,y])
U=len(units); tokens=[]
for i in range(N): tokens+=[i]+([None] if i<N-1 else [])
T=len(tokens); W=6; quiet=array.array('h',[0]*(r//3))
def cut(u,v): return a[max(0,units[u][0]*step-step*6):units[v][1]*step+step*12]
def block(b):
    name=f'b{b:03d}'
    if os.path.exists(f'{work}/{name}.rec'): return
    with open(f'{work}/{name}.tsv','w') as out:
        for u in range(b,min(b+50,U)):
            for v in range(u,min(u+4,U)):
                if (units[v][1]-units[u][0])*step/r>12: break
                save(f'{work}/{name}_{u}_{v}.wav',quiet+cut(u,v)+quiet,r); out.write(f'{u}\t{v}\n')
    lo,hi=max(0,int(b*N/U)-20),min(N,int((b+50)*N/U)+21)
    open(f'{work}/{name}.txt','w',encoding='utf-8-sig').write('\n'.join(lines[lo:hi]+['Next item']))
    subprocess.run(['powershell','-NoProfile','-ExecutionPolicy','Bypass','-File',ROOT+'/tools/rec.ps1',work,f'{work}/{name}.txt',name],check=True)
    for f in glob.glob(f'{work}/{name}_*.wav'): os.remove(f)
with ThreadPoolExecutor(4) as pool: list(pool.map(block,range(0,U,50)))
rec={}
for f in glob.glob(f'{work}/b*.rec'):
    for l in open(f,encoding='utf-8-sig').read().split('\n'):
        if l: p,q,c,t=l.split('\t'); rec[int(p),int(q)]=(float(c.replace(',','.')),norm(t))
def n_ok(x,y): return y-x<=2
# الفواصل المسموعة بوضوح تقسم الصوت إلى أجزاء؛ داخل كل جزء سطر ثم فاصل ثم سطر…
chunks=[]; start=0
for u in range(U):
    c,t=rec.get((u,u),(0,''))
    if t=='next item' and c>=0.5:
        chunks.append((start,u-1)); start=u+1
chunks.append((start,U-1)); C=len(chunks)
where={}
for (u,v),(c,t) in rec.items():
    if c>=0.2 and t!='next item': where.setdefault(t,[]).append((u,v,c))
def matches(k,i,m):
    """الأسطر i..i+m-1 المسموعة داخل الجزء k: {السطر: (أول مقطع، آخر مقطع، الثقة)}"""
    x,y=chunks[k]; clean=y-x+1==2*m-1; got={}; at=x
    for j in range(i,i+m):
        hits=[h for h in where.get(nl[j],[]) if h[0]>=(x+2*(j-i) if clean else at) and h[1]<=(x+2*(j-i) if clean else y)]
        if hits:
            h=max(hits,key=lambda h:h[2]); got[j]=h; at=h[1]+1
    return got
D=[dict() for _ in range(C+1)]; D[0][0]=(0,None)
for k,(x,y) in enumerate(chunks):
    n=max(0,y-x+1); guess=(n+1)//2
    for i,(v,_) in D[k].items():
        for m in range(max(0,guess-3),guess+3):
            if i+m>N: break
            sc=v+sum(h[2]+0.2 for h in matches(k,i,m).values())-0.5*abs(n-(2*m-1 if m else 0))-(0.3 if not m else 0)
            if sc>D[k+1].get(i+m,(-1e9,))[0]: D[k+1][i+m]=(sc,(i,m))
i=max(D[C],key=lambda i:D[C][i][0]-0.5*(N-i)); plan=[None]*C
for k in range(C,0,-1):
    pi,m=D[k][i][1]; plan[k-1]=(pi,m); i=pi
got=[matches(k,*plan[k]) for k in range(C)]
found={}
for k,(i,m) in enumerate(plan):
    x,y=chunks[k]
    if not m: continue
    clean=y-x+1==2*m-1
    sure=bool(got[k]) or (0<k<C-1 and got[k-1] and got[k+1])
    for j in range(i,i+m):
        if clean and sure: p,q=x+2*(j-i),x+2*(j-i)
        elif j in got[k] and got[k][j][2]>=0.4: p,q=got[k][j][:2]
        elif m==1 and sure and n_ok(x,y): p,q=x,y
        else: continue
        dur=(units[q][1]-units[p][0])*0.01; chars=len(nl[j].replace(' ',''))
        if 0.04*chars<=dur<=0.2*chars+1.2: found[j]=(p,q)
print('confirmed',len(found),'of',N,'• by hundred',[sum(1 for i in found if i//100==h) for h in range((N+99)//100)])
RAW=ROOT+'/voice_work/new_wav'; TSV=ROOT+'/app/src/main/assets/voice.tsv'
if os.environ.get('VOICE_TRIAL'): sys.exit()
index=dict(l.split('\t') for l in open(TSV,encoding='utf8').read().split('\n') if l)
number=1+max((int(v[2:]) for v in index.values()),default=-1); added=0
for i,(p,q) in sorted(found.items()):
    key=nl[i]
    if len(key)<1 or key in index: continue
    index[key]=f'v_{number:03d}'; number+=1; added+=1; save(f'{RAW}/{index[key]}.wav',cut(p,q),r)
open(TSV,'w',encoding='utf8').write(''.join(f'{k}\t{v}\n' for k,v in index.items()))
print('added',added,'• total lines',len(index))
