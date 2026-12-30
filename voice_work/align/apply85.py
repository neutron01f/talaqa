import os,shutil,io
W='F:/school/english_app/voice_work/'; S='F:/school/english_app/app/src/main/assets/'; V=S+'voice/'; BK=W+'m4a_before_85/'; os.makedirs(BK,exist_ok=True)
changed=[]
for d in ('words_fixed3','stage85','story_split'):
    for f in sorted(os.listdir(W+d)):
        if not f.endswith('.m4a'): continue
        if os.path.exists(V+f) and not os.path.exists(BK+f): shutil.copy2(V+f,BK+f)
        shutil.copy2(W+d+'/'+f,V+f); changed.append(f[:-4])
raw=io.open(S+'voice.tsv','rb').read(); have={l.split(b'\t')[0] for l in raw.split(b'\n')}
add=b''
for l in open('story_new.tsv',encoding='utf8'):
    k,n=l.strip().split('\t')
    if k.encode() not in have: add+=f'{k}\t{n}\r\n'.encode()
assert raw.endswith(b'\r\n')
io.open(S+'voice.tsv','wb').write(raw+add)
key={l.split('\t')[1].strip():l.split('\t')[0] for l in open(S+'voice.tsv',encoding='utf8') if '\t' in l}
m=(len(changed)+1)//2
for i in (0,1): open(f'al85_{i}.tsv','w',encoding='utf8').write(''.join(f'{n}\t{key[n]}\n' for n in changed[i*m:(i+1)*m]))
print('changed',len(changed),'keys added',add.count(b'\n'),'backup',len(os.listdir(BK)),'missing files',[n for n in key if not os.path.exists(V+n+'.m4a')][:5])
