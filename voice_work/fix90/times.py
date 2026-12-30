# Where every spoken block starts in the finished clips, next to the aligner's word starts.
import sys,json; sys.path.insert(0,'voice_work/say'); from islands import *; from pad import pad,wr
W='voice_work/fix90/'; AL={l.split('\t')[0]:l.rstrip('\n').split('\t') for l in open(W+'al.tsv',encoding='utf-8-sig')}
L=[]
for l in open(W+'jobs.tsv',encoding='utf8'):
    n,t=l.rstrip('\n').split('\t'); x=np.frombuffer(subprocess.run([ff,'-v','error','-i',W+f'm4a/{n}.m4a','-ac','1','-ar','16000','-f','s16le','-'],capture_output=True).stdout,np.int16).astype(np.float32)/32768
    e=env(x); b=blocks(e,10); print(n,t,'\n   blocks',' '.join(f'{p*10}-{q*10}' for p,q in b),'\n   words ',' '.join(f'{w}:{s}' for w,s in zip(t.split(),AL[n][10].split(','))))
    p=W+f'p/{n}.wav'; wr(p,pad(x*32768)); L.append('F:/school/english_app/'+p)
for t in (0,1): open(W+f'l{t}.txt','w').write('\n'.join(L[t::2]))
for n,a,b in (('v_15550',60,1300),('v_15551',1900,3700),('v_15557',60,1600),('v_15556',0,700),('v_1598',0,700)):
    e=env(np.frombuffer(subprocess.run([ff,'-v','error','-i',W+f'm4a/{n}.m4a','-ac','1','-ar','16000','-f','s16le','-'],capture_output=True).stdout,np.int16).astype(np.float32)/32768); print(n,' '.join(f'{t}:{int(20*np.log10(e[t//10]+1e-5))}' for t in range(a,b,30)))
