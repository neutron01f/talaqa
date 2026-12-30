import sys,json,re; sys.path.insert(0,'voice_work/say'); from showq import *
from collections import Counter,defaultdict
fix=set(json.load(open('voice_work/fix89/tm.json'))); B=defaultdict(dict); TOP=defaultdict(Counter)
for n,h in heard('mswo0','mswo1','mspo0','mspo1').items():
    n=n.rsplit('_',1)[0]
    for m in re.finditer(r"([A-Za-z' ]+?):(\d\.\d\d)(?: |$)",' '.join(h)): w=m.group(1).strip(); B[n][w]=max(B[n].get(w,0),float(m.group(2)))
    if h: TOP[n][h[0].split(':')[0]]+=1
if __name__=='__main__':
    print('FIXED'); print(' | '.join(f"{K[n]} {B[n].get(K[n],0)} top {TOP[n].most_common(2)}" for n in fix))
    left=[n for n in set(k.rsplit('_',1)[0] for k in heard('mswo0','mswo1','mspo0','mspo1')) if n not in fix and K[n] not in B[n]]
    print('LEFT',len(left)); print(' | '.join(f"{n[2:]} {K[n][:45]}>{','.join(f'{a}*{b}' for a,b in TOP[n].most_common(2)) or '-'}" for n in sorted(left,key=lambda n:int(n[2:]))))
