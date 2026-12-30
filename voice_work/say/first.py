# Is the first / last word there? Forced choice between the whole text and the text without its first or last word.
import sys,json; sys.path.insert(0,'voice_work/say'); from parts import *; from res import K
import os
os.makedirs('voice_work/say/fw',exist_ok=True)
C={}; [C.update(json.load(open(f'voice_work/say/{f}.json'))) for f in ('cover0','cover1','coverx0','coverx1','coverx2')]
M=json.load(open('voice_work/say/q2.json')); M.update(json.load(open('voice_work/say/q.json')))
L=[]
for n,c in M.items():
    v=C.get(n); k=K.get(n,'')
    if not v or ' ' not in k: continue
    s,e=v['s'],v['s']+v['app']
    for f,a,b in c:
        ins=min(b,e)-max(a,s); g=(s-b) if b<=s+40 else (a-e)
        if (ins>40 and (a<s-40 or b>e+40)) or (ins<=40 and -200<g<250): L.append(n); break
J=[]
def f(n):
    k=K[n].split(); x=m4a(n)
    for tag,y in (('h',x[:int(16000*2.6)]),('t',x[-int(16000*2.6):])):
        pass
    wr(f'voice_work/say/fw/{n}.wav',pad(x*32768))
    full=' '.join(k); alts=[full,' '.join(k[1:]),' '.join(k[2:]),' '.join(k[:-1]),' '.join(k[:-2]),'item '+full,'next item '+full,full+' next']
    return f'F:/school/english_app/voice_work/say/fw/{n}.wav\t'+'|'.join(a for a in dict.fromkeys(alts) if a)
with ThreadPoolExecutor(3) as ex: J=list(ex.map(f,L))
for t in (0,1): open(f'voice_work/say/fw{t}.tsv','w').write('\n'.join(J[t::2]))
print(len(J))
