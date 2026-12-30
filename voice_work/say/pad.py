import sys,os,wave,numpy as np; sys.path.insert(0,'voice_work/say'); from res import *
D='voice_work/align/now16/'; W='voice_work/say/w16/'; P='voice_work/say/pad/'; os.makedirs(P,exist_ok=True); rng=np.random.default_rng(1)
def rd(p): w=wave.open(p); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)
def wr(p,x):
    o=wave.open(p,'w'); o.setnchannels(1); o.setsampwidth(2); o.setframerate(16000); o.writeframes(np.clip(x,-32767,32767).astype('<i2').tobytes()); o.close()
def pad(x): y=np.concatenate([np.zeros(9600),x,np.zeros(11200)]); return y+rng.normal(0,6,len(y))
if __name__=='__main__':
    for pre,kind in (('wout','w'),('pout','p')):
        H=load(pre); bad=[n for n,h in H.items() if not h or h[0][0]!=K[n]]
        for n in bad:
            s=W+n+'.wav'; wr(P+n+'.wav',pad(rd(s if os.path.exists(s) else D+n+'.wav')))
        for t in (0,1): open(f'voice_work/say/{kind}pad{t}.txt','w').write('\n'.join(f'F:/school/english_app/{P}{n}.wav' for n in bad[t::2]))
        print(kind,len(bad))
