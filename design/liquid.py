import math,random
CSS='''@font-face{font-family:P;src:url(plex_regular.ttf)}@font-face{font-family:P;font-weight:600;src:url(plex_semibold.ttf)}
*{box-sizing:border-box;margin:0;padding:0;font-family:P}body{display:flex;gap:26px;padding:24px;background:#777d8c;direction:ltr}
.ph{width:390px;height:810px;border-radius:40px;overflow:hidden;position:relative;background:var(--bg);color:var(--ink);direction:rtl}
.a{--bg:#EAF6FF;--ink:#08264A;--mute:#4A6A8C;--c:#fff;--p:#0B63C9;--p2:#19C2E6;--on:#fff;--acc:#FFB020}
.b{--bg:#120A22;--ink:#FFF4EF;--mute:#C3B2D8;--c:#241540;--p:#FF5C7A;--p2:#FF9F43;--on:#1A0B22;--acc:#8C6BFF}
.c{--bg:#FFF6E3;--ink:#2B1B0E;--mute:#7A604A;--c:#FFFDF8;--p:#F59A0B;--p2:#FFC94D;--on:#2B1B0E;--acc:#E0527A}
svg.abs{position:absolute;left:0;top:0;overflow:visible}.z{position:relative;z-index:2}
h1{font-size:30px;font-weight:600}.row{display:flex;align-items:center;gap:12px}.sp{flex:1}.m{color:var(--mute);font-size:13px}
.blob{border-radius:62% 38% 55% 45%/48% 58% 42% 52%}
.pill[style*=gradient] .m{color:var(--on)}
.pill{background:var(--c);border-radius:40px 34px 44px 30px/34px 44px 30px 40px;padding:14px 18px;margin:0 18px 12px;box-shadow:0 12px 24px -12px color-mix(in srgb,var(--p) 55%,transparent)}
.dot{width:46px;height:46px;flex:none;display:grid;place-items:center;background:linear-gradient(145deg,var(--p2),var(--p));color:var(--on);font-weight:600;border-radius:58% 42% 50% 50%/45% 55% 45% 55%}
.go{margin:0 26px;height:66px;display:grid;place-items:center;font-size:20px;font-weight:600;color:var(--on);background:linear-gradient(120deg,var(--p2),var(--p));border-radius:44% 56% 48% 52%/70% 62% 38% 30%;box-shadow:0 18px 30px -12px var(--p)}
'''
def wave(y,amp,w=390,n=4,ph=0):
    d='M0,0 H%d V%d '%(w,y)
    step=w/n; x=w
    for i in range(n):
        s=1 if (i+ph)%2 else -1
        d+='C%d,%d %d,%d %d,%d '%(x-step*.35,y+s*amp,x-step*.65,y+s*amp,x-step,y); x-=step
    return d+'Z'
def drips(y,seed,w=390):
    random.seed(seed); d='M0,0 H%d V%d '%(w,y); x=w
    while x>40:
        gap=random.randint(16,40); r=random.randint(11,19); L=random.randint(14,78)
        x1=x-gap; d+='C%d,%d %d,%d %d,%d '%(x-gap*.3,y,x1+6,y-4,x1,y+8)
        d+='C%d,%d %d,%d %d,%d '%(x1-4,y+L*.5,x1+2,y+L,x1-r/2,y+L+4)
        d+='C%d,%d %d,%d %d,%d '%(x1-r-2,y+L,x1-r+4,y+L*.5,x1-r,y+8)
        d+='C%d,%d %d,%d %d,%d '%(x1-r-6,y-4,x1-r-10,y,x1-r-14,y); x=x1-r-14
    return d+'L0,%d Z'%y
def grad(i,a,b):return '<linearGradient id="%s" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="%s"/><stop offset="1" stop-color="%s"/></linearGradient>'%(i,a,b)
def bg(k):
    if k=='a': return '<svg class="abs" width="390" height="420"><defs>%s</defs><path d="%s" fill="#19C2E6" opacity=".35"/><path d="%s" fill="url(#ga)"/><circle cx="66" cy="366" r="13" fill="#19C2E6"/><circle cx="96" cy="395" r="6" fill="#19C2E6"/></svg>'%(grad('ga','#19C2E6','#0B4FB0'),wave(312,44,ph=1),wave(286,46))
    if k=='b': return '<svg class="abs" width="390" height="810"><defs>%s%s</defs><path fill="url(#gb)" d="M0,0H390V190C330,200 340,290 270,292C200,294 215,215 150,232C95,247 120,330 62,326C20,323 30,250 0,240Z"/><circle cx="214" cy="322" r="24" fill="url(#gb)"/><circle cx="348" cy="300" r="14" fill="url(#gb)"/><path fill="url(#gv)" opacity=".75" d="M390,560C330,540 300,610 325,660C350,710 290,760 320,810H390Z"/><path fill="url(#gv)" opacity=".55" d="M0,620C60,600 95,660 70,705C45,750 110,770 100,810H0Z"/></svg>'%(grad('gb','#FF9F43','#FF3D7F'),grad('gv','#8C6BFF','#4A2BC2'))
    return '<svg class="abs" width="390" height="420"><defs>%s</defs><path d="%s" fill="url(#gc)"/><path d="M40,0H150V150C150,160 130,160 130,150Z" fill="#fff" opacity=".0"/></svg>'%(grad('gc','#FFD466','#F28C06'),drips(228,7))
def today(k):
    head='#fff' if k in 'ab' else 'var(--ink)'
    fill={'a':('#19C2E6','#0B63C9'),'b':('#FF9F43','#FF3D7F'),'c':('#FFC94D','#F59A0B')}[k]
    ring=('<div style="width:104px;height:104px;position:relative;flex:none"><svg width="104" height="104"><defs>%s<clipPath id="cl%s"><path d="M52,4C82,2 102,24 100,52C98,84 80,102 50,100C18,98 2,80 4,50C6,22 24,6 52,4Z"/></clipPath></defs><path d="M52,4C82,2 102,24 100,52C98,84 80,102 50,100C18,98 2,80 4,50C6,22 24,6 52,4Z" fill="#fff" opacity=".9"/><path clip-path="url(#cl%s)" d="M0,62C18,52 34,72 52,62S86,52 104,62V104H0Z" fill="url(#f%s)"/></svg><b style="position:absolute;inset:0;display:grid;place-items:center;font-size:24px;color:#08264A;direction:ltr">3/7</b></div>')%(grad('f'+k,*fill),k,k,k)
    st=lambda i,t,s,o=1:'<div class="pill row" style="opacity:%s"><div class="dot">%s</div><div class="sp"><b>%s</b><div class="m">%s</div></div></div>'%(o,i,t,s)
    nav='<div style="position:absolute;bottom:0;left:0;right:0;height:92px"><svg class="abs" width="390" height="92"><path d="M0,30C40,30 250,30 280,30C300,30 300,2 339,2S378,30 390,30V92H0Z" fill="var(--c)"/><circle cx="339" cy="34" r="27" fill="%s"/></svg><div class="z" style="display:flex;padding-top:26px;font-size:11px;color:var(--mute);text-align:center"><div class="sp" style="color:var(--ink);padding-top:40px;margin-top:-4px"><b>اليوم</b></div><div class="sp" style="padding-top:36px">المكتبة</div><div class="sp" style="padding-top:36px">القاموس</div><div class="sp" style="padding-top:36px">المعهد</div><div class="sp" style="padding-top:36px">الإعدادات</div></div></div>'%fill[1]
    return (bg(k)+'<div class="z" style="padding:30px 22px 0;color:%s"><div class="row"><div><h1>اليوم</h1><div style="opacity:.9">1 يوم متتالي</div></div><div class="sp"></div>%s</div><div style="margin-top:22px;font-size:14px;opacity:.9">الخطوة التالية</div><div style="font-size:26px;font-weight:600">درس المعهد</div></div>'%(head,ring)
      +'<div class="z" style="position:absolute;top:%dpx;left:0;right:0"><div class="go">ابدأ الآن</div><div style="height:30px"></div>'%(352 if k!='c' else 336)+st('✓','مراجعة الكلمات','منجزة')+st('2','درس المعهد','الأصوات القصيرة a و e و i')+st('3','الإملاء','8 كلمات • 3 دقائق',.55)+'</div>'+nav)
names={'a':'أ — ماء','b':'ب — لافا','c':'ج — عسل سايح'}
body=''.join('<div><div style="color:#fff;text-align:center;font-size:19px;font-weight:600;margin-bottom:8px;direction:rtl">%s</div><div class="ph %s">%s</div></div>'%(names[k],k,today(k)) for k in 'abc')
open('liquid.html','w',encoding='utf8').write('<!doctype html><meta charset="utf-8"><style>%s</style>%s'%(CSS,body))
def player(k):
    fill={'a':('#19C2E6','#0B63C9'),'b':('#FF9F43','#FF3D7F'),'c':('#FFC94D','#F59A0B')}[k]
    ln=lambda e,a,on=0:'<div class="pill" style="%s;direction:ltr"><div style="font-size:18px;font-weight:600">%s</div><div class="m" style="direction:rtl;text-align:left">%s</div></div>'%('background:linear-gradient(120deg,%s,%s);color:var(--on)'%fill if on else '',e,a)
    btn=lambda t,s,x,y:'<div style="position:absolute;left:%dpx;top:%dpx;width:%dpx;height:%dpx;display:grid;place-items:center;font-size:%dpx;color:var(--on);z-index:3">%s</div>'%(x-s//2,y-s//2,s,s,s//2.6,t)
    goo='<svg class="abs" width="390" height="230"><defs>%s<filter id="goo%s"><feGaussianBlur stdDeviation="11"/><feColorMatrix values="1 0 0 0 0 0 1 0 0 0 0 0 1 0 0 0 0 0 22 -9"/></filter></defs><g filter="url(#goo%s)" fill="%s"><circle cx="195" cy="110" r="50"/><circle cx="116" cy="122" r="31"/><circle cx="274" cy="122" r="31"/><circle cx="54" cy="134" r="22"/><circle cx="336" cy="134" r="22"/><rect x="0" y="178" width="390" height="70"/><circle cx="195" cy="165" r="34"/><circle cx="110" cy="172" r="16"/><circle cx="282" cy="172" r="16"/></g></svg>'%(grad('p'+k,*fill),k,k,fill[1])
    dock='<div style="position:absolute;left:0;right:0;bottom:0;height:230px;direction:ltr">'+goo+btn('❚❚',90,195,110)+btn('⏮',56,116,122)+btn('⏭',56,274,122)+btn('↻',42,54,134)+btn('1×',42,336,134)+'<div style="position:absolute;bottom:14px;width:100%;text-align:center;color:var(--on);z-index:3;direction:rtl">الجملة 2 من 14 • الترجمة</div></div>'
    return '<div style="padding:30px 22px 16px"><h1>المحادثة</h1><div class="m">التعرف على جار جديد</div></div>'+ln('Good evening. My name is Ali.','مساء الخير. اسمي علي.')+ln('Good evening, Ali. I am John.','مساء الخير يا علي. أنا جون.',1)+ln('Welcome to our street.','أهلًا بك في شارعنا.')+dock
body=''.join('<div><div style="color:#fff;text-align:center;font-size:19px;font-weight:600;margin-bottom:8px;direction:rtl">%s</div><div class="ph %s">%s</div></div>'%(names[k],k,player(k)) for k in 'abc')
open('liquid_player.html','w',encoding='utf8').write('<!doctype html><meta charset="utf-8"><style>%s</style>%s'%(CSS,body))
