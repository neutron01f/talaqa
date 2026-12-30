# كتل الأصل (قبل أي قص) للتسجيلات المشتبه بها
import io, os, sys
sys.path.insert(0, 'F:/school/english_app/voice_work/align')
from blocks import *
W = 'F:/school/english_app/voice_work/'
keys = {l.split('\t')[0]: l.split('\t')[1] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}
sus = []
for r in io.open(A + 'trunc_out.tsv', encoding='utf8').read().splitlines():
    n, key, got = r.split('\t')[:3]
    _, text, conf = got.split(':', 2)
    if text != key and float(conf.rsplit(':', 1)[-1]) >= .8:
        sus.append(n)
def pcm(p):
    return np.frombuffer(subprocess.run([ff, '-v', 'error', '-i', p, '-f', 's16le', '-ac', '1', '-ar', '16000', '-'], capture_output=True, check=True).stdout, dtype='<i2')
out = []
for n in sus:
    p = next(W + d + '/' + n + '.m4a' for d in ('m4a_before_leakfix', 'm4a_before_leakfix2') if os.path.exists(W + d + '/' + n + '.m4a'))
    a = pcm(p); cur = pcm('F:/school/english_app/app/src/main/assets/voice/' + n + '.m4a')
    bl = blocks(a, gap=12)
    print(n, 'orig %.2fs now %.2fs' % (len(a) / 16000, len(cur) / 16000), ' '.join('%.2f-%.2f' % (x / 100, y / 100) for x, y in bl))
    for i, (x, y) in enumerate(bl):
        save(A + f'blk/{n}_{i}.wav', a[max(0, x * 160 - 1600):y * 160 + 1600]); out.append(f'{n}_{i}\t{keys[n]}\t{x/100}\t{y/100}\n')
io.open(A + 'blkq.tsv', 'w', encoding='utf8').write(''.join(out))
