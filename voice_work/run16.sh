cd /f/school/english_app
while [ ! -f voice_work/run15.done ]; do sleep 10; done
ls voice_work/b15/gemini_voice/audio | sed 's/\.wav$//' | VOICE_TRIAL=1 xargs -P 3 -I{} python -I -X utf8 tools/voice_long.py voice_work/b15/gemini_voice/audio/{}.wav voice_work/b15/w{} gemini_voice/R/{}.txt > voice_work/b15/log.txt 2>&1
rm -rf voice_work/new_wav; mkdir voice_work/new_wav
for f in voice_work/b15/gemini_voice/audio/R_*.wav; do d=$(basename $f .wav); VOICE_REUSE=1 python -I -X utf8 tools/voice_long.py $f voice_work/b15/w$d gemini_voice/R/$d.txt | tail -1 | sed "s/^/$d /"; done > voice_work/b15/apply.log 2>&1
cp voice_work/new_wav/*.wav voice_work/wav_backup/
rm -f voice_work/post.done; bash voice_work/post.sh
echo ok > voice_work/run16.done
