import sys,json,wave,numpy as np; sys.path.insert(0,'voice_work/say'); from parts import orig,wav; from pad import pad,wr
from res import V,K
O='voice_work/fix89/wav/'; TM={}
def rd(p):
    w=wave.open(p); r=w.getframerate(); x=np.frombuffer(w.readframes(w.getnframes()),np.int16)[::w.getnchannels()].astype(np.float32); return x,r
def save(n,x,r,starts):
    f=int(.008*r); x=x.copy(); x[:f]*=np.linspace(0,1,f); x[-f:]*=np.linspace(1,0,f)
    o=wave.open(O+n+'.wav','w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(r); o.writeframes(np.clip(x,-32767,32767).astype('<i2').tobytes()); o.close()
    y=np.interp(np.arange(0,len(x),r/16000),np.arange(len(x)),x); wr('voice_work/fix89/p/'+n+'.wav',pad(y)); TM[n]=starts
def part(n,a,b,lead=60,tail=80,out=None,starts=None):
    x,r=rd(orig(n)); s=int((a-lead)*r/1000); pre=np.zeros(max(0,-s),np.float32); y=np.concatenate([pre,x[max(0,s):int((b+tail)*r/1000)]]); save(out or n,y,r,starts or [lead])
# words: the right block of the original (ms)
for k,a,b in [('pot',70,440),('get',70,480),('hint',300,610),('cook',60,380),('lick',70,460),('duffel',130,610),('dummy',60,520),('dumpling',60,610),('dusk',60,570),('dissuade',190,670),('leak',1580,1970),('sink',200,660),('witch',10,490),('experiment',60,850),('expressive',60,770)]: part(V[k],a,b)
x,r=rd(orig(V['no'])); save(V['know'],x,r,[60])
def seg(n,a,b): x,r=rd(orig(n)); return x[int(a*r/1000):int(b*r/1000)],r
def join(out,p,q,ms,starts):
    (a,r),(b,r2)=p,q; assert r==r2; m=int(ms*r/1000); w=np.linspace(0,1,m); save(out,np.concatenate([a[:-m],a[-m:]*np.sqrt(1-w)+b[:m]*np.sqrt(w),b[m:]]),r,starts)
if __name__=='__main__':
    json.dump(TM,open('voice_work/fix89/tm.json','w')); print(len(TM),TM)
