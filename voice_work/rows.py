import re,io
seen=[]
for f in ('assets/book.txt','assets/homework.txt'):
    for l in io.open(f,encoding='utf-8-sig'):
        l=l.rstrip('\n').strip()
        tags=('P:','H:','T:','L:') if 'book' in f else ('P:',)
        if l[:2] not in tags: continue
        t=l[2:].strip()
        t=re.sub(r'\{\w+:([^}]*)\}',r'\1',t).strip()
        words=[w for w in re.findall(r"[A-Za-z']{2,}",t)]
        if len(words)>=2 and not re.search(r'[\u0621-\u064A]',t) and t not in seen: seen.append(t)
io.open('F:/school/english_app/voice_work/rows.txt','w',encoding='utf8').write(''.join(f'{i}\t{t}\n' for i,t in enumerate(seen)))
print(len(seen),sum(map(len,seen)))
