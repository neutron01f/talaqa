import wave,array,sys
def load(f):
    w=wave.open(f); r=w.getframerate(); ch=w.getnchannels(); wid=w.getsampwidth()
    a=array.array('h',w.readframes(w.getnframes())); 
    if ch==2: a=a[::2]
    return a,r,(ch,wid)
def segments(a,r,thr,gap):
    step=r//100
    loud=[max(map(abs,a[i:i+step]),default=0)>thr for i in range(0,len(a),step)]
    seg=[];start=None;last=None
    for i,l in enumerate(loud):
        if l:
            if start is None: start=i
            elif i-last>gap: seg.append((start,last+1)); start=i
            last=i
    if start is not None: seg.append((start,last+1))
    return seg,step
