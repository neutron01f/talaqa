"""يرجّع أول الجملة الذي حذفه القص السابق: من بداية الأصل إلى نهاية الملف الحالي."""
import io, sys
import numpy as np
sys.path.insert(0, 'F:/school/english_app/voice_work/align')
from blocks import ff, A, subprocess

W = 'F:/school/english_app/voice_work/'
V = 'F:/school/english_app/app/src/main/assets/voice/'
R = 44100
keys = {l.split('\t')[0]: l.split('\t')[1] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}


def pcm(p):
    return np.frombuffer(subprocess.run([ff, '-v', 'error', '-i', p, '-f', 's16le', '-ac', '1', '-ar', str(R), '-'],
                                        capture_output=True, check=True).stdout, dtype='<i2').astype(np.float64)


names = sys.argv[1:]
for n in names:
    a, c = pcm(W + 'm4a_before_leakfix/' + n + '.m4a'), pcm(V + n + '.m4a')
    size = 1 << int(np.ceil(np.log2(len(a) + len(c))))
    cor = np.fft.irfft(np.fft.rfft(a, size) * np.conj(np.fft.rfft(c, size)), size)
    cor = np.concatenate([cor[-(len(c) // 2):], cor[:len(a)]])
    end = int(np.argmax(cor)) - len(c) // 2 + len(c)
    y = a[:min(end, len(a))].copy()
    k = int(R * .03)
    y[-k:] *= np.linspace(1, 0, k)
    subprocess.run([ff, '-v', 'error', '-y', '-f', 's16le', '-ar', str(R), '-ac', '1', '-i', '-', '-c:a', 'aac', '-b:a', '96k', V + n + '.m4a'],
                   input=y.astype('<i2').tobytes(), check=True)
    print(n, 'now %.2fs -> %.2fs' % (len(c) / R, len(y) / R))
io.open(A + 'fixed_jobs.tsv', 'w', encoding='utf8').write(''.join(f'{n}\t{keys[n]}\n' for n in names))
