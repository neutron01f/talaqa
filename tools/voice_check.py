"""python -I -X utf8 tools/voice_check.py [مجلد wav]  — يفحص كل مقطع صوتي: هل فيه كلام زائد من السطر المجاور؟
الكلمة المفردة يجب أن يكون صوتها جزيرة واحدة؛ وأي جزيرة أخرى (بعد سكتة ≥ 80ms) تُعدّ تسرّبًا من السطر التالي أو السابق."""
import sys,os,collections
ROOT=os.path.dirname(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0,ROOT+'/tools')
from seg import *
folder=ROOT+'/voice_work/wav_backup'; part,parts=int(sys.argv[1]),int(sys.argv[2])
rows=[l.rstrip('\n').split('\t') for l in open(ROOT+'/app/src/main/assets/voice.tsv',encoding='utf8') if '\t' in l]
bad=[]; checked=0
for key,name in [r for r in rows if len(r[0].split())==1][part::parts]:
    path=f'{folder}/{name}.wav'
    if not os.path.exists(path): continue
    a,r,_=load(path); seg,_=segments(a,r,400,8); seg=[(x,y) for x,y in seg if y-x>=4]; checked+=1
    words=len(key.split())
    if words==1 and len(seg)>1:
        sizes=sorted(((y-x) for x,y in seg),reverse=True); bad.append((name,key,len(seg),'extra word after/before'))
print('checked',checked,'suspect',len(bad),flush=True)
open(ROOT+f'/voice_work/suspects_{part}.txt','w',encoding='utf8').write('\n'.join('\t'.join(map(str,b)) for b in bad))
