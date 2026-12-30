"""يقص الزيادات (أرقام الأسطر، next item، أنفاس) من التسجيل -> stage85/"""
import numpy as np,subprocess,os
from multiprocessing.dummy import Pool
from split_story import encode,RATE,ff
A='F:/school/english_app/app/src/main/assets/voice/'; OUT='F:/school/english_app/voice_work/stage85/'; os.makedirs(OUT,exist_ok=True)
F={}
for l in open('feats.tsv',encoding='utf8'):
    r=l.rstrip('\n').split('\t')
    if len(r)>9: F[r[0]]=(r[1],[(int(b.split('-')[0]),int(b.split('-')[1].split(':')[0])) for b in r[9].split(';')],int(r[2]))
KEEP={'v_083','v_198','v_213','v_167','v_509','v_126','v_405'}
P={}
for l in open('edge_cut.tsv',encoding='utf8'):
    n,k,s,e,c=l.rstrip('\n').split('\t')
    if n in KEEP or n not in F: continue
    B=F[n][1]; s,e=int(s),int(e)
    ins=[b for b in B if min(b[1],e+20)-max(b[0],s-20)>.6*(b[1]-b[0])]
    P[n]=[(ins[0][0],ins[-1][1])]
# قرارات يدوية بعد قراءة نص الكتاب
P.update({'v_344':[(60,1195)],'v_338':[(60,1605)],'v_528':[(60,2295)],'v_381':[(405,1805)],'v_487':[(1320,6095)],'v_489':[(2345,4065)],'v_492':[(1020,4560)],
'v_501':[(75,2100)],'v_511':[(110,3810)],'v_1027':[(1300,6820)],'v_101':[(420,3695)],'v_095':[(575,3705)],'v_099':[(65,2225)],'v_080':[(60,3285)],'v_069':[(210,3320)],
'v_044':[(1145,5085)],'v_042':[(65,2595)],'v_015':[(65,1775)],'v_004':[(60,1550)],'v_176':[(1010,2420)],'v_439':[(65,2170)],'v_456':[(1255,4885)],'v_650':[(1105,1930)],
'v_505':[(65,2080)],'v_14800':[(135,2385)],'v_493':[(65,2475)],'v_017':[(65,1230)],'v_024':[(120,2070)],'v_405':[(750,1630)],'v_353':[(1370,2075)],
'v_14617':[(375,2550)],'v_14707':[(65,3050)],'v_2764':[(3865,5705)],'v_3148':[(870,4290)],'v_1211':[(1405,2080)],'v_2366':[(1480,4240)]})
def do(n):
    x=np.frombuffer(subprocess.run([ff,'-v','error','-i',A+n+'.m4a','-f','s16le','-ac','1','-ar',str(RATE),'-'],capture_output=True,check=True).stdout,dtype='<i2')
    L=len(x)/RATE*1000; parts=[]
    S=P[n]
    for i,(s,e) in enumerate(S):
        a=max(0,s-(60 if i==0 else 190)); b=min(L,e+(140 if i==len(S)-1 else 190)); p=x[int(a*RATE/1000):int(b*RATE/1000)].astype(np.float32)
        f=int(.012*RATE); p[:f]*=np.linspace(0,1,f); p[-f:]*=np.linspace(1,0,f); parts.append(p)
    y=np.concatenate(parts).astype('<i2'); encode(y,OUT+n+'.m4a'); return n,int(L),int(len(y)/RATE*1000)
if __name__=='__main__':
    with Pool(4) as q: R=q.map(do,list(P))
    print(len(R)); W=[]
    for n,a,b in R:
        k=F[n][0]; w=k.split(); alt=['next item '+k]+[' '.join(w[i:]) for i in (1,2,3) if i<len(w)]+[' '.join(w[:-i]) for i in (1,2,3) if i<len(w)]+[f'{x} {k}' for x in ('one','two','three','four')]+[f'{k} {x}' for x in ('one','two','three','four','next item')]
        W.append(f'{n}\t{k}\t{"|".join(dict.fromkeys(alt))}\t0-{b//10}\n')
    open('stage_jobs.tsv','w',encoding='utf8').write(''.join(W))
