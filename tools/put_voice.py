import sys,wave,array,re,pickle,glob,os
S=sys.argv[1]; sys.path.insert(0,S); from seg import *
RAW='F:/school/english_app/app/src/main/res/raw'
def norm(t): return ' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
def save(path,clip,r):
    w=wave.open(path,'w'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(r); w.writeframes(clip.tobytes()); w.close()
# speech sounds: one pause-separated clip per symbol, in the exported order
names='s z t m n th zh g dh sh uh j d ch k f ng ih iz p b v ae e uu r o oo l ii aa'.split()
a,r,_=load(S+'/batch1/gemini_voice/audio/1_sounds_001.wav'); seg,step=segments(a,r,400,50); assert len(seg)==len(names)
for n,(s,e) in zip(names,seg): save(f'{RAW}/ph_{n}.wav',a[max(0,s*step-step*5):e*step+step*10],r)
got=pickle.load(open(S+'/got.pkl','rb'))
index={}
for line,(clip,r,c) in got.items():
    k=norm(line)
    if len(k)<2 or k in index: continue
    index[k]=f'v_{len(index):03d}'; save(f'{RAW}/{index[k]}.wav',clip,r)
open('F:/school/english_app/app/src/main/assets/voice.tsv','w',encoding='utf8').write(''.join(f'{k}\t{v}\n' for k,v in index.items()))
print(len(names),'sounds',len(index),'lines')
