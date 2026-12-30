# إرجاع "here it is" التي حذفها قصّ سابق من v_14491
import io, subprocess, numpy as np
A='F:/school/english_app/voice_work/align/'; ff=open(A+'ffmpeg.txt').read().strip(); R=44100
x=np.frombuffer(subprocess.run([ff,'-v','error','-i','F:/school/english_app/voice_work/m4a_before_leakfix/v_14491.m4a','-f','s16le','-ac','1','-ar',str(R),'-'],capture_output=True,check=True).stdout,dtype='<i2')
y=x[0:int(R*3.50)].astype(np.float32)
n=int(R*.03); y[-n:]*=np.linspace(1,0,n)
subprocess.run([ff,'-v','error','-y','-f','s16le','-ar',str(R),'-ac','1','-i','-','-c:a','aac','-b:a','96k','F:/school/english_app/app/src/main/assets/voice/v_14491.m4a'],input=y.astype('<i2').tobytes(),check=True)
io.open(A+'fixed_jobs.tsv','w',encoding='utf8').write("v_14491\there it is and i've already explained this twice on the phone\n")
