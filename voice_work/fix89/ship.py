import json,subprocess,shutil,os,wave,glob,imageio_ffmpeg
ff=imageio_ffmpeg.get_ffmpeg_exe(); A='app/src/main/assets/'; TM=json.load(open('voice_work/fix89/tm.json')); D={}
if not os.path.exists('voice_work/fix89/old/timings.tsv'): shutil.copy2(A+'timings.tsv','voice_work/fix89/old/timings.tsv')
for n in TM:
    old=f'voice_work/fix89/old/{n}.m4a'
    if not os.path.exists(old): shutil.copy2(A+f'voice/{n}.m4a',old)
    w=f'voice_work/fix89/wav/{n}.wav'; o=wave.open(w); D[n]=round(1000*o.getnframes()/o.getframerate())
    subprocess.run([ff,'-y','-v','error','-i',w,'-ac','1','-ar','44100','-c:a','aac','-b:a','96k','-movflags','+faststart',A+f'voice/{n}.m4a'],check=True)
b=open(A+'timings.tsv','rb').read(); nl='\r\n' if b'\r\n' in b else '\n'; L=b.decode('utf8').split(nl); c=0
for i,l in enumerate(L):
    n=l.split('\t')[0]
    if n in TM: L[i]=f"{n}\t{D[n]}\t{','.join(map(str,TM[n]))}"; c+=1
open(A+'timings.tsv','wb').write(nl.join(L).encode('utf8')); print('clips',len(TM),'timing lines',c)
