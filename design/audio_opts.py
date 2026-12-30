F='../app/src/main/res/font/plex_'
CSS='''@font-face{font-family:P;src:url(%sregular.ttf)}@font-face{font-family:P;font-weight:700;src:url(%ssemibold.ttf)}
*{box-sizing:border-box;margin:0;padding:0;font-family:P}body{background:#D9DCE3;padding:24px;direction:rtl}
.row{display:flex;gap:24px;justify-content:center}h3{font-size:18px;color:#14305C;text-align:center;margin-bottom:8px}
.ph{width:390px;background:#F4F5F8;border-radius:28px;padding:16px 14px}
.lb{font-size:13px;color:#596172;margin:14px 4px 6px}
.card{background:#fff;border-radius:22px;padding:14px;box-shadow:0 2px 8px #14305C18}
.en{direction:ltr;text-align:left;font-size:17px;color:#161C28}.hl{background:#9ED8FF;border-radius:5px;padding:0 3px}
.fl{display:flex;align-items:center;justify-content:space-between;direction:ltr;gap:8px}
.c{border-radius:50%%;display:grid;place-items:center;flex:none;background:#fff;color:#3D5AF1;box-shadow:0 2px 8px #0002;font-size:12px;font-weight:700}
.p{background:#3D5AF1;color:#fff;box-shadow:0 6px 14px #3D5AF166}
.orb{width:66px;height:66px;border-radius:33px;background:radial-gradient(circle at 35%% 30%%,#BFD0FF,#3D5AF1 60%%,#14305C);box-shadow:0 0 0 7px #3D5AF122,0 0 0 14px #3D5AF111;flex:none}
.cap{font-size:11px;color:#596172;text-align:center;margin-top:4px;direction:rtl}
.pr{height:5px;border-radius:3px;background:#E8EBF0;direction:ltr;margin:4px 0 10px}.pr i{display:block;width:38%%;height:100%%;background:#3D5AF1;border-radius:3px}
.small{display:flex;justify-content:space-between;font-size:12px;color:#596172}
svg{width:22px;height:22px;fill:currentColor}
.pill{display:inline-flex;align-items:center;gap:8px;height:44px;border-radius:22px;background:#E4E9F2;color:#14305C;font-weight:700;font-size:14px;padding:0 6px 0 16px;direction:rtl}
.mini{width:34px;height:34px}.wv{display:flex;gap:3px;align-items:center}.wv i{width:3px;border-radius:2px;background:#3D5AF1}
.dk{background:#14305C;border-radius:40px;padding:8px 10px;color:#fff}''' % (F,F)
def sv(d): return '<svg viewBox="0 0 24 24">%s</svg>'%d
PLAY=sv('<path d="M8 5l11 7-11 7z"/>'); STOP=sv('<rect x="7" y="7" width="10" height="10" rx="2"/>')
def c(x,s,cls=''): return f'<div class="c {cls}" style="width:{s}px;height:{s}px">{x}</div>'
def cap(x,t): return f'<div style="display:grid;justify-items:center">{x}<div class="cap">{t}</div></div>'
def wave(col='#3D5AF1',hs=(8,16,22,12,20,26,14,9,18,24,11,7)):
    return '<div class="wv">'+''.join(f'<i style="height:{h}px;background:{col}"></i>' for h in hs)+'</div>'
sent='<div class="card"><div class="en">His name is <span class="hl">John</span>, from Canada.</div>%s</div>'
# A: الكرة
a_bar='<div class="card"><div class="small"><span>الجملة 3 من 12</span><span>متابعة</span></div><div class="pr"><i></i></div><div class="fl">'+cap(c('ع',48),'الترجمة')+cap(c('1.0×',48),'السرعة')+'<div class="orb"></div>'+cap(c('⏮',48),'السابقة')+cap(c(STOP,56,'p'),'إيقاف')+'</div></div>'
a_s=sent%('<div style="margin-top:12px;display:flex;gap:8px"><span class="pill">'+c(PLAY,34,'p mini')+' استمع</span><span class="pill" style="padding:0 16px">ببطء</span></div>')
a_w='<div class="card"><div class="fl" style="justify-content:flex-start;gap:12px">'+c(PLAY,44,'p')+'<div class="en">apple</div></div></div>'
# B: الموجة
b_bar='<div class="card"><div class="fl">'+c(STOP,56,'p')+wave(hs=(8,16,22,12,20,28,14,9,18,24,11,7,16,22,10,19,26,13,8,15))+'</div><div class="small" style="margin-top:10px"><span>الجملة 3 من 12</span><span>السرعة 1.0× • الترجمة</span></div></div>'
b_s=sent%('<div class="fl" style="margin-top:12px">'+c(PLAY,44,'p')+wave('#B9C2D6',(6,10,16,9,14,20,11,7,13,17,8,5,12,15,7,11,18,9,6,10,14,8))+'</div>')
b_w='<div class="card"><div class="fl" style="justify-content:flex-start;gap:12px">'+c(PLAY,44,'p')+'<div class="en">apple</div>'+wave('#B9C2D6',(6,12,18,10,7))+'</div></div>'
# C: الكبسولة
def cps(extra=''): return '<div class="dk fl">'+c(STOP,48,'p')+extra+'</div>'
c_bar=cps('<div style="flex:1;font-size:12px;text-align:center;direction:rtl">الجملة 3 من 12<div class="pr" style="background:#ffffff33;margin:6px 6px 0"><i style="background:#9ED8FF"></i></div></div>'+c('1.0×',40)+c('ع',40))
c_s=sent%('<div style="margin-top:12px;direction:ltr"><span class="dk" style="display:inline-flex;align-items:center;gap:10px;padding:5px 16px 5px 6px">'+c(PLAY,34,'p')+'<span style="font-size:14px">استمع</span></span></div>')
c_w='<div class="card"><div class="fl" style="justify-content:flex-start;gap:12px"><span class="dk" style="padding:5px">'+c(PLAY,34,'p')+'</span><div class="en">apple</div></div></div>'
def col(t,bar,s,w): return f'<div><h3>{t}</h3><div class="ph"><div class="lb">مشغّل الصفحة والقصة والمحادثة</div>{bar}<div class="lb">زر الجملة</div>{s}<div class="lb">زر الكلمة</div>{w}</div></div>'
open('audio_opts.html','w',encoding='utf8').write(f'<!doctype html><meta charset="utf-8"><style>{CSS}</style><div class="row">'+col('أ • الكرة (مثل مشغّلك الحالي)',a_bar,a_s,a_w)+col('ب • الموجة',b_bar,b_s,b_w)+col('ج • الكبسولة',c_bar,c_s,c_w)+'</div>')
