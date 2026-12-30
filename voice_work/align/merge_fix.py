import io, os, shutil
A='F:/school/english_app/voice_work/align/'
S='F:/school/english_app/app/src/main/assets/'
W='F:/school/english_app/voice_work/'
new={r[0]:(r[2],r[10]) for r in (l.split('\t') for l in io.open(A+'fixed_align.tsv',encoding='utf8').read().splitlines())}
out=[]
for l in io.open(S+'timings.tsv',encoding='utf8').read().splitlines():
    n=l.split('\t')[0]
    if n=='v_2824': continue
    if n in new: l='%s\t%s\t%s'%(n,new[n][0],new[n][1])
    out.append(l+'\n')
io.open(S+'timings.tsv','w',encoding='utf8',newline='\n').write(''.join(out))
# "when can you start": ما لها تسجيل سليم؛ تُترك صامتة بدل أن تقول next item
raw=io.open(S+'voice.tsv','rb').read()
keep=[l for l in raw.split(b'\n') if not l.rstrip(b'\r').endswith(b'\tv_2824')]
shutil.copy2(S+'voice.tsv',W+'voice.before_leakfix2.tsv')
io.open(S+'voice.tsv','wb').write(b'\n'.join(keep))
os.makedirs(W+'m4a_before_leakfix2',exist_ok=True)
if os.path.exists(S+'voice/v_2824.m4a'): shutil.move(S+'voice/v_2824.m4a',W+'m4a_before_leakfix2/v_2824.m4a')
print('timings',len(out),'voice.tsv lines removed',len(raw.split(b'\n'))-len(keep))
