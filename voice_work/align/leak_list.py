# المقاطع التي سُمع فيها "next item" سابقًا: نفكّها من ملفات التطبيق الحالية لإعادة الفحص
import io,subprocess
W='F:/school/english_app/voice_work/'; A=W+'align/'
ff=open(A+'ffmpeg.txt').read().strip()
rows=[l.split('\t')[:2] for l in io.open(W+'audit/bad_next.tsv',encoding='utf-8-sig').read().splitlines() if '\t' in l]
names={}
for l in io.open('F:/school/english_app/app/src/main/assets/voice.tsv',encoding='utf8').read().splitlines():
    if '\t' in l: k,n=l.split('\t')[:2]; names.setdefault(n,k)
out=[]
for n,_ in rows:
    if n not in names: continue
    subprocess.run([ff,'-v','error','-y','-i',f'F:/school/english_app/app/src/main/assets/voice/{n}.m4a','-ac','1','-ar','16000',A+f'leak/{n}.wav'],check=True)
    out.append(f'{n}\t{names[n]}\n')
io.open(A+'leak_jobs.tsv','w',encoding='utf8').write(''.join(out))
print(len(out))
