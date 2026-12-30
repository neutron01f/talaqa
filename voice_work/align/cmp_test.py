import io,statistics as S,sys
A='F:/school/english_app/voice_work/align/'
al={}
for l in io.open(A+'align_test.tsv',encoding='utf8').read().splitlines():
    p=l.split('\t')
    if len(p)>10: al[p[0]]=p
err=[];worst=[];first=[];old=[]
import re
def weight(v):
    return max(1,len(re.findall(r'[aeiouy]+',v)))*2.2+len(v)*.5
for l in io.open(A+'rec.tsv',encoding='utf-8-sig').read().splitlines():
    n,ms,conf,pos=l.split('\t')
    if n not in al or float(conf)<0.9: continue
    b=[int(x)+int(pos) for x in ms.split(',')]; p=al[n]; a=[int(x) for x in p[10].split(',')]
    if len(a)!=len(b): continue
    d=[x-y for x,y in zip(a[1:],b[1:])]; err+=d; first.append(a[0]-b[0])
    if d and max(map(abs,d))>300: worst.append((n,p[1],a,b))
    # الطريقة القديمة في التطبيق: توزيع على طول المقطع كله حسب المقاطع اللفظية
    words=p[1].split(); tot=sum(map(weight,words)); dur=int(p[2]); acc=0
    for i,w in enumerate(words):
        if i: old.append(acc/tot*dur-.02*dur-b[i])
        acc+=weight(w)
def show(name,x):
    e=sorted(abs(v) for v in x)
    print(name,'n',len(e),'signed_med',round(S.median(x)),'median',round(e[len(e)//2]),'p80',round(e[int(len(e)*.8)]),'p95',round(e[int(len(e)*.95)]), 'within150ms %.0f%%'%(100*sum(v<=150 for v in e)/len(e)))
show('aligner',err); show('old-app',old); print('first_word signed_med',S.median(first))
for w in worst[:5]: print(w)
print('files_with_big_gap',len(worst))
