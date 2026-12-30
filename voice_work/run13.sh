cd /f/school/english_app
ls voice_work/b13/gemini_voice/audio | sed 's/^L_//; s/\.wav$//' | VOICE_TRIAL=1 xargs -P 3 -I{} python -I -X utf8 tools/voice_long.py voice_work/b13/gemini_voice/audio/L_{}.wav voice_work/b13/w{} gemini_voice/L/L_{}.txt > voice_work/b13/log.txt 2>&1
rm -rf voice_work/new_wav; mkdir voice_work/new_wav
for f in voice_work/b13/gemini_voice/audio/L_*.wav; do d=$(basename $f .wav); d=${d#L_}; VOICE_REUSE=1 python -I -X utf8 tools/voice_long.py $f voice_work/b13/w$d gemini_voice/L/L_$d.txt | tail -1 | sed "s/^/$d /"; done > voice_work/b13/apply.log 2>&1
cp voice_work/new_wav/*.wav voice_work/wav_backup/
bash voice_work/post.sh
echo ok > voice_work/run13.done
