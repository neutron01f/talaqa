"""ماذا حذف القص السابق من كل تسجيل؟ يحدد موضع الملف الحالي داخل الأصل، ثم يستخرج
كتل الكلام التي خرجت منه ليُعرف هل هي "next item" أم كلمات من النص."""
import io, os, sys
import numpy as np
sys.path.insert(0, 'F:/school/english_app/voice_work/align')
from blocks import *

W = 'F:/school/english_app/voice_work/'
keys = {l.split('\t')[0]: l.split('\t')[1] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}


def pcm(p):
    return np.frombuffer(subprocess.run([ff, '-v', 'error', '-i', p, '-f', 's16le', '-ac', '1', '-ar', '16000', '-'],
                                        capture_output=True, check=True).stdout, dtype='<i2').astype(np.float64)


SRC = sys.argv[1] + '/' if len(sys.argv) > 1 else 'm4a_before_leakfix/'
LIST = sys.argv[2] if len(sys.argv) > 2 else None
names = [x.strip() for x in io.open(A + LIST, encoding='utf8')] if LIST else [f[:-4] + '.m4a' for f in os.listdir(W + 'm4a_before_leakfix')]
again = set(os.listdir(W + 'm4a_before_leakfix2'))
out, clips, rows = [], 0, 0
for f in sorted(names):
    n = f[:-4]
    if f in again or n not in keys or not os.path.exists(W + SRC + (f if SRC != 'wav_backup/' else n + '.wav')):
        continue
    a = pcm(W + SRC + f if SRC != 'wav_backup/' else W + SRC + n + '.wav')
    c = pcm('F:/school/english_app/app/src/main/assets/voice/' + f)
    clips += 1
    # موضع الحالي داخل الأصل: أعلى ترابط مطبَّع
    size = 1 << int(np.ceil(np.log2(len(a) + len(c))))
    cor = np.fft.irfft(np.fft.rfft(a, size) * np.conj(np.fft.rfft(c, size)), size)
    cor = np.concatenate([cor[-(len(c) // 2):], cor[:len(a)]])
    off = int(np.argmax(cor)) - len(c) // 2
    lo, hi = off, off + len(c)
    for i, (x, y) in enumerate(blocks(a.astype('<i2'), gap=12)):
        s, e = x * 160, y * 160
        inside = max(0, min(e, hi) - max(s, lo))
        if inside < (e - s) * .7:
            save(A + f'blk/{n}_{i}.wav', a[max(0, s - 1600):e + 1600].astype('<i2'))
            out.append(f'{n}_{i}\t{keys[n]}\t{x/100}\t{y/100}\n')
io.open(A + 'blkq.tsv', 'w', encoding='utf8').write(''.join(out))
print('clips', clips, 'dropped blocks', len(out))
