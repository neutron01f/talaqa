# يقرأ كل باركود رسمه التطبيق في الفحص (build/screens/qr) ويقارنه بالنص الأصلي؛ وأي صورة شاشة تُعطى بعده
import cv2,glob,sys
d='F:/school/english_app/app/build/screens/qr/'; bad=0
qs=[cv2.QRCodeDetectorAruco(),cv2.QRCodeDetector()] # قارئان: كل واحد منهما يفشل أحيانًا في صورة سليمة
read=lambda im: next((t for t in (q.detectAndDecode(im)[0] for q in qs) if t),'')
for f in sorted(glob.glob(d+'*.png')):
    want=open(f[:-3]+'txt',encoding='utf8').read(); got=read(cv2.imread(f)); ok=got==want; bad+=not ok
    print('OK ' if ok else 'BAD',f[-5:],len(want),'' if ok else got)
for f in sys.argv[1:]:
    print(f.split('/')[-1],'->',repr(read(cv2.imread(f))))
sys.exit(bad)
