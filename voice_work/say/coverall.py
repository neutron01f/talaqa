import sys,time; sys.path.insert(0,'voice_work/say')
from cover import *
if __name__=='__main__':
    i,m=int(sys.argv[1]),int(sys.argv[2]); t=time.time()
    T={l.split('\t')[0]:int(l.split('\t')[1]) for l in open(A+'timings.tsv',encoding='utf8') if l.split('\t')[1].isdigit()}
    done={}; [done.update(json.load(open(f'voice_work/say/cover{j}.json'))) for j in (0,1)]
    N=[n for n in sorted(K,key=lambda n:int(n[2:])) if n not in done][i::m]; todo=[]
    for n in N:
        o=next((p for d in ('wav_backup','new_wav','new_wav2') if os.path.exists(p:=f'voice_work/{d}/{n}.wav')),None)
        if o:
            w=wave.open(o)
            if 1000*w.getnframes()/w.getframerate()-T.get(n,0)>90: todo.append(n)
    print(i,'entries',len(N),'original clearly longer',len(todo),int(time.time()-t),'s',flush=True)
    R=dict(map(job,todo)); json.dump(R,open(f'voice_work/say/coverx{i}.json','w')); print(i,'done',int(time.time()-t),'s')
