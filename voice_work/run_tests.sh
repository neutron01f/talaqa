# bash run_tests.sh [أمر Gradle إضافي]: الاختبارات بلا إنترنت مع ملخص واضح من ملفات النتائج الجديدة فقط
cd /f/school/english_app; touch voice_work/.t0
powershell -NoProfile -ExecutionPolicy Bypass -File 'F:\school\english_app\tools\gradle.ps1' testReleaseUnitTest "$@" --offline '-Dorg.gradle.daemon.idletimeout=600000' > voice_work/t86.log 2>&1
python -X utf8 - <<'PY'
import re,glob,os
t0=os.path.getmtime('F:/school/english_app/voice_work/.t0'); t=0; bad=0
for f in glob.glob('F:/school/english_app/app/build/test-results/testReleaseUnitTest/*.xml'):
    if os.path.getmtime(f)<t0: continue
    s=open(f,encoding='utf8').read(); t+=len(re.findall('<testcase',s))
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*time="([^"]+)">\s*<failure message="([^"]*)"[^>]*>((?:.|\n)*?)</failure>',s): bad+=1; print('FAIL',m[1],m[2],m[3][:2600],[l.strip() for l in m[4].split('\n') if 'iqadam' in l][:4],'\n')
print('fresh tests',t,'failed',bad)
PY
grep -a "^e: \|BUILD\|OutOfMemory" build_last.log | sort | uniq -c | head; ls -la --time-style=+%T app/build/screens | awk '{print $6,$7}'; date +%T
