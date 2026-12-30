cd /f/school/english_app
rm -rf voice_work/new_wav; mkdir voice_work/new_wav
VOICE_REUSE=1 python -I -X utf8 tools/voice_long.py voice_work/b20/gemini_voice/audio/W_001.wav voice_work/b20/wW gemini_voice/W/W_001.txt > voice_work/b20/apply.log 2>&1
python -I -X utf8 voice_work/add_single.py > voice_work/single.log 2>&1
cp voice_work/new_wav/*.wav voice_work/wav_backup/ 2>/dev/null
cp voice_work/single_wav/*.wav voice_work/new_wav/ 2>/dev/null
rm -f voice_work/post.done; bash voice_work/post.sh
echo ok > voice_work/run20.done
