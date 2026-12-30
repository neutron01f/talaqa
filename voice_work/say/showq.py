import json,sys; sys.path.insert(0,'voice_work/say'); from res import *
def heard(*fs):
    H={}
    for f in fs:
        for l in open(f'voice_work/say/{f}.tsv',encoding='utf-8-sig'):
            a=l.rstrip('\n').split('\t'); H[a[0].replace('\\','/').split('/')[-1].replace('.wav','')]=[x for x in a[1:] if x]
    return H
