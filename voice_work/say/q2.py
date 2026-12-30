import sys,json; sys.path.insert(0,'voice_work/say'); from parts import *; from res import K
from multiprocessing import Pool
R={}; [R.update(json.load(open(f'voice_work/say/coverx{i}.json'))) for i in (0,1,2)]
L=sorted([n for n,v in R.items() if v and (v['pre']>=30 or v['post']>=60 or v['c']<.93)],key=lambda n:int(n[2:]))
def f(n):
    try: return n,cut(n,'voice_work/say/q2')
    except Exception as e: return n,[]
if __name__=='__main__':
    with ThreadPoolExecutor(3) as ex: M=dict(ex.map(f,L))
    json.dump(M,open('voice_work/say/q2.json','w')); w=[];p=[]
    for n,c in M.items(): (p if ' ' in K.get(n,'') else w).extend('F:/school/english_app/'+x[0] for x in c)
    for t in (0,1): open(f'voice_work/say/q2w{t}.txt','w').write('\n'.join(w[t::2])); open(f'voice_work/say/q2p{t}.txt','w').write('\n'.join(p[t::2]))
    print(len(R),'left-out',len(L),'parts',len(w),len(p))
