import os
key={l.split('\t')[1].strip():l.split('\t')[0] for l in open('F:/school/english_app/app/src/main/assets/voice.tsv',encoding='utf8') if '\t' in l}
R=[]
for f in ('srccmp_a.tsv','srccmp_b.tsv','srccmp_c.tsv'):
    f='F:/school/english_app/voice_work/align/'+f
    if os.path.exists(f): R+=[l.split('\t') for l in open(f).read().split('\n')[:-1] if l.count('\t')==10]
print(len(R))
cut=[r for r in R if float(r[1])>.6 and (int(r[8])>-20 or int(r[7])>-20)]
print('speech right next to the cut',len(cut))
for r in cut[:45]: print(r[0],repr(key.get(r[0],'')[:40]),'q',r[1],'src',r[2],'at',r[3],'len',r[4],'pre/post speech ms',r[5],r[6],'edge dB',r[7],r[8])
far=[r for r in R if float(r[1])>.6 and (int(r[5])>60 or int(r[6])>60)]
print('any speech dropped >60ms',len(far)); low=[r for r in R if float(r[1])<=.6]; print('no match',len(low),[(r[0],key.get(r[0],'')[:20],r[1]) for r in low[:15]])
