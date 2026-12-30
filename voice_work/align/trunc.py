"""فحص البتر: هل يفضّل المتعرّف نسخةً من النص ناقصةً كلماتٍ من أوله أو آخره؟
python trunc.py make   -> trunc_jobs.tsv (للتسجيلات المقصوصة سابقًا)
python trunc.py read   -> يعرض المشتبه بها من trunc_out.tsv
"""
import io, os, sys

W = 'F:/school/english_app/voice_work/'
A = W + 'align/'
keys = {l.split('\t')[0]: l.split('\t')[1] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}

if sys.argv[1] == 'make':
    names = {f[:-4] for d in ('m4a_before_leakfix', 'm4a_before_leakfix2') for f in os.listdir(W + d)}
    dur = {l.split('\t')[0]: int(l.split('\t')[1]) for l in io.open('F:/school/english_app/app/src/main/assets/timings.tsv', encoding='utf8').read().splitlines()}
    out = []
    for n in sorted(names):
        w = keys.get(n, '').split()
        if len(w) < 2 or n not in dur:
            continue
        cuts = [' '.join(w[k:]) for k in range(1, min(5, len(w)))] + [' '.join(w[:-k]) for k in range(1, min(5, len(w)))]
        out.append('%s\t%s\t%s\t0-%d\n' % (n, keys[n], '|'.join(cuts), dur[n] // 10))
    io.open(A + 'trunc_jobs.tsv', 'w', encoding='utf8').write(''.join(out))
    print('clips', len(out), 'of', len(names))
else:
    bad = 0
    rows = io.open(A + 'trunc_out.tsv', encoding='utf8').read().splitlines()
    for r in rows:
        n, key, got = r.split('\t')[:3]
        _, text, conf = got.split(':', 2)
        if text != key and float(conf.rsplit(':', 1)[-1]) >= .8:
            bad += 1
            print(n, '| text:', key[:60], '| heard:', text[:60], conf)
    print('suspect', bad, 'of', len(rows))
