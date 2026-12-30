import re
V=dict(l.rstrip('\n').split('\t')[:2] for l in open('app/src/main/assets/voice.tsv',encoding='utf8') if '\t' in l); K={v:k for k,v in V.items()}
def load(p):
    H={}
    for t in (0,1):
        for l in open(f'voice_work/say/{p}{t}.tsv',encoding='utf8'):
            n,x=l.rstrip('\n').split('\t'); H[n]=[(m.group(1).strip(),float(m.group(2))) for m in re.finditer(r"([A-Za-z' ]+?):(\d\.\d\d)(?: |$)",x)]
    return H
