import io, random
V='F:/school/english_app/app/src/main/assets/voice.tsv'
O='F:/school/english_app/voice_work/align/'
seen={}
for l in io.open(V,encoding='utf8').read().splitlines():
    if '\t' in l:
        k,n=l.split('\t')[:2]; seen.setdefault(n,k)
allj=sorted(seen.items(), key=lambda x:x[0])
multi=[(n,k) for n,k in allj if len(k.split())>1]
random.seed(5)
test=random.sample([x for x in multi if 4<=len(x[1].split())<=16],300)
w=lambda f,rows: io.open(O+f,'w',encoding='utf8',newline='\n').write(''.join(f'{n}\t{k}\n' for n,k in rows))
w('jobs_all.tsv',allj); w('jobs_test.tsv',test)
print(len(allj),len(multi),sum(len(k.split()) for n,k in multi))
