import re,os,collections
A='app/src/main/assets/'
rd=lambda f:open(A+f,encoding='utf-8-sig').read().replace('\r','')
voice=dict(l.split('\t') for l in rd('voice.tsv').split('\n') if '\t' in l)
key=lambda t:' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
SND="s z t m n θ ʒ g ð ʃ ʌ dʒ d tʃ k f ŋ i ɪ iz p b v a æ e u: uː r ɒ ʊ l i: iː ɑː".split()
S=re.compile(r'(?<![A-Za-z0-9/])/('+'|'.join(sorted(SND,key=len,reverse=True))+r')/(?![A-Za-z0-9])')
SENT=re.compile(r'(?<=[.!?])\s+(?=["“]?[A-Z])|(?<=[.!?]["”\'])\s+(?=["“]?[A-Z])')
def rec(t):
    if S.search(t): return []
    if key(t) in voice: return [key(t)]
    c=[y for y in (key(x) for x in t.split(', ')) if y]
    if len(c)>0 and all(x in voice for x in c): return c
    s=[key(x) for x in SENT.split(t.strip())]
    return s if len(s)>1 and all(x in voice for x in s) else []
def parts(t):
    r=rec(t)
    if r: return r
    out=[];at=0
    def pl(x):
        if key(x): out.append(('t',x.strip()))
    for m in S.finditer(t): pl(t[at:m.start()]); out.append(('s',m.group())); at=m.end()
    pl(t[at:])
    res=[]
    for k,x in out:
        if k=='s': res.append(x); continue
        r=rec(x)
        if len(r)!=1: return []
        res.append(r[0])
    return res
bl=lambda f:[ [l for l in b.strip().split('\n') if l.strip()] for b in re.split(r'(?m)^@',rd(f)) if b.strip()]
miss=collections.defaultdict(list)
def chk(k,t):
    t=t.strip()
    if re.search('[A-Za-z]',t) and not parts(t): miss[k].append(t)
END=re.compile(r'(?<=[.!?؟])\s+(?=["“«]?[A-Z\u0621-\u064A])|(?<=[.!?؟]["”\'»])\s+(?=["“«]?[A-Z\u0621-\u064A])')
wordsneed=set()
WR=re.compile(r"[A-Za-z]+(?:['’][A-Za-z]+)*")
def w(t):
    for m in WR.finditer(S.sub(' ',t)): wordsneed.add(m.group().replace('’',"'").lower())
n1=0
for b in bl('stories.txt'):
    for l in b[1:]:
        p=l.split('|')
        e=[x for x in END.split(p[0].strip())]; a=[x for x in END.split(p[1].strip())]
        if len(e)!=len(a): n1+=1; e=[p[0]]
        for x in e: chk('story',x); w(x)
print('story paragraphs not split into lines:',n1)
for b in bl('talks.txt'):
    for l in b[1:]: chk('talk',l.split('|')[1]); w(l.split('|')[1])
col=lambda r:re.sub(r'\{[rgbop]:([^{}]*)\}',r'\1',r)
tr=dict(l.split('\t',1) for l in rd('translations.tsv').split('\n') if '\t' in l)
notr=[]
for b in bl('book.txt'):
    for l in b[1:]:
        if len(l)>3 and l[1]==':':
            t=l[2:].strip(); chk('book',', '.join(col(x) for x in t.split('|'))); w(col(t))
            c=col(t).strip()
            if c not in tr and l[0]!='R' and re.search('[A-Za-z]{3}',c): notr.append((l[0],c))
for b in bl('homework.txt'):
    for l in b[1:]:
        if l.startswith('P: '): chk('hw',l[3:]); w(l[3:]); (l[3:].strip() in tr) or notr.append(('hw',l[3:]))
        else: w(l[3:])
for b in bl('a1.txt'):
    for l in b[1:]:
        if l.startswith('W: '): chk('a1word',l[3:].split('|')[0]); w(l[3:].split('|')[0])
        if l.startswith('S: '): chk('a1sent',l[3:].split('|')[0]); w(l[3:].split('|')[0])
    chk('a1read',' '.join(l[3:] for l in b if l.startswith('R: ')))
for b in bl('sounds.txt'):
    if not any(l.startswith('C: ') for l in b): print('SOUND WITHOUT ROWS',b[0])
    for l in b[1:]:
        if l.startswith('C: '): [chk('sound',x) for x in l[3:].split('|')]
        if l.startswith('S: '): chk('soundS',l[3:]); w(l[3:])
for l in rd('words.tsv').split('\n'):
    if l.strip() and not l.startswith('#'): p=l.split('|'); chk('topic',p[0]); chk('topicEx',p[2])
for b in bl('story_rules.txt'):
    for l in b[1:]: chk('rule',l.split('|')[0]); w(l.split('|')[0])
for b in bl('lessons.txt'):
    for l in b[1:]:
        if l[:2]=='W:': [chk('unitW',x) for x in l[2:].split('|')]
        if l[:2]=='S:': chk('unitS',l[2:]); w(l[2:])
for l in rd('prompts.txt').split('\n'):
    if '|' in l: w(l.split('|')[0])
for k,v in miss.items(): print(k,len(v),v[:12])
mw=sorted(x for x in wordsneed if key(x) not in voice)
print('tappable words',len(wordsneed),'silent',len(mw),mw[:80])
gl=set(l.split('|')[0].strip().lower() for l in rd('glossary.tsv').split('\n') if '|' in l)
for b in bl('a1.txt'): gl|={l[3:].split('|')[0].lower() for l in b if l.startswith('W: ')}
gl|={l.split('|')[0].lower() for l in rd('words.tsv').split('\n') if '|' in l and l[0]!='#'}
def mean(x):
    t=[x,x[:-2] if x.endswith("'s") else x]
    for e in ["s","es","ed","d","ing","ly","er","est"]:
        if x.endswith(e):
            b=x[:-len(e)]; t+=[b,b+'e']
            if len(b)>2 and b[-1]==b[-2]: t.append(b[:-1])
            if b.endswith('i'): t.append(b[:-1]+'y')
    return any(y in gl for y in t)
nm=sorted(x for x in wordsneed if not mean(x)); print('no meaning',len(nm),nm[:120])
print('lines without translation',len(notr),notr[:25])
# homework keys
for b in bl('homework.txt'):
    for l in b[1:]:
        if l.startswith('Q: '):
            p=l[3:].split('|'); ks=p[2].split(' ')
            if not all(k in set(re.split(r"[^a-z']+",p[1].lower())) for k in ks): print('HW model answer fails its own keys:',p)
            if any(c.isdigit() for c in ''.join(ks)): print('digit key',p)
# quizzes
for f in ('lessons.txt','a1.txt'):
    for b in bl(f):
        for l in b[1:]:
            if l.startswith('Q:'):
                p=[x.strip() for x in l[2:].split('|')]
                if len(p)<3 or len(set(p[1:]))!=len(p[1:]): print('QUIZ',f,b[0][:30],p)
        if f=='lessons.txt' and not any(l.startswith('Q:') for l in b): print('unit without quiz',b[0])
nums=[l[3:].split('|')[0] for b in bl('a1.txt') for l in b if l.startswith('W: ')]+[l.split('|')[0] for l in rd('words.tsv').split('\n') if '|' in l and l[0]!='#']
print('number words',[x for x in nums if re.fullmatch('(eleven|twelve|.*teen|thirty|forty|fifty|sixty|seventy|eighty|ninety|thousand|million).*',x.lower())])
print('multi/apostrophe words',[x for x in nums if ' ' in x or "'" in x or '-' in x][:60])
