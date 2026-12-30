import io
A='F:/school/english_app/app/src/main/assets/'
def rd(f): return io.open(A+f,encoding='utf8',newline='').read()
def wr(f,s): io.open(A+f,'w',encoding='utf8',newline='').write(s)
s=rd('stories.txt')
for a,b in [
 ("نظر على الطاولة وتحت السرير وفي المطبخ، لكن المفتاح لم يكن هناك.","نظر على الطاولة. نظر تحت السرير. نظر في المطبخ، لكن المفتاح لم يكن هناك."),
 ("ليس عليك أن تكون سريعًا، عليك فقط أن تحضر كل يوم.","ليس عليك أن تكون سريعًا. عليك فقط أن تحضر كل يوم."),
 ("كل صباح يتعلم خمس كلمات، وكل مساء يقرأ صفحة بصوت عالٍ ويسجل صوته، ثم يسمع ويجد أخطاءه ويحاول ثانية.","كل صباح يتعلم خمس كلمات. وكل مساء يقرأ صفحة بصوت عالٍ ويسجل صوته. ثم يسمع ويجد أخطاءه ويحاول ثانية."),
 ("وجد حقيبة سوداء على المقعد الخلفي، فيها مال كثير وجواز سفر.","وجد حقيبة سوداء على المقعد الخلفي لسيارته. وكان في الحقيبة مال كثير وجواز سفر."),
 ("كان الرجل يبكي في صالة الفندق؛ إنه مال عملية أمه.","كان الرجل يبكي في صالة الفندق. إنه مال عملية أمه."),
 ("عرض عليه الرجل مكافأة فرفض عباس وقال: أنا أنام مرتاحًا في الليل، وهذا أغلى من حقيبتك.","عرض عليه الرجل مكافأة فرفض عباس. قال: أنا أنام مرتاحًا في الليل، وهذا أغلى من حقيبتك."),
]:
    assert s.count(a)==1,a; s=s.replace(a,b)
wr('stories.txt',s)
g=rd('glossary.tsv'); nl='\r\n' if '\r\n' in g else '\n'
g=g.rstrip('\r\n')+nl+nl.join(['portable|محمول، سهل النقل','realize|يدرك، ينتبه إلى','daniel|دانيال (اسم)'])+nl; wr('glossary.tsv',g)
T={"the sound /dʒ/ is close to the Arabic “ج” (jīm), but":"صوت /dʒ/ قريب من الجيم العربية، لكن","2. /ʒ/ a soft, non-plosive “ج” similar to the French":"2. /ʒ/ جيم ناعمة بلا انفجار، تشبه الفرنسية",
"◆ It resembles the Arabic “انـغ” sound but without the":"◆ يشبه صوت «انغ» بالعربية، لكن بدون","[غ] (ghayn) consonant.":"لفظ حرف الغين.","Say مممم and feel the vibration":"قل «مممم» وحِسّ بالاهتزاز","Say ننن and notice the tongue":"قل «ننن» ولاحظ موضع","position.":"اللسان.",
"◆ Vibration → /ð/":"◆ مع اهتزاز ← /ð/","First : C = /k/":"أولًا: حرف C يُلفظ /k/","A\\ Before (A, O, U)":"أ) قبل الحروف A وO وU",
"Exercises":"تمارين","Exercises:":"تمارين","Notes:":"ملاحظات","Note":"ملاحظة","Tips":"نصائح","Tips:":"نصائح","Tip":"نصيحة","Example :":"مثال","Examples :":"أمثلة","Remember :":"تذكّر","Hint :":"تلميح","Notice":"لاحظ","Test :":"اختبار","Practice":"تدرّب",
"Silent G":"حرف G الصامت","Silent K":"حرف K الصامت","Pattern":"القاعدة","Spelling":"الإملاء","Features:":"الصفات","Voice":"الصوت (الاهتزاز)","3 Continuous":"3 مستمر","4 Voiceless":"4 مهموس (بلا اهتزاز)","unvoiced":"مهموس (بلا اهتزاز)","alveolar":"لثوي","dental":"أسناني","postalveolar":"خلف اللثة","fricative":"احتكاكي",
"/p/ examples":"أمثلة على /p/","/m/ Sound":"صوت /m/","/n/ Sound":"صوت /n/"}
for x in 'pbtdkgszlr': T[f'Consonant /{x}/']=f'الصوت الساكن /{x}/'
t=rd('translations.tsv'); nl='\r\n' if '\r\n' in t else '\n'; have={l.split('\t')[0] for l in t.splitlines()}
add=[f'{k}\t{v}' for k,v in T.items() if k not in have]; wr('translations.tsv',t.rstrip('\r\n')+nl+nl.join(add)+nl); print('translations +',len(add))
b=rd('book.txt'); print(b.count('/z /')); wr('book.txt',b.replace('/z /','/z/'))
