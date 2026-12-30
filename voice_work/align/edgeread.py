import os
F={}
for l in open('feats.tsv',encoding='utf8'):
    r=l.rstrip('\n').split('\t')
    if len(r)>9: F[r[0]]=r
jobs={}; res={}
for i in range(6):
    for l in open(f'edgex_{i}.tsv',encoding='utf8'): jobs[l.split('\t')[0]]=l
for f in [f'edgex_out_{i}.tsv' for i in range(6)]+['edgex_out_r.tsv']:
    if os.path.exists(f):
        for l in open(f,encoding='utf8'):
            r=l.rstrip('\n').split('\t')
            if len(r)>2 and not r[2].startswith('ERROR'): res[r[0]]=r
miss=[n for n in jobs if n not in res]
open('edgex_r.tsv','w',encoding='utf8').write(''.join(jobs[n] for n in miss))
print('jobs',len(jobs),'read',len(res),'missing',len(miss),miss[:12])
out=[]
for n,r in res.items():
    k=r[1]; best=None
    for x in r[2].split(';'):
        a,t,c=x.split(':'); s,e=map(int,a.split('-')); c=float(c)
        if t==k and c>=.6 and (best is None or e-s<best[1]-best[0]): best=(s,e,c)
    if best: out.append((n,k,best))
open('edge_cut.tsv','w',encoding='utf8').write('\n'.join(f'{n}\t{k}\t{b[0]*10}\t{b[1]*10}\t{b[2]}' for n,k,b in out))
if not miss:
    print(len(out))
    for n,k,b in out: print(n[2:],k[:44],b,F[n][9])
