"""يقصّ الكلام الزائد من التسجيلات المعيبة: يُبقي كتل النص الصحيح فقط (الأصل يُحفظ في m4a_before_leakfix2)."""
import io, os, shutil, subprocess
import numpy as np
from blocks import blocks

W = 'F:/school/english_app/voice_work/'
A = W + 'align/'
V = 'F:/school/english_app/app/src/main/assets/voice/'
B = W + 'm4a_before_leakfix2/'
ff = open(A + 'ffmpeg.txt').read().strip()
RATE = 44100

# الملف -> (أول كتلة، آخر كتلة) من النص الصحيح
KEEP = {
    'v_000': (0, 0), 'v_246': (0, 0), 'v_278': (0, 0), 'v_718': (1, 1), 'v_1596': (2, 2),
    'v_2109': (0, 1), 'v_2156': (0, 1), 'v_2342': (0, 0), 'v_2378': (3, 5), 'v_2393': (3, 3),
    'v_2548': (0, 0), 'v_2556': (2, 2), 'v_2557': (1, 1), 'v_2650': (2, 2), 'v_2688': (2, 2),
    'v_2690': (2, 2), 'v_2713': (3, 3), 'v_2798': (2, 2), 'v_2801': (2, 2), 'v_3108': (0, 0),
    'v_3210': (0, 0), 'v_3375': (2, 2), 'v_3431': (2, 2), 'v_3500': (1, 1), 'v_3524': (1, 1),
    'v_3532': (0, 0), 'v_12407': (1, 1), 'v_12422': (0, 0), 'v_14491': (0, 0), 'v_14682': (0, 0),
    'v_15479': (0, 0),
}


def pcm(path):
    raw = subprocess.run([ff, '-v', 'error', '-i', path, '-f', 's16le', '-ac', '1', '-ar', str(RATE), '-'],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype='<i2')


def encode(x, path):
    x = x.astype(np.float32)
    n_in, n_out = int(RATE * .01), int(RATE * .03)
    x[:n_in] *= np.linspace(0, 1, n_in)
    x[-n_out:] *= np.linspace(1, 0, n_out)
    subprocess.run([ff, '-v', 'error', '-y', '-f', 's16le', '-ar', str(RATE), '-ac', '1', '-i', '-',
                    '-c:a', 'aac', '-b:a', '96k', path], input=x.astype('<i2').tobytes(), check=True)


def original(n):
    os.makedirs(B, exist_ok=True)
    if not os.path.exists(B + n + '.m4a'):
        shutil.copy2(V + n + '.m4a', B + n + '.m4a')
    return pcm(B + n + '.m4a')


def cut(x, start, end, lo, hi):
    """start/end بأجزاء المئة من الثانية، lo/hi حدود لا يُتجاوزها الهامش."""
    s = RATE // 100
    return x[max(lo, start * s - int(RATE * .06)):min(hi, end * s + int(RATE * .12))]


done = []
for n, (first, last) in KEEP.items():
    x = original(n)
    bl = blocks(x, RATE)
    assert last < len(bl), (n, bl)
    s = RATE // 100
    lo = (bl[first - 1][1] * s + bl[first][0] * s) // 2 if first else 0
    hi = (bl[last][1] * s + bl[last + 1][0] * s) // 2 if last + 1 < len(bl) else len(x)
    y = cut(x, bl[first][0], bl[last][1], lo, hi)
    encode(y, V + n + '.m4a')
    done.append(n)
    print(n, len(bl), 'blocks', '%.2fs -> %.2fs' % (len(x) / RATE, len(y) / RATE))

# "sink": تسجيلها يقول "next item" فقط؛ نأخذها من آخر جملة "put the sticks in the sink"
starts = {l.split('\t')[0]: l.split('\t')[2] for l in io.open('F:/school/english_app/app/src/main/assets/timings.tsv', encoding='utf8').read().splitlines()}
at = int(starts['v_1113'].split(',')[-1])
src = pcm(V + 'v_1113.m4a')
word = src[int(RATE * max(0, at - 40) / 1000):]
end = blocks(word, RATE)[-1][1]
original('v_1107')
encode(word[:end * (RATE // 100) + int(RATE * .12)], V + 'v_1107.m4a')
done.append('v_1107')
print('v_1107 from v_1113 at', at, 'ms')

keys = {l.split('\t')[0]: l.split('\t')[1] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}
io.open(A + 'fixed_jobs.tsv', 'w', encoding='utf8').write(''.join(f'{n}\t{keys[n]}\n' for n in done))
print('fixed', len(done))
