import json,os,shutil,wave
W='voice_work/fix90/'; A='app/src/main/assets/'; N=json.load(open(W+'names.json'))
T={'when can you start':[60,300,440,510],'the father':[60,220],'let s check again listen and guess':[80,230,300,510,1260,1580,1720],
'even if the wind is a little chilly when he finishes reading tim drinks':[60,310,470,570,970,1160,1220,1500,2350,2500,2600,3100,3920,4230],
'thin cats with their mother they all sit with them in the':[70,370,840,1070,1290,2070,2280,2460,2710,2890,3240,3470],'summer or winter':[60,500,660],'the sound':[60,170],
'is close to the arabic j m but':[60,240,600,720,840,1540,1700,2470],'is close to as found in persian':[60,260,570,2120,2340,2630,2750],
'a soft non plosive similar to the french':[60,140,780,1080,2690,3090,3230,3310],'g e i y giant general gym sure measure':[60,850,1580,2340,3130,4050,5000,5830,7200],
'dge bridge si su usually asia':[60,1410,2360,3340,4260,5320],'age village age cage ge mirage garage':[60,1290,2280,3250,4120,5120,6150],
'it resembles the arabic sound but without the':[60,190,700,1180,1570,2230,2370,2760],'ghayn consonant':[60,570],'say and feel the vibration':[60,1650,1870,2080,2180],
'say and notice the tongue':[70,1610,1840,2180,2280],'g a o u':[60,1140,1890,2650],'my brother is young':[60,230,680,910],'my bag is in the basket':[70,350,750,910,1000,1090]}
assert set(T)==set(N)
def lines(p): b=open(p,'rb').read(); nl='\r\n' if b'\r\n' in b else '\n'; s=b.decode('utf8'); return s.rstrip('\r\n').split(nl),nl,s.endswith('\n')
def put(p,L,nl,end): open(p,'wb').write((nl.join(L)+(nl if end else '')).encode('utf8'))
os.makedirs(W+'old',exist_ok=True); os.makedirs(W+'old_wav',exist_ok=True)
for f in ('voice.tsv','timings.tsv'):
    if not os.path.exists(W+'old/'+f): shutil.copy2(A+f,W+'old/'+f)
VL,vn,ve=lines(A+'voice.tsv'); TL,tn,te=lines(A+'timings.tsv'); have={l.split('\t')[0] for l in VL}; at={l.split('\t')[0]:i for i,l in enumerate(TL)}; new=rep=0
for k,n in N.items():
    o=wave.open(W+f'wav/{n}.wav'); d=round(1000*o.getnframes()/o.getframerate()); o.close(); s=T[k]
    assert len(s)==len(k.split()) and s==sorted(s) and s[-1]<d-150,(k,len(s),d)
    dst=A+f'voice/{n}.m4a'
    if os.path.exists(dst) and not os.path.exists(W+f'old/{n}.m4a') and k in have: shutil.copy2(dst,W+f'old/{n}.m4a')
    shutil.copy2(W+f'm4a/{n}.m4a',dst); line=f"{n}\t{d}\t{','.join(map(str,s))}"
    if n in at: TL[at[n]]=line
    else: TL.append(line)
    if k in have: rep+=1
    else: VL.append(f'{k}\t{n}'); new+=1
    for dd in ('wav_backup','new_wav','new_wav2'):   # the old originals step aside, so later checks compare with the new ones
        q=f'voice_work/{dd}/{n}.wav'
        if os.path.exists(q) and not os.path.exists(W+f'old_wav/{n}.wav'): shutil.move(q,W+f'old_wav/{n}.wav')
    shutil.copy2(W+f'wav/{n}.wav',f'voice_work/new_wav2/{n}.wav')
put(A+'voice.tsv',VL,vn,ve); put(A+'timings.tsv',TL,tn,te); print('new',new,'replaced',rep,'lines',len(VL),len(TL))
