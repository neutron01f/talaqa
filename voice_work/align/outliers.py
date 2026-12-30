import numpy as np,re
R=[l.rstrip('\n').split('\t') for l in open('feats.tsv',encoding='utf8')]
R=[r for r in R if len(r)>=10]
n=[r[0] for r in R]; k=[r[1] for r in R]
dur,lead,tail,voiced=[np.array([float(r[i]) for r in R]) for i in (2,3,4,5)]
st,en,lev=[np.array([float(r[i]) for r in R]) for i in (6,7,8)]
bl=[[(int(a.split('-')[0]),int(a.split('-')[1].split(':')[0]),float(a.split(':')[1])) for a in r[9].split(';')] for r in R]
def syl(t):
    s=0
    for w in t.split():
        c=len(re.findall('[aeiouy]+',re.sub('e$','',w))) or 1; s+=c
    return s
S=np.array([syl(t) for t in k]);W=np.array([len(t.split()) for t in k]);L=np.array([len(t.replace(' ','')) for t in k])
X=np.c_[np.ones(len(k)),S,L,W]; w=np.ones(len(k))/ (200+L*60)
for _ in range(15):
    b=np.linalg.lstsq(X*w[:,None],voiced*w,rcond=None)[0]; p=np.maximum(X@b,150); r=voiced/p; w=(1/(200+L*60))/np.maximum(1,np.abs(r-np.median(r))/.2)
print('coef',b.round(1),'ratio pct',np.percentile(r,[.1,.5,1,5,50,95,99,99.5,99.9]).round(2))
print('words',(W==1).sum(),'sent',(W>1).sum(),'level dB pct',np.percentile(lev,[.1,1,50,99,99.9]).round(1))
def show(t,idx,lim=60):
    print('==',t,len(idx))
    for i in idx[:lim]: print('  ',n[i],repr(k[i][:46]),f'r={r[i]:.2f} dur={dur[i]:.0f} lead={lead[i]:.0f} tail={tail[i]:.0f} st={st[i]:.0f} en={en[i]:.0f}',' '.join(f'{a}-{c}({d:.0f})' for a,c,d in bl[i][:7]))
one=W==1
gap=np.array([max([b[1][0]-b[0][1] for b in zip(x,x[1:])],default=0) for x in bl])
show('single word, more than one block',[i for i in np.argsort(-gap) if one[i] and len(bl[i])>1],70)
show('too long',[i for i in np.argsort(-r) if r[i]>1.75],70)
show('too short',[i for i in np.argsort(r) if r[i]<.6],70)
show('abrupt start (>-18dB in first 15ms)',[i for i in np.argsort(-st) if st[i]>-18],60)
show('abrupt end (>-18dB in last 15ms)',[i for i in np.argsort(-en) if en[i]>-18],80)
show('quiet',[i for i in np.argsort(lev) if lev[i]<-32],30)
show('big inner gap (>900ms) in text',[i for i in np.argsort(-gap) if not one[i] and gap[i]>900],50)
