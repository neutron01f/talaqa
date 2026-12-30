import sys; sys.path[:0]=['voice_work/fix89']
from make import *; from islands import env
import re
def fade(x,r,ms): m=int(ms*r/1000); x=x.copy(); x[-m:]*=np.linspace(1,0,m)**1.5; return x
def rms(x): return float(np.sqrt((x**2).mean()))
x=wav(orig('v_3420')); f=np.fft.rfftfreq(400,1/16000)
if __name__=='__main__' and len(sys.argv)>1:
    print(' '.join(f'{t}:{int(10*np.log10((s:=np.abs(np.fft.rfft(x[t*16:t*16+400]*np.hanning(400)))**2).sum()+1e-9))}/{int(99*s[f>2500].sum()/(s.sum()+1e-12))}' for t in range(500,1000,10))); sys.exit()
a,r=seg('v_14940',370,995); save('v_12413',np.concatenate([fade(a,r,130),np.zeros(int(.05*r))]),r,[70,170])
a,r=seg('v_3477',585,1090); save('v_1211',np.concatenate([np.zeros(int(.05*r)),fade(a,r,120),np.zeros(int(.05*r))]),r,[50,150])
a,r=seg('v_14607',270,1130); save('v_14520',np.concatenate([fade(a,r,25),np.zeros(int(.06*r))]),r,[60,190,420])
join('v_14519',seg('v_12526',0,590),seg('v_14606',575,1100),25,[70,200,490,670])
Z,B=652,880   # middle of z in 'pen is in', inside the b closure before 'box'
(a,r),(b,_),(c,_)=seg('v_3624',0,495),seg('v_3420',Z,B),seg('v_12566',95,720)
g=rms(a[int(.42*r):int(.46*r)])/rms(b[int(.06*r):int(.12*r)]); b=b*min(1.3,max(.7,g))
m=int(.02*r); w=np.linspace(0,1,m); y=np.concatenate([a[:-m],a[-m:]*np.sqrt(1-w)+b[:m]*np.sqrt(w),b[m:]]); n=int(.008*r); w=np.linspace(0,1,n)
bs=len(y)/r*1000; save('v_1598',np.concatenate([y[:-n],y[-n:]*(1-w)+c[:n]*w,c[n:]]),r,[70,160,430,560,680,int(bs)])
json.dump(TM,open('voice_work/fix89/tm.json','w')); print(TM)
# "Tongue: mid-high, forward" went on into the next line ("Lips: relaxed")
part('v_016',60,1860,starts=[60,330,500,1410]); json.dump(TM,open('voice_work/fix89/tm.json','w'))
# "The rock is in the box" went on into the next heading ("Lesson 5")
part('v_115',70,1520,starts=[60,150,530,730,970,1040]); json.dump(TM,open('voice_work/fix89/tm.json','w'))
# ... and it had no "Tongue" at its start: the single word goes in front, as in the other lines
a,r=rd(orig(V['tongue'])); a=a[int(.225*r):]   # a click and 200 ms of silence stood in front of it
save(V['tongue'],a,r,[40]); b,r2=rd('voice_work/fix89/wav/v_016.wav'); assert r==r2
pk=lambda x: max(rms(x[i:i+r//50]) for i in range(0,len(x)-r//50,r//100)); g=min(1.5,max(.67,pk(b)/pk(a))); print('level',round(g,2)); a=a*g; d=round(1000*len(a)/r)
save('v_016',np.concatenate([a,np.zeros(int(.04*r)),b]),r,[40,d+100,d+370,d+1450]); json.dump(TM,open('voice_work/fix89/tm.json','w'))
# three more lines of the book that ran on into the next line
part('v_004',60,690,tail=30,starts=[60,250,480]); part('v_167',90,2860,starts=[60,370,730,1020,1410,2140,2180,2580]); part('v_196',60,5750,starts=[60,520,1040,1260,1530,2180,3220,3840,4180,4400,4620,5020,5330,5430])
json.dump(TM,open('voice_work/fix89/tm.json','w'))
