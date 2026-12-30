"""يفك كل المقاطع الحالية إلى wav بتردد 16k في مجلد now16 (دفعات متوازية)."""
import subprocess,os,sys
from concurrent.futures import ThreadPoolExecutor
A='F:/school/english_app/'; V=A+'app/src/main/assets/voice/'; O=A+'voice_work/align/now16/'
ff=open(A+'voice_work/align/ffmpeg.txt').read().strip(); os.makedirs(O,exist_ok=True)
n=sorted(f[:-4] for f in os.listdir(V) if f.endswith('.m4a'))
todo=[x for x in n if not os.path.exists(O+x+'.wav') or os.path.getmtime(O+x+'.wav')<os.path.getmtime(V+x+'.m4a')]
def run(b):
    c=[ff,'-y','-loglevel','error','-nostdin']
    for x in b: c+=['-i',V+x+'.m4a']
    for i,x in enumerate(b): c+=['-map',f'{i}:a','-ac','1','-ar','16000',O+x+'.wav']
    return subprocess.run(c,capture_output=True,text=True).stderr[-300:]
bs=[todo[i:i+40] for i in range(0,len(todo),40)]
with ThreadPoolExecutor(4) as p:
    for e in p.map(run,bs):
        if e: print(e)
print(len(n),'todo',len(todo),'have',len(os.listdir(O)))
