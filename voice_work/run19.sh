cd /f/school/english_app
VOICE_TRIAL=1 python -I -X utf8 tools/voice_long.py voice_work/b18/gemini_voice/audio/V_001.wav voice_work/b18/wV gemini_voice/V/V_001.txt > voice_work/b18/log.txt 2>&1
rm -rf voice_work/new_wav; mkdir voice_work/new_wav
VOICE_REUSE=1 python -I -X utf8 tools/voice_long.py voice_work/b18/gemini_voice/audio/V_001.wav voice_work/b18/wV gemini_voice/V/V_001.txt > voice_work/b18/apply.log 2>&1
cp voice_work/new_wav/*.wav voice_work/wav_backup/
rm -f voice_work/post.done; bash voice_work/post.sh
echo ok > voice_work/run19.done
