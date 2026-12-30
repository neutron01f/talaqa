# Pack Z5 (Z_005.wav, 20 lines): cut each line, shorten long pauses, level it, encode it.
import sys,json,subprocess,wave,numpy as np; sys.path.insert(0,'voice_work/say'); from islands import env,ff
W='voice_work/fix90/'; w=wave.open('voice_work/z5_in/gemini_voice/audio/Z_005.wav'); r=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)
B=json.load(open('voice_work/say/z5b/blocks.json')); 
for j,t in ((4,7830),(58,104800),(68,119880)): B[j][0]=t   # a breath stood in front of these three
S=[(0,0),(2,2),(4,5),(7,9),(11,12),(14,14),(16,16),(18,19),(21,22),(24,25),(27,34),(36,40),(42,48),(50,50),(52,52),(54,56),(58,60),(62,64),(66,66),(68,68)]
M=[l.rstrip('\n').split('\t') for l in open('voice_work/z5_map.tsv',encoding='utf8')]; V={}
for l in open('app/src/main/assets/voice.tsv',encoding='utf8'): k,_,n=l.rstrip('\r\n').partition('\t'); V[k]=n
nxt=15545; N=json.load(open(W+'names.json')) if len(sys.argv)>1 else {}
for i,k,t in M:
    if k in N: continue
    if k in V: N[k]=V[k]
    else: N[k]=f'v_{nxt}'; nxt+=1
json.dump(N,open(W+'names.json','w'),indent=0)
res=lambda y: np.interp(np.arange(0,len(y),r/16000),np.arange(len(y)),y)/32768
LEAD,TAIL,CAP=60,90,400; at=lambda ms:int(ms*r/1000)
for (i,k,t),(a,b) in zip(M,S):
    parts=[]
    for j in range(a,b+1):
        s=B[j][0]-(LEAD if j==a else min(CAP//2,(B[j][0]-B[j-1][1])//2)); e=B[j][1]+(TAIL if j==b else min(CAP//2,(B[j+1][0]-B[j][1])//2))
        p=x[max(0,at(s)):at(e)].copy(); 
        if s<0: p=np.concatenate([np.zeros(at(-s)),p])
        f=at(8); p[:f]*=np.linspace(0,1,f); p[-f:]*=np.linspace(1,0,f); parts.append(p)
    y=np.concatenate(parts); loud=20*np.log10(np.sort(env(res(y)))[-8:].mean()); g=min(10**((-11-loud)/20),29000/abs(y).max()); y=y*g
    n=N[k]; o=wave.open(W+f'wav/{n}.wav','w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(r); o.writeframes(np.clip(y,-32767,32767).astype('<i2').tobytes()); o.close()
    subprocess.run([ff,'-y','-v','error','-i',W+f'wav/{n}.wav','-ac','1','-ar','44100','-c:a','aac','-b:a','96k','-movflags','+faststart',W+f'm4a/{n}.m4a'],check=True)
    print(i,n,len(y)*1000//r,'ms loud',round(loud),'gain %.2f'%g,t)
open(W+'jobs.tsv','w',encoding='utf8',newline='\n').write(''.join(f'{N[k]}\t'+t.replace('.','').replace('?','').replace(',','').replace(':','').replace('-',' ')+'\n' for i,k,t in M))
