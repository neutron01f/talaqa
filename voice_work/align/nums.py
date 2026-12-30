import re,os
A='F:/school/english_app/app/src/main/assets/'
vk=lambda s:' '.join(re.sub(r"[^A-Za-z' ]",' ',re.sub(r'\{[a-z]:|\}','',s)).lower().split())
book=[vk(l) for l in open(A+'book.txt',encoding='utf8')]
N='one two three four five six seven eight nine ten eleven twelve number point'.split()
J=[]
for l in open('feats.tsv',encoding='utf8'):
    r=l.rstrip('\n').split('\t')
    if len(r)<10 or r[1]=='?': continue
    n,k=r[:2]; G=[]
    for b in r[9].split(';'):
        t,p=b.split(':'); s,e=map(int,t.split('-'))
        if float(p)<-20: continue
        if G and s-G[-1][1]<330: G[-1][1]=e
        else: G.append([s,e])
    if len(G)<2: continue
    c=[(s,e) for i,(s,e) in enumerate(G) if 120<=e-s<=1000]
    if not c: continue
    w=k.split(); alt=['next','item','next item']+N+[f'{x} {y}' for x in ('next item','next') for y in N[:10]]+[f'{x} {w[0]}' for x in N[:10]]
    alt+=[' '.join(w[i:j]) for i in range(len(w)) for j in range(i+1,min(i+6,len(w))+1)]
    near=[i for i,b in enumerate(book) if ' '+k+' ' in ' '+b+' ']
    if len(near)<4:
        for i in near:
            for q in (i-1,i+1,i+2):
                if 0<=q<len(book) and book[q]:
                    v=book[q].split(); alt+=[' '.join(v[:m]) for m in (1,2,3)]+[' '.join(v[-m:]) for m in (1,2)]
    J.append(f'{n}\t{k}\t{"|".join(dict.fromkeys(a for a in alt if a))}\t'+','.join(f'{s//10}-{e//10}' for s,e in c)+'\n')
print(len(J)); k=(len(J)+4)//5
for i in range(5): open(f'nums_{i}.tsv','w',encoding='utf8').write(''.join(J[i*k:(i+1)*k]))
