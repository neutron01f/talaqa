cd /f/school/english_app
rm -f voice_work/suspects_*.txt voice_work/trim/*.wav
for k in 0 1 2 3; do python -I -X utf8 tools/voice_check.py $k 4 > voice_work/chk_$k.log 2>&1 & done; wait
# فحص الكلمات الجديدة فقط
python -I -X utf8 - <<'P'
import glob,os
new={f[:-4] for f in os.listdir('voice_work/new_wav')}
for f in glob.glob('voice_work/suspects_*.txt'):
    rows=[l for l in open(f,encoding='utf8').read().split('\n') if l and l.split('\t')[0] in new]
    open(f,'w',encoding='utf8').write('\n'.join(rows))
P
python -I -X utf8 tools/voice_trim.py > voice_work/trim.log 2>&1
rm -rf voice_work/enc_in; mkdir voice_work/enc_in; cp voice_work/new_wav/*.wav voice_work/enc_in/; cp voice_work/trim/*.wav voice_work/enc_in/
for n in $(ls voice_work/trim | sed 's/.wav//'); do rm -f voice_work/m4a/$n.m4a app/src/main/res/raw/$n.m4a; done
for k in 0 1 2 3; do powershell -NoProfile -ExecutionPolicy Bypass -File voice_work/encdir.ps1 'F:\school\english_app\voice_work\enc_in' 'F:\school\english_app\voice_work\m4a' $k 4 > voice_work/enc_$k.log 2>&1 & done; wait
cp voice_work/m4a/*.m4a app/src/main/res/raw/
echo finished > voice_work/post.done
