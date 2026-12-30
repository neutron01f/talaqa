"""python -I -X utf8 tools/voice_trim.py — للمقاطع المشبوهة (voice_work/suspects_*.txt): يبقي الجزيرة التي يتعرف عليها المتعرّف
على أنها الكلمة نفسها، ويقص ما سواها، ويكتب النتيجة في voice_work/trim/<اسم>.wav."""
import sys,os,glob,array,subprocess,wave
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0,ROOT+'/tools')
from seg import *
W=ROOT+'/voice_work/trimwork'; OUT=ROOT+'/voice_work/trim'; os.makedirs(W,exist_ok=True); os.makedirs(OUT,exist_ok=True)
def save(path,clip,r):
    w=wave.open(path,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(r); w.writeframes(clip.tobytes()); w.close()
sus=[l.split('\t')[:2] for f in glob.glob(ROOT+'/voice_work/suspects_*.txt') for l in open(f,encoding='utf8').read().split('\n') if l]
quiet=array.array('h',[0]*8000); tsv=open(W+'/chk.tsv','w'); info={}
for n,(name,key) in enumerate(sus):
    a,r,_=load(f'{ROOT}/voice_work/wav_backup/{name}.wav'); seg,step=segments(a,r,400,8); seg=[(x,y) for x,y in seg if y-x>=4]; info[n]=(name,key,a,r,step,seg)
    for j,(x,y) in enumerate(seg):
        save(f'{W}/chk_{n}_{j}.wav',quiet+a[max(0,x*step-step*6):y*step+step*8]+quiet,r); tsv.write(f'{n}\t{j}\n')
tsv.close()
open(W+'/keys.txt','w',encoding='utf-8-sig').write('\n'.join(k for _,k in sus))
subprocess.run(['powershell','-NoProfile','-ExecutionPolicy','Bypass','-File',ROOT+'/tools/rec.ps1',W,W+'/keys.txt','chk'],check=True)
best={}
for l in open(W+'/chk.rec',encoding='utf-8-sig').read().split('\n'):
    if l:
        n,j,c,t=l.split('\t'); n,j,c=int(n),int(j),float(c.replace(',','.'))
        if t.strip().lower()==info[n][1] and c>best.get(n,(-1,0))[0]: best[n]=(c,j)
kept=fallback=0
for n,(name,key,a,r,step,seg) in info.items():
    if n in best: j=best[n][1]; kept+=1
    else: j=max(range(len(seg)),key=lambda j:seg[j][1]-seg[j][0]); fallback+=1
    x,y=seg[j]; save(f'{OUT}/{name}.wav',a[max(0,x*step-step*6):y*step+step*8],r)
for f in glob.glob(W+'/chk_*.wav'): os.remove(f)
print('trimmed',len(info),'by recognition',kept,'by length',fallback)
