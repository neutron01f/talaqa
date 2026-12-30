F='../app/src/main/res/font/plex_'
CSS='''@font-face{font-family:P;src:url(%sregular.ttf)}@font-face{font-family:P;font-weight:700;src:url(%ssemibold.ttf)}
*{box-sizing:border-box;margin:0;padding:0;font-family:P}body{background:#D9DCE3;padding:24px;direction:rtl}
.row{display:flex;gap:28px;justify-content:center;align-items:flex-start}h3{font-size:18px;color:#14305C;text-align:center;margin-bottom:8px}
.ph{width:400px;background:#F4F5F8;border-radius:28px;padding:16px 14px}
.lb{font-size:13px;color:#596172;margin:14px 4px 6px}
.card{background:#fff;border-radius:22px;padding:14px;box-shadow:0 2px 8px #14305C18}
.en{direction:ltr;text-align:left;font-size:17px;color:#161C28}.hl{background:#9ED8FF;border-radius:5px;padding:0 3px}
.bar{direction:ltr;border-radius:60px;padding:12px 10px 8px;box-shadow:0 4px 12px #14305C22;display:flex;align-items:center;justify-content:space-between;
background:radial-gradient(circle at 86%% 50%%,#3D5AF155,transparent 30%%),radial-gradient(circle at 50%% 50%%,#fffc,transparent 34%%),linear-gradient(90deg,#F7F8FF,#E3E2FF,#CFE3FF)}
.cell{display:grid;justify-items:center;gap:3px;width:58px}.cap{font-size:11px;color:#596172;direction:rtl}
.c{width:46px;height:46px;border-radius:50%%;display:grid;place-items:center;background:#fff;color:#3D5AF1;box-shadow:0 2px 8px #0002;font-size:13px;font-weight:700}
.p{width:54px;height:54px;background:#3D5AF1;color:#fff;box-shadow:0 6px 14px #3D5AF166}.p+.cap{color:#3D5AF1;font-weight:700}
canvas.orb{width:80px;height:80px;border-radius:40px;background:#fff;box-shadow:0 4px 14px #14305C33}
.btn{display:inline-flex;align-items:center;gap:8px;height:46px;border-radius:23px;background:#E4E9F2;color:#14305C;font-weight:700;font-size:14px;padding:0 6px 0 14px;direction:rtl}
.btn .go{width:34px;height:34px;border-radius:17px;background:#3D5AF1;color:#fff;display:grid;place-items:center}
.wr{display:flex;align-items:center;gap:12px;direction:ltr}.wr .go{width:46px;height:46px;border-radius:23px;background:#3D5AF1;color:#fff;display:grid;place-items:center;flex:none}
.wr .en{flex:1}
svg{width:22px;height:22px;fill:currentColor}''' % (F,F)
def sv(d): return '<svg viewBox="0 0 24 24">%s</svg>'%d
PLAY=sv('<path d="M8 5l11 7-11 7z"/>'); STOP=sv('<rect x="7" y="7" width="10" height="10" rx="2"/>')
N=[0]
def note(fill,s=30):
    # نوطة تمتلئ لونًا من الأسفل بقدر ما قُرئ
    N[0]+=1; i=f'n{N[0]}'; path='M9 18.5A3.5 3 0 1 1 7.5 16c.5 0 1 .1 1.500.300V4.500l11-2.500v13A3.500 3 0 1 1 18 12.500c.5 0 1 .1 1.500.300V7L11 9v9.500z'
    y=1-fill
    return f'<svg viewBox="0 0 24 24" style="width:{s}px;height:{s}px;flex:none"><defs><linearGradient id="{i}" x1="0" y1="0" x2="0" y2="1"><stop offset="{y}" stop-color="#C3CAD8"/><stop offset="{y}" stop-color="#3D5AF1"/></linearGradient></defs><path d="{path}" fill="url(#{i})"/></svg>'
def cell(x,cap,cls=''): return f'<div class="cell"><div class="c {cls}">{x}</div><div class="cap">{cap}</div></div>'
def bar(on):
    return '<div class="bar">'+cell('ع','الترجمة')+cell('1.0×','السرعة')+f'<canvas class="orb" width="240" height="240" data-on="{int(on)}"></canvas>'+cell('⏮','السابقة')+cell(STOP if on else PLAY,'الإيقاف' if on else 'استماع','p')+'</div>'
def sent(state,fill):
    txt={0:'His name is John, from Canada.',1:'His name is <span class="hl">John</span>, from Canada.',2:'His name is John, from <span class="hl">Canada</span>.'}[state]
    b=f'<span class="btn"><span class="go">{STOP if state else PLAY}</span>{"إيقاف" if state else "استمع"}</span><span class="btn" style="padding:0 16px">ببطء</span>'
    return f'<div class="card"><div class="en">{txt}</div><div style="display:flex;align-items:center;gap:8px;margin-top:12px">{b}<span style="flex:1"></span>{note(fill,34)}</div></div>'
def word(on,fill):
    w='<span class="hl">apple</span>' if on else 'apple'
    return f'<div class="card"><div class="wr"><span class="go">{STOP if on else PLAY}</span><div class="en">{w}</div>{note(fill)}</div></div>'
def col(t,i):
    on=i>0; return f'<div><h3>{t}</h3><div class="ph"><div class="lb">مشغّل الصفحة والقصة والمحادثة</div>{bar(on)}<div class="lb">زر الجملة</div>{sent(i,[0,.45,1][i])}<div class="lb">زر الكلمة</div>{word(on,[0,.55,1][i])}</div></div>'
JS='''<script>document.querySelectorAll('canvas.orb').forEach(cv=>{const c=cv.getContext('2d'),on=+cv.dataset.on,d=3,cx=120,cy=120,big=96,n=110,T=Math.PI*2,beam=on?4.2:1.2
c.fillStyle='#3D5AF1';for(let i=1;i<=n;i++){const rn=Math.sqrt(i/n),a=i*2.39996,x=cx+Math.cos(a)*rn*big,y=cy+Math.sin(a)*rn*big,lean=.5+.5*Math.cos(a-.85),b=d*(.7+3*(.3+.7*lean)*Math.pow(rn,.7));let dl=(beam-a)%T;if(dl<0)dl+=T;const g=Math.exp(-dl*.85);c.globalAlpha=Math.min(1,.04+.96*g);c.beginPath();c.arc(x,y,b*(.7+.5*g),0,T);c.fill()}})</script>'''
open('audio_a.html','w',encoding='utf8').write(f'<!doctype html><meta charset="utf-8"><style>{CSS}</style><div class="row">'+col('قبل التشغيل',0)+col('أثناء القراءة',1)+col('قرب النهاية',2)+'</div>'+JS)
