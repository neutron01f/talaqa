"""كتلة طرفية منفصلة: لو شلناها هل يبقى النص كامل؟"""
J=[]
for l in open('feats.tsv',encoding='utf8'):
    r=l.rstrip('\n').split('\t')
    if len(r)<10 or r[1]=='?': continue
    n,k=r[:2]; G=[]
    for b in r[9].split(';'):
        t,p=b.split(':'); s,e=map(int,t.split('-'))
        if float(p)<-20: continue
        if G and s-G[-1][1]<300: G[-1][1]=e
        else: G.append([s,e])
    if len(G)<2: continue
    w=k.split(); L=int(r[2])
    alt=[' '.join(w[i:]) for i in (1,2,3) if i<len(w)]+[' '.join(w[:-i]) for i in (1,2,3) if i<len(w)]+[' '.join(w[1:-1])]*(len(w)>2)
    f=G[0][1]-G[0][0]<=1000; b=G[-1][1]-G[-1][0]<=1000
    R=[]
    if f: R.append((G[1][0],G[-1][1]))
    if b: R.append((G[0][0],G[-2][1]))
    if f and b and len(G)>2: R.append((G[1][0],G[-2][1]))
    # كلمة وحدها تتكرر أو يسبقها شي
    if R: J.append(f'{n}\t{k}\t{"|".join(dict.fromkeys(a for a in alt if a and a!=k))}\t'+','.join(f'{s//10}-{e//10}' for s,e in R)+'\n')
print(len(J)); m=(len(J)+5)//6
for i in range(6): open(f'edgex_{i}.tsv','w',encoding='utf8').write(''.join(J[i*m:(i+1)*m]))
