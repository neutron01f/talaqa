# Listen to a clip of the app at four small shifts: the recogniser is moody about 10-20 ms, a right word wins at least once.
import sys,json; sys.path.insert(0,'voice_work/say'); from islands import *; from pad import pad,wr; from res import K,load
fix=list(json.load(open('voice_work/fix89/tm.json')))
def ok(pre): return {n for n,h in load(pre).items() if any(w==K[n] for w,_ in h)}
good=ok('wout')|ok('pout')|ok('wpo')|ok('ppo')
F={n.split('/')[-1][:-4]:h for n,h in load('fino').items()}
good|={n for n,h in F.items() if any(w==K[n] and c>.5 for w,c in h)}
N=fix+[n for n in K if n not in good and n not in fix]
def f(n):
    x=m4a(n)*32768; r=[]
    for s in (0,55,105,160,240):
        p=f'voice_work/say/ms/{n}_{s}.wav'; wr(p,pad(np.concatenate([np.zeros(s),x,np.zeros((7*s)%900)]))); r.append(p)
    return n,r
with ThreadPoolExecutor(3) as ex: R=list(ex.map(f,N))
w=[p for n,r in R for p in r if ' ' not in K[n]]; q=[p for n,r in R for p in r if ' ' in K[n]]
for t in (0,1): open(f'voice_work/say/msw{t}.txt','w').write('\n'.join('F:/school/english_app/'+p for p in w[t::2])); open(f'voice_work/say/msp{t}.txt','w').write('\n'.join('F:/school/english_app/'+p for p in q[t::2]))
print('fixed',len(fix),'others',len(N)-len(fix),'listens',len(w),len(q))
