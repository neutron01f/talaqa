"""صوت واطي وسكوت طويل قبل الكلام -> stage85b/ ؛ يقرأ من assets الحالية"""
import numpy as np,subprocess,os,sys,wave
from multiprocessing.dummy import Pool
from split_story import encode,RATE,ff
from feats import one
A='F:/school/english_app/app/src/main/assets/'; OUT='F:/school/english_app/voice_work/stage85b/'; os.makedirs(OUT,exist_ok=True); START=float(open('stage85b_start.txt').read())
key={l.split('\t')[1].strip():l.split('\t')[0] for l in open(A+'voice.tsv',encoding='utf8') if '\t' in l}
F={}
for l in open('feats.tsv',encoding='utf8'):
    r=l.rstrip('\n').split('\t')
    if len(r)>9 and r[0] in key: F[r[0]]=(int(r[2]),float(r[8]),r[9])
ch=[l.split('\t')[0] for i in (0,1) for l in open(f'al85_{i}.tsv',encoding='utf8')]
def dec(n): subprocess.run([ff,'-v','error','-y','-i',A+'voice/'+n+'.m4a','-ac','1','-ar','16000','now16/'+n+'.wav'],check=True)
if '--redo' in sys.argv:
    with Pool(2) as p: p.map(dec,ch)
for n in ch:
    _,r=one(n); F[n]=(r[0],r[6],r[7])
P={}
for n,(L,lv,bl) in F.items():
    B=[(*map(int,b.split(':')[0].split('-')),float(b.split(':')[1])) for b in bl.split(';')]
    i=next((i for i,b in enumerate(B) if b[2]>-20),0); s=B[i][0]
    cut=0
    if s>350 and (i==0 or s-B[i-1][1]>=(150 if ' ' in key[n] or key[n][0] not in 'ptkcqbdg' else 260)): cut=s-100
    gain=0
    if lv<-14.5: gain=min(-10.5-lv,20)
    if cut or gain: P[n]=(cut,gain)
print('changed clips decoded',len(ch),'| lead cuts',sum(1 for c,g in P.values() if c),'| gains',sum(1 for c,g in P.values() if g))
def do(n):
    cut,g=P[n]
    x=np.frombuffer(subprocess.run([ff,'-v','error','-i',A+'voice/'+n+'.m4a','-f','s16le','-ac','1','-ar',str(RATE),'-'],capture_output=True,check=True).stdout,dtype='<i2').astype(np.float32)
    x=x[int(cut*RATE/1000):]
    if g: x=x*min(10**(g/20),30000/max(1,np.abs(x).max()))
    encode(x.astype('<i2'),OUT+n+'.m4a')
if '--go' in sys.argv:
    h=sys.argv[-1]; Q=[n for n in P if (not os.path.exists(OUT+n+'.m4a') or os.path.getsize(OUT+n+'.m4a')<800 or os.path.getmtime(OUT+n+'.m4a')<START) if h not in '01' or int(n[2:])%2==int(h)]
    with Pool(2) as p: p.map(do,Q)
    open('al85b.tsv','w',encoding='utf8').write(''.join(f'{n}\t{key[n]}\n' for n in P)); print('written',len(os.listdir(OUT)))
print([(key[n][:22],P[n][0],round(P[n][1],1)) for n in list(P)[:14]]); print('front blocks dropped',[ (key[n][:20],F[n][2][:40]) for n in P if P[n][0] and float(F[n][2].split(';')[0].split(':')[1])<=-20][:12])

print('single words that lose a front block',[(key[n],F[n][2][:44]) for n in P if P[n][0] and ' ' not in key[n] and float(F[n][2].split(';')[0].split(':')[1])<=-20])
