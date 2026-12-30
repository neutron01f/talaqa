"""فقرات قصص لها تسجيل واحد: تُقص إلى جملها عند أطول سكتة بين الجملتين، حسب توقيت الكلمات."""
import io,re,subprocess,sys,os,wave
import numpy as np
A='F:/school/english_app/'; S=A+'app/src/main/assets/'; W=A+'voice_work/'; AL=W+'align/'
ff=open(AL+'ffmpeg.txt').read().strip(); RATE=44100
key=lambda t:' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
voice=dict(l.rstrip('\r').split('\t') for l in io.open(S+'voice.tsv',encoding='utf8').read().split('\n') if '\t' in l)
tim={l.split('\t')[0]:[int(x) for x in l.split('\t')[2].split(',')] for l in io.open(S+'timings.tsv',encoding='utf8').read().splitlines()}
END=re.compile(r'(?<=[.!?])\s+(?=["“]?[A-Z])|(?<=[.!?]["”\'])\s+(?=["“]?[A-Z])')
def pcm(p): return np.frombuffer(subprocess.run([ff,'-v','error','-i',p,'-f','s16le','-ac','1','-ar',str(RATE),'-'],capture_output=True,check=True).stdout,dtype='<i2')
def encode(x,path):
    x=x.astype(np.float32); a,b=int(RATE*.01),int(RATE*.03); x[:a]*=np.linspace(0,1,a); x[-b:]*=np.linspace(1,0,b)
    subprocess.run([ff,'-v','error','-y','-f','s16le','-ar',str(RATE),'-ac','1','-i','-','-c:a','aac','-b:a','96k',path],input=x.astype('<i2').tobytes(),check=True)
if __name__=='__main__':
    new=[];num=max(int(v[2:]) for v in voice.values() if v[2:].isdigit())+1
    os.makedirs(W+'story_split',exist_ok=True)
    for l in io.open(S+'stories.txt',encoding='utf8').read().replace('\r','').split('\n'):
        if '|' not in l or l.startswith('@'): continue
        en=l.split('|')[0].strip(); sent=END.split(en)
        if all(key(x) in voice for x in sent) or key(en) not in voice: continue
        clip=voice[key(en)]; t=tim[clip]; x=pcm(S+'voice/'+clip+'.m4a'); h=RATE//200
        e=np.sqrt((x[:len(x)//h*h].reshape(-1,h).astype(np.float32)**2).mean(1))+1; db=20*np.log10(e/np.percentile(e,97))
        cuts=[0];w=0
        for q in sent[:-1]:
            w+=len(key(q).split()); lo=max(t[w-1],t[w]-500)//5; hi=min(t[w]//5+140,len(db))
            z=db[lo:hi]<-32; best=(0,0);i=0
            while i<len(z):
                if z[i]:
                    j=i
                    while j<len(z) and z[j]: j+=1
                    if j-i>best[0]: best=(j-i,lo+(i+j)//2)
                    i=j
                else: i+=1
            cuts.append(best[1]*h); print('   gap ms',best[0]*5,'at',best[1]*5,'word start',t[w])
        cuts.append(len(x)); print(clip,len(x)//441*10,sent)
        for i,q in enumerate(sent):
            if key(q) in voice: print('   has',q); continue
            y=x[cuts[i]:cuts[i+1]]; m=len(y)//h; e=np.sqrt((y[:m*h].reshape(-1,h).astype(np.float32)**2).mean(1))+1; on=np.nonzero(20*np.log10(e/np.percentile(e,97))>-38)[0]
            y=y[max(0,on[0]*h-int(.07*RATE)):min(len(y),on[-1]*h+int(.14*RATE))]
            name=f'v_{num}'; num+=1; encode(y,W+'story_split/'+name+'.m4a'); new.append((key(q),name)); voice[key(q)]=name; print('  ',name,round(len(y)/RATE,2),q)
    io.open(AL+'story_new.tsv','w',encoding='utf8',newline='\n').write(''.join(f'{k}\t{n}\n' for k,n in new)); print(len(new))
