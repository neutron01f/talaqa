"""python tools/voice_cut.py find|cut — يعزل الكتلة الطرفية المنفصلة (~نصف ثانية)، وبعد التعرف عليها كـ next item يقصها."""
import os,sys,wave,random,numpy as np
os.chdir(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
def src(n): return next(f for f in (f'voice_work/{d}/{n}.wav' for d in ('talktrim','wav_backup','new_wav','new_wav2')) if os.path.exists(f))
def load(n):
    w=wave.open(src(n)); r=w.getframerate(); a=np.frombuffer(w.readframes(w.getnframes()),dtype='<i2'); w.close(); return a,r
GAP=int(os.environ.get('GAP','40'))
def blocks(a,r):
    st=r//100; m=len(a)//st; env=np.abs(a[:m*st].astype(np.int32)).reshape(m,st).max(axis=1)
    idx=np.flatnonzero(env>max(400,env.max()*0.02))
    if len(idx)==0: return []
    bl=[];s=p=idx[0]
    for i in idx[1:]:
        if i-p>GAP: bl.append((s,p+1)); s=i
        p=i
    bl.append((s,p+1)); return [b for b in bl if b[1]-b[0]>=4]
def save(path,clip,r):
    o=wave.open(path,'w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(r); o.writeframes(clip.tobytes()); o.close()
rows=[l.rstrip('\n').split('\t') for l in open('voice_work/audit/all.tsv',encoding='utf8')]
if sys.argv[1]=='find':
    random.seed(2); keys=[k for n,k in rows]; out=[]
    for n,k in rows:
        if 'next' in k.split(): continue
        a,r=load(n); bl=blocks(a,r); st=r//100
        if len(bl)<2: continue
        for side,b in (('h',bl[0]),('t',bl[-1])):
            if 36<=b[1]-b[0]<=80:
                name=f'{n}_{side}'
                save(f'voice_work/blocks/{name}.wav',np.concatenate([np.zeros(r//5,'<i2'),a[max(0,b[0]*st-r//20):b[1]*st+r//20],np.zeros(r//2,'<i2')]),r)
                w=k.split()
                out.append((name,'|'.join({k if len(w)<4 else ' '.join(w[:2]),' '.join(w[-2:]),w[0],w[-1],*random.sample(keys,8),'next time','text item'})))
    open('voice_work/audit/blocks.tsv','w',encoding='utf8').write(''.join(f'{a}\t{b}\n' for a,b in out))
    print('candidates',len(out))
else:
    ni={}; keyof={n:k for n,k in rows}
    flagged={l.split('\t')[0] for l in open('voice_work/audit/bad_next.tsv')}
    for l in open('voice_work/audit/blocks_rec.tsv',encoding='utf-8-sig'):
        name,text,conf=l.rstrip('\n').split('\t'); n,side=name.rsplit('_',1)
        isni=text=='next item' and float(conf)>=0.9
        own=len(text.split())>1 and text in keyof[n] and float(conf)>=0.9
        if isni or (n in flagged and not own): ni.setdefault(n,set()).add(side)
    done=[]
    for n,sides in ni.items():
        a,r=load(n); bl=blocks(a,r); st=r//100
        lo=1 if 'h' in sides else 0; hi=len(bl)-1 if 't' in sides else len(bl)
        if hi<=lo: continue
        x=max(0,bl[lo][0]*st-r//12) if lo else 0
        y=min(len(a),bl[hi-1][1]*st+r//5) if hi<len(bl) else len(a)
        save(f'voice_work/leakfix/{n}.wav',a[x:y],r); done.append((n,keyof[n]))
    open('voice_work/audit/cut_done.tsv','w',encoding='utf8').write(''.join(f'{n}\t{k}\n' for n,k in done))
    print('cut',len(done),'head',sum('h' in s for s in ni.values()),'tail',sum('t' in s for s in ni.values()))
