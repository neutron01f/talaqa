import math,random
random.seed(11)
def blob(cx,cy,rx,ry,wob,seed,n=14):
    r=random.Random(seed); ph=[r.uniform(0,6.28) for _ in range(n)]
    def path(t):
        pts=[]
        for i in range(n):
            a=2*math.pi*i/n; k=1+wob*math.sin(ph[i]+t)
            c,s=math.cos(a),math.sin(a)
            # superellipse: card-like but soft
            x=cx+rx*math.copysign(abs(c)**.55,c)*k; y=cy+ry*math.copysign(abs(s)**.75,s)*(1+wob*2*math.sin(ph[(i+3)%n]+t))
            pts.append((x,y))
        d='M%.1f,%.1f '%pts[0]
        for i in range(n):
            p0,p1,p2,p3=pts[i-1],pts[i],pts[(i+1)%n],pts[(i+2)%n]
            d+='C%.1f,%.1f %.1f,%.1f %.1f,%.1f '%(p1[0]+(p2[0]-p0[0])/6,p1[1]+(p2[1]-p0[1])/6,p2[0]-(p3[0]-p1[0])/6,p2[1]-(p3[1]-p1[1])/6,*p2)
        return d+'Z'
    v=';'.join(path(t) for t in (0,2.1,4.2,0))
    return '<path d="%s"><animate attributeName="d" dur="%.1fs" repeatCount="indefinite" values="%s"/></path>'%(path(0),r.uniform(5,8),v)
def drop(x,y0,y1,r,dur,delay):
    return '<circle cx="%d" cy="%d" r="%d"><animate attributeName="cy" dur="%ss" begin="%ss" repeatCount="indefinite" values="%d;%d;%d" keyTimes="0;.7;1" calcMode="spline" keySplines=".5 0 .9 .5;.2 .6 .4 1"/></circle>'%(x,y0,r,dur,delay,y0,y1,y0)
sh=''
# header pool + drips
sh+='<path d="M-20,-20H410V176C380,190 372,262 348,262S326,196 292,192S262,236 232,232S214,188 168,190S142,300 116,300S96,200 62,196S20,224 -20,206Z"/>'
sh+=drop(116,286,360,13,4.2,0)+drop(348,250,312,11,5,1.4)+drop(232,224,292,9,3.6,.7)
sh+=blob(195,338,150,38,.035,1)        # start button
sh+=drop(150,368,414,16,4.6,.3)+drop(262,370,412,11,5.4,2)
sh+=blob(188,438,166,38,.028,2)+drop(318,458,506,17,6,1)
sh+=blob(202,528,166,38,.028,3)+drop(84,548,596,15,5.2,.5)
sh+=blob(188,618,166,38,.028,4)+drop(276,642,730,12,4.8,1.8)
# nav pool
sh+='<path d="M-20,748C30,730 60,752 110,742S190,756 250,744C292,736 296,706 338,706S384,744 410,740V850H-20Z"/>'
sh+=blob(338,726,33,31,.05,9)
def t(x,y,w,title,sub,size=17,op=1):
    return '<div style="position:absolute;left:%dpx;top:%dpx;width:%dpx;text-align:center;opacity:%s"><b style="font-size:%dpx">%s</b><div style="font-size:13px;opacity:.85">%s</div></div>'%(x,y,w,op,size,title,sub)
text=('<div style="position:absolute;right:26px;top:34px;font-size:34px;font-weight:600">اليوم</div><div style="position:absolute;right:26px;top:80px;font-size:14px">1 يوم متتالي</div>'
 '<div style="position:absolute;left:26px;top:38px;width:86px;height:86px;border-radius:50%;background:radial-gradient(circle at 35% 28%,#fff,#cfe9ff);color:#1c2a7a;display:grid;place-items:center;font-size:25px;font-weight:600;direction:ltr;box-shadow:inset 0 -10px 18px #5aa8ff88">3/7</div>'
 '<div style="position:absolute;right:26px;top:124px;font-size:23px;font-weight:600">درس المعهد</div>'
 +t(45,321,300,'ابدأ الآن','',23)+t(30,416,316,'✓ مراجعة الكلمات','منجزة')+t(44,506,316,'درس المعهد','الأصوات القصيرة a و e و i')+t(30,596,316,'الإملاء','8 كلمات • 3 دقائق',17,.65)
 +t(308,716,60,'◉','',24)
 +''.join(t(x,768,70,n,'',12) for x,n in ((303,'اليوم'),(231,'المكتبة'),(159,'القاموس'),(87,'المعهد'),(15,'الإعدادات'))))
html='''<!doctype html><meta charset="utf-8"><title>نموذج سايح</title><style>@font-face{font-family:P;src:url(plex_regular.ttf)}@font-face{font-family:P;font-weight:600;src:url(plex_semibold.ttf)}
*{margin:0;padding:0;box-sizing:border-box;font-family:P}body{background:#0d0b1c;display:grid;place-items:center;min-height:100vh}
.ph{width:390px;height:810px;position:relative;overflow:hidden;border-radius:40px;direction:rtl;color:#fff;background:radial-gradient(circle at 30% 70%,#2a1f55,#130f2b 70%)}
svg{position:absolute;left:0;top:0}</style><div class="ph"><svg width="390" height="810" viewBox="0 0 390 810"><defs>
<linearGradient id="g" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="240" y2="810"><stop offset="0" stop-color="#22D3EE"/><stop offset=".4" stop-color="#3B6BF6"/><stop offset=".75" stop-color="#8B46E8"/><stop offset="1" stop-color="#E23FA0"/></linearGradient>
<filter id="goo" x="-10%" y="-10%" width="120%" height="120%" color-interpolation-filters="sRGB">
<feGaussianBlur in="SourceGraphic" stdDeviation="9" result="b"/><feColorMatrix in="b" values="1 0 0 0 0 0 1 0 0 0 0 0 1 0 0 0 0 0 24 -10" result="m"/>
<feGaussianBlur in="m" stdDeviation="6" result="h"/><feSpecularLighting in="h" surfaceScale="7" specularConstant=".9" specularExponent="24" lighting-color="#ffffff" result="s"><feDistantLight azimuth="250" elevation="48"/></feSpecularLighting>
<feComposite in="s" in2="m" operator="in" result="s2"/><feComposite in="m" in2="s2" operator="arithmetic" k2="1" k3=".75" result="lit"/>
<feDropShadow in="lit" dx="0" dy="10" stdDeviation="10" flood-color="#000" flood-opacity=".45"/></filter></defs>
<g filter="url(#goo)" fill="url(#g)">'''+sh+'</g></svg>'+text+'</div>'
open('melt.html','w',encoding='utf8').write(html)
