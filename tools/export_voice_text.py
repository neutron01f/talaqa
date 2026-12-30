import re,os
A='app/src/main/assets/'
def rd(f): return re.sub(r'\{[rgbop]:([^{}]*)\}',r'\1',open(A+f,encoding='utf8').read()).replace('\r','').split('\n')
eng=lambda t: bool(re.search('[A-Za-z]{2}',t)) and not re.search('[\u0621-\u064a]',t)
def uniq(x):
    seen=set(); out=[]
    for t in x:
        t=' '.join(t.split())
        if t and t.lower() not in seen: seen.add(t.lower()); out.append(t)
    return out
END=re.compile(r'(?<=[.!?]["”\'»])\s+(?=["“«]?[A-Z])|(?<=[.!?])\s+(?=["“«]?[A-Z])')
def lines(l):
    p=l.split('|'); e=END.split(p[0].strip()); a=re.split(r'(?<=[.!?؟])\s+',p[1].strip() if len(p)>1 else '')
    return e if len(e)==len(a) else [p[0].strip()]
stories=[x for l in rd('stories.txt') if l and l[0]!='@' for x in lines(l)]
_unused=[l.split('|')[0] for l in rd('stories.txt') if l and l[0]!='@']
stitles=[l[1:].split('|')[0] for l in rd('stories.txt') if l.startswith('@')]
talks=[l.split('|')[1] for l in rd('talks.txt') if l and l[0]!='@' and '|' in l]
ttitles=[l[1:].split('|')[0] for l in rd('talks.txt') if l.startswith('@')]
a1=[l[3:].split('|')[0] for l in rd('a1.txt') if re.match(r'[A-Z]: ',l)]
book=[c for l in rd('book.txt') if l[1:2]==':' for c in l[3:].split('|')]
sounds=[]
for l in rd('sounds.txt'):
    if l[:2] in('S:','C:','V:'): sounds+=l[3:].split('|')
lessons=[c for l in rd('lessons.txt') if l[:2] in('S:','W:') for c in l[3:].split('|')]
vocab=[l.split('|') for l in rd('words.tsv') if '|' in l and l[0]!='#']
prompts=[l.split('|')[0] for l in rd('prompts.txt') if '|' in l]
institute=uniq([t for t in book+lessons+sounds if eng(t)])
other=uniq([t for t in a1+[p[2] for p in vocab]+prompts if eng(t) and ' ' in t.strip()])
everything=stitles+stories+ttitles+talks+a1+book+sounds+lessons+[p[0] for p in vocab]+[p[2] for p in vocab]+prompts
words=uniq(sorted({w.lower() for t in everything for w in re.findall(r"[A-Za-z]+(?:['’][A-Za-z]+)*",t) if len(w)>1}))
dictw=uniq([l.split('|')[0] for l in rd('glossary.tsv') if '|' in l and l.split('|')[0].lower() not in set(words) and len(l.split('|')[0])>1])
groups=[('2_words',words,80),('3_institute',institute,50),('4_sentences',other,50),('5_stories',uniq(stitles+stories),40),('6_conversations',uniq(ttitles+talks),40),('7_dictionary_extra',dictw,80)]
os.makedirs('gemini_voice',exist_ok=True)
for name,items,n in groups:
    os.makedirs(f'gemini_voice/{name}',exist_ok=True)
    for i in range(0,len(items),n):
        open(f'gemini_voice/{name}/{name}_{i//n+1:03d}.txt','w',encoding='utf-8-sig').write('\n'.join(items[i:i+n])+'\n')
    ch=sum(map(len,items)); print(name,len(items),'files',(len(items)+n-1)//n,'chars',ch,'hours~',round(ch/ (14*3600),1))
