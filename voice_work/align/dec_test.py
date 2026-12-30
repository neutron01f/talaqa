import io,subprocess
A='F:/school/english_app/voice_work/align/'
ff=open(A+'ffmpeg.txt').read().strip()
for l in io.open(A+'jobs_test.tsv',encoding='utf8').read().splitlines():
    n=l.split('\t')[0]
    subprocess.run([ff,'-v','error','-y','-i',f'F:/school/english_app/app/src/main/assets/voice/{n}.m4a','-ac','1','-ar','16000',A+f'rec/{n}.wav'],check=True)
