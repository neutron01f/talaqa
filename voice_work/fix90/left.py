# every line of the book and the talks: is there still text without a recording?
import re
A='app/src/main/assets/'; V={l.split('\t')[0] for l in open(A+'voice.tsv',encoding='utf8')}
K=open('app/src/main/java/com/iqadam/english/Library.kt',encoding='utf8').read()
S=re.findall(r'"([^"]+)" to "',K[K.index('val SOUNDS'):K.index('private val SOUND ')]); SR=re.compile('(?<![A-Za-z0-9/])/('+'|'.join(sorted(map(re.escape,S),key=len,reverse=True))+')/(?![A-Za-z0-9])')
key=lambda t:' '.join(w for w in re.sub("[^A-Za-z' ]",' ',t).split(' ') if w).lower()
def rec(t):
    if SR.search(t): return []
    if key(t) in V: return [1]
    c=[key(x) for x in t.split(', ') if key(x)]
    if c and all(x in V for x in c): return c
    s=[key(x) for x in re.split(r'(?<=[.!?])["”’)]?\s+',t.strip())]; return s if len(s)>1 and all(x in V for x in s) else []
def ok(t):
    if rec(t): return True
    at=0; P=[]
    for m in SR.finditer(t): P.append(t[at:m.start()]); at=m.end()
    P.append(t[at:]); return all(len(rec(p))==1 for p in P if key(p))
tot=0; out=[]
for l in open(A+'book.txt',encoding='utf8'):
    if len(l)<3 or l[1]!=':': continue
    t=re.sub(r'\{\w:([^}]*)\}',r'\1',l[2:].strip()); t=', '.join(x.strip() for x in t.split('|')) if '|' in t else t
    if key(t):
        tot+=1
        if not ok(t): out.append(t)
print('book lines',tot,'without a recording',len(out)); print(out[:40])
tk=[l.split('|')[1] for l in open(A+'talks.txt',encoding='utf8') if l.count('|')>=2 and l[0]!='@']; print('talk lines',len(tk),'without',[t for t in tk if key(t) and not ok(t)][:20])
