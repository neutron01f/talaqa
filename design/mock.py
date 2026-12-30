# python mock.py -> screens.html, audio.html
F='../app/src/main/res/font/plex_'
CSS='''@font-face{font-family:P;src:url(%sregular.ttf)}@font-face{font-family:P;font-weight:700;src:url(%ssemibold.ttf)}
*{box-sizing:border-box;margin:0;padding:0;font-family:P}body{background:#D9DCE3;padding:28px;direction:rtl}
.row{display:flex;gap:28px;align-items:flex-start;justify-content:center}.col>h3{font-size:17px;color:#14305C;text-align:center;margin-bottom:10px}
.ph{--bg:#F6F4EF;--card:#fff;--ink:#151A26;--mut:#565E6E;--line:#E2DFD6;--pri:#14305C;--onpri:#fff;--snd:#F2A93B;--onsnd:#14213D;--soft:#FFF1D8;--ok:#127A55;
 width:390px;height:844px;background:var(--bg);border-radius:36px;border:8px solid #0B0D12;overflow:hidden;position:relative;color:var(--ink)}
.ph.d{--bg:#0B0E15;--card:#151A25;--ink:#F1F3F8;--mut:#A7AFC0;--line:#2A3140;--pri:#8FB2F5;--onpri:#0B0E15;--soft:#33270F;--ok:#4FD3A0}
.st{height:30px}.pad{padding:8px 18px}
h1{font-size:25px;line-height:1.35}h2{font-size:17px;margin:18px 0 10px}small,.mut{color:var(--mut);font-size:13px}
.card{background:var(--card);border:1px solid var(--line);border-radius:14px;padding:14px}
.hd{display:flex;justify-content:space-between;align-items:center}
.q{width:44px;height:44px;border-radius:22px;border:1px solid var(--line);background:var(--card);display:grid;place-items:center;font-weight:700;color:var(--mut)}
.btn{height:52px;border-radius:14px;background:var(--pri);color:var(--onpri);display:grid;place-items:center;font-weight:700;font-size:17px;margin-top:14px}
.bar{height:8px;border-radius:4px;background:var(--line);overflow:hidden;margin-top:10px}.bar i{display:block;height:100%%;background:var(--pri);border-radius:4px}
.days{display:flex;justify-content:space-between;margin-top:12px}.days div{text-align:center;font-size:11px;color:var(--mut)}
.days b{display:block;width:30px;height:30px;border-radius:15px;border:1.5px solid var(--line);margin-bottom:5px;line-height:28px;color:var(--ink);font-size:13px}
.days .on b{background:var(--pri);border-color:var(--pri);color:var(--onpri)}
.li{display:flex;gap:12px;align-items:center;padding:13px 0;border-bottom:1px solid var(--line)}.li:last-child{border:0}
.li .t{flex:1;font-weight:700;font-size:15px}.li .t small{display:block;font-weight:400}
.dot{width:36px;height:36px;border-radius:18px;border:1.5px solid var(--line);display:grid;place-items:center;font-size:14px;color:var(--mut)}
.dot.done{background:var(--ok);border-color:var(--ok);color:#fff}.dot.now{border-color:var(--pri);border-width:3px;color:var(--pri);font-weight:700}
.nav{position:absolute;bottom:0;right:0;left:0;height:72px;background:var(--card);border-top:1px solid var(--line);display:flex;justify-content:space-around;align-items:center;font-size:11px;color:var(--mut);text-align:center}
.nav span{display:grid;justify-items:center;gap:3px}.nav .on{color:var(--pri);font-weight:700}.nav .on svg{background:var(--soft);border-radius:14px;width:52px;height:28px;padding:4px 14px}
.nav svg{width:24px;height:24px}svg{fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}
.en{direction:ltr;text-align:left;font-size:18px;line-height:1.7}.ar{color:var(--mut);font-size:14px;margin-top:4px}
.hl{background:var(--snd);color:var(--onsnd);border-radius:5px;padding:0 3px}
/* مشغّل الصوت الموحد */
.player{position:absolute;left:12px;right:12px;bottom:14px;background:var(--card);border:1px solid var(--line);border-radius:20px;padding:12px 14px;box-shadow:0 8px 24px #0002}
.ctl{display:flex;align-items:center;justify-content:space-between;direction:ltr;margin-top:10px}
.play{width:60px;height:60px;border-radius:30px;background:var(--snd);color:var(--onsnd);display:grid;place-items:center}
.sm{min-width:48px;height:44px;padding:0 8px;border-radius:12px;border:1px solid var(--line);display:grid;place-items:center;font-size:12px;font-weight:700;color:var(--ink)}
.prog{height:5px;background:var(--line);border-radius:3px;direction:ltr}.prog i{display:block;width:40%%;height:100%%;background:var(--snd);border-radius:3px}
.pill{display:inline-flex;align-items:center;gap:8px;height:44px;padding:0 16px;border-radius:22px;background:var(--soft);color:var(--ink);font-weight:700;font-size:14px}
.spk{width:44px;height:44px;border-radius:22px;background:var(--snd);color:var(--onsnd);display:grid;place-items:center;flex:none}
.spk.off{background:var(--line);color:var(--mut)}
.wave{display:flex;gap:3px;align-items:center;height:20px}.wave i{width:4px;border-radius:2px;background:var(--onsnd)}
svg.i{width:22px;height:22px}''' % (F,F)
def ic(d,c='i'): return f'<svg class="{c}" viewBox="0 0 24 24">{d}</svg>'
SPK='<path d="M4 10v4h3l5 4V6L7 10H4z"/><path d="M16 9a4 4 0 010 6M18.5 6.5a8 8 0 010 11"/>'
PAUSE='<path d="M9 6v12M15 6v12"/>'
NAV=[('اليوم','<circle cx="12" cy="12" r="8"/><circle cx="12" cy="12" r="2"/>'),('المكتبة','<path d="M5 4v16M10 4v16M15 5l4 15"/>'),('القاموس','<circle cx="11" cy="11" r="6"/><path d="M16 16l4 4"/>'),('المعهد','<path d="M3 9l9-5 9 5-9 5-9-5zM7 12v5c3 2 7 2 10 0v-5"/>'),('الإعدادات','<path d="M4 8h10M18 8h2M4 16h2M10 16h10"/><circle cx="16" cy="8" r="2"/><circle cx="8" cy="16" r="2"/>')]
def nav(i): return '<div class="nav">'+''.join(f'<span class="{"on" if k==i else ""}">{ic(d,"")}{n}</span>' for k,(n,d) in enumerate(NAV))+'</div>'
def li(mark,cls,t,s): return f'<div class="li"><div class="dot {cls}">{mark}</div><div class="t">{t}<small>{s}</small></div></div>'
def phone(body,dark=False): return f'<div class="ph{" d" if dark else ""}"><div class="st"></div>{body}</div>'
def today(d=False):
    days=''.join(f'<div class="{"on" if i==3 else ""}"><b>{m}</b>{n}</div>' for i,(n,m) in enumerate(zip(['سبت','أحد','اثنين','ثلاثاء','أربعاء','خميس','جمعة'],['✓','✓','✓','3','','',''])))
    return phone(f'''<div class="pad"><div class="hd"><div><small>الثلاثاء • سلسلة 3 أيام</small><h1>خطوتك التالية:<br>درس المعهد</h1></div><div class="q">؟</div></div>
<div class="card" style="margin-top:12px"><div class="hd"><b>أنجزت 3 من 7 اليوم</b><small>42%</small></div><div class="bar"><i style="width:42%"></i></div><div class="days">{days}</div></div>
<div class="btn">ابدأ الآن</div><h2>خطوات اليوم</h2><div class="card" style="padding:2px 14px">
{li("✓","done","مراجعة الكلمات","خلصت")}{li("2","now","درس المعهد","الأصوات القصيرة a e i • 10 دقائق")}{li("3","","الإملاء","8 كلمات • 3 دقائق")}{li("4","","المحادثة","بعد الإملاء")}</div></div>{nav(0)}''',d)
def inst(d=False):
    return phone(f'''<div class="pad"><div class="hd"><div><h1>منهج المعهد</h1><small>أنجزت 1 من 19 درسًا</small></div><div class="q">؟</div></div><div class="bar"><i style="width:6%"></i></div>
<h2>المنهج الدراسي</h2><div class="card" style="padding:2px 14px">{li("✓","done","الأبجدية","الدرس 1")}{li("2","now","الأصوات القصيرة /a/ /e/ /i/","16 صفحة • تابع من صفحة 4")}{li("3","","الصوت القصير /ʌ/","5 صفحات")}{li("4","","الصوت القصير /ɒ/","6 صفحات")}</div>
<h2>الإضافات</h2><div class="card" style="padding:2px 14px">{li("✎","","الواجبات","0 من 2 منجز")}{li("★","","الامتحانات","أصوات • كتابة • استماع • تكلم")}</div></div>{nav(3)}''',d)
def player(state='play'):
    return f'''<div class="player"><div class="hd"><small>الجملة 3 من 12</small><small>صوت Iapetus</small></div><div class="prog" style="margin-top:6px"><i></i></div>
<div class="ctl"><div class="sm">1.0×</div><div class="sm">السابقة</div><div class="play">{ic(PAUSE)}</div><div class="sm">التالية</div><div class="sm">ترجمة</div></div></div>'''
def story(d=False):
    return phone(f'''<div class="pad"><div class="hd"><h1>A New Neighbour</h1><div class="q">؟</div></div><small>قصة • مبتدئ</small>
<div class="card" style="margin-top:14px;opacity:.55"><div class="en">Ali has a new neighbour.</div><div class="ar">لدى علي جار جديد.</div></div>
<div class="card" style="margin-top:10px;border:2px solid var(--snd)"><div class="en">His name is <span class="hl">John</span> and he is from Canada.</div><div class="ar">اسمه جون وهو من كندا.</div></div>
<div class="card" style="margin-top:10px;opacity:.55"><div class="en">He teaches English at the university.</div><div class="ar">يدرّس الإنكليزية في الجامعة.</div></div></div>{player()}''',d)
def lesson(d=False):
    wave='<div class="wave">'+''.join(f'<i style="height:{h}px"></i>' for h in (8,16,20,12,18,9))+'</div>'
    return phone(f'''<div class="pad"><h1>الأصوات القصيرة</h1><small>نفس الصوت ونفس الأزرار بكل صفحة</small>
<h2>1 • زر الجملة</h2><div class="card"><div class="en">The cat sat on the mat.</div><div class="ar">جلست القطة على السجادة.</div><div style="display:flex;gap:8px;margin-top:12px"><span class="pill">{ic(SPK)} استمع</span><span class="pill">ببطء</span></div></div>
<h2>2 • أثناء التشغيل</h2><div class="card"><div class="en">I like <span class="hl">red</span> apples.</div><div style="margin-top:12px"><span class="pill" style="background:var(--snd);color:var(--onsnd)">{wave} إيقاف</span></div></div>
<h2>3 • زر الكلمة</h2><div class="card"><div class="li" style="direction:ltr"><div class="spk">{ic(SPK)}</div><div class="t" style="text-align:left">apple<small>تفاحة</small></div></div><div class="li" style="direction:ltr"><div class="spk off">{ic(SPK)}</div><div class="t" style="text-align:left">/dʒ/<small>ما إلها صوت بعد</small></div></div></div></div>''',d)
def page(name,cols):
    html=f'<!doctype html><meta charset="utf-8"><style>{CSS}</style><div class="row">'+''.join(f'<div class="col"><h3>{t}</h3>{p}</div>' for t,p in cols)+'</div>'
    open(name,'w',encoding='utf8').write(html)
page('screens.html',[('اليوم • فاتح',today()),('اليوم • داكن',today(True)),('المعهد • فاتح',inst())])
page('audio.html',[('القصة: المشغّل الموحد',story()),('أزرار الصوت الثلاثة',lesson()),('المشغّل • داكن',story(True))])
