"""ينقل stage85b إلى التطبيق (بعد انتهاء البناء فقط) ويجهز وظائف التوقيت"""
import os,shutil,sys,subprocess
sys.argv=['x']; import io,contextlib
with contextlib.redirect_stdout(io.StringIO()): import level_lead as L
W='F:/school/english_app/voice_work/'; V='F:/school/english_app/app/src/main/assets/voice/'; BK=W+'m4a_before_85/'; BK2=W+'m4a_before_85b/'; os.makedirs(BK2,exist_ok=True)
miss=[n for n in L.P if not os.path.exists(L.OUT+n+'.m4a')]; print('planned',len(L.P),'missing',len(miss))
if not miss:
    for n in L.P:
        d=BK if not os.path.exists(BK+n+'.m4a') and n not in L.ch else BK2
        if not os.path.exists(d+n+'.m4a'): shutil.copy2(V+n+'.m4a',d+n+'.m4a')
        shutil.copy2(L.OUT+n+'.m4a',V+n+'.m4a')
    N=list(L.P); k=(len(N)+3)//4
    for i in range(4): open(f'al85b_{i}.tsv','w',encoding='utf8').write(''.join(f'{n}\t{L.key[n]}\n' for n in N[i*k:(i+1)*k]))
    print('applied',len(N))
