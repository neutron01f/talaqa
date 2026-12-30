import wave,array,re,os,sys
RAW='F:/school/english_app/app/src/main/res/raw'; TSV='F:/school/english_app/app/src/main/assets/voice.tsv'
OUT='F:/school/english_app/voice_work/single_wav'; os.makedirs(OUT,exist_ok=True)
def norm(t): return ' '.join(re.sub(r"[^A-Za-z' ]",' ',t).split()).lower()
items={'item_1_silent_letters':'Silent letters ( t, b,g,k,w)','item_2_pronunciation_g':'pronunciation of /g/ differs slightly','item_3_neither_kaf':'(neither like a kāf with kasrah nor like','item_4_sh':'sh','item_5_ch':'ch'}
rows=[l.rstrip('\n').split('\t') for l in open(TSV,encoding='utf8') if '\t' in l]
have={k for k,v in rows}; nxt=max(int(v.split('_')[1]) for k,v in rows)+1
for f,text in items.items():
    k=norm(text)
    if k in have: print('have',k); continue
    w=wave.open(f'F:/school/english_app/voice_work/single/{f}.wav'); r=w.getframerate(); a=array.array('h'); a.frombytes(w.readframes(w.getnframes())); w.close()
    thr=max(abs(x) for x in a)//25; idx=[i for i,x in enumerate(a) if abs(x)>thr]
    pad=int(r*0.08); s=max(0,idx[0]-pad); e=min(len(a),idx[-1]+pad); clip=a[s:e]
    name=f'v_{nxt:05d}' if nxt>=10000 else f'v_{nxt}'; nxt+=1
    o=wave.open(f'{OUT}/{name}.wav','w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(r); o.writeframes(clip.tobytes()); o.close()
    rows.append([k,name]); print(k,name,round(len(clip)/r,2),'s')
open(TSV,'w',encoding='utf8').write(''.join(f'{k}\t{v}\n' for k,v in rows))
