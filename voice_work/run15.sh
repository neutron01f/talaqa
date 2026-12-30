cd /f/school/english_app
rm -rf voice_work/b14/m; mkdir -p voice_work/b14/m
i=0
for pair in 903:908 904:909 905:910 906:911; do a=${pair%:*}; t=${pair#*:}; echo "$a $t"; done | VOICE_TRIAL=1 xargs -P 2 -L1 sh -c 'python -I -X utf8 tools/voice_long.py voice_work/b14/gemini_voice/audio/L_$0.wav voice_work/b14/m/w$0 gemini_voice/L/L_$1.txt' > voice_work/b14/m/log.txt 2>&1
rm -rf voice_work/new_wav; mkdir voice_work/new_wav
for pair in 903:908 904:909 905:910 906:911; do a=${pair%:*}; t=${pair#*:}; VOICE_REUSE=1 python -I -X utf8 tools/voice_long.py voice_work/b14/gemini_voice/audio/L_$a.wav voice_work/b14/m/w$a gemini_voice/L/L_$t.txt | tail -1 | sed "s/^/$a /"; done > voice_work/b14/m/apply.log 2>&1
cp voice_work/new_wav/*.wav voice_work/wav_backup/
rm -f voice_work/post.done; bash voice_work/post.sh
echo ok > voice_work/run15.done
