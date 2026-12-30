"""هل انتقل أول الجملة التالية إلى آخر التسجيل، أو آخر السابقة إلى أوله؟
python bleed.py make -> bleed_jobs.tsv ؛  python bleed.py read -> المشتبه بها
"""
import io, re, sys

A = 'F:/school/english_app/voice_work/align/'
rows = [l.split('\t') for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()]
rows.sort(key=lambda r: int(re.search(r'\d+$', r[0]).group()))


def heads(w):
    return [' '.join(w[:k]) for k in range(1, min(5, len(w) + 1))]


def tails(w):
    return [' '.join(w[-k:]) for k in range(1, min(5, len(w) + 1))]


if sys.argv[1] == 'make':
    blocks = {}
    for l in io.open(A + 'check_out.tsv', encoding='utf8').read().splitlines():
        p = l.split('\t')
        blocks[p[0]] = [x.split(':')[0] for x in p[2].split(';') if x]
    out, side = [], {}
    for i, (n, k) in enumerate(rows):
        b = blocks.get(n, [])
        if len(b) < 2:
            continue
        w = k.split()
        for tag, rng, own, other in (
                ('end', b[-1], tails(w), heads(rows[i + 1][1].split()) if i + 1 < len(rows) else []),
                ('start', b[0], heads(w), tails(rows[i - 1][1].split()) if i else [])):
            other = [o for o in other if o not in own and o not in k]
            if not other:
                continue
            out.append('%s\t%s\t%s\t%s\n' % (n, own[0], '|'.join(own[1:] + other), rng))
            side['%s %s %s' % (n, own[0], rng)] = (tag, other)
    io.open(A + 'bleed_jobs.tsv', 'w', encoding='utf8').write(''.join(out))
    print('questions', len(out))
else:
    jobs = [l.split('\t') for l in io.open(A + 'bleed_jobs.tsv', encoding='utf8').read().splitlines()]
    keys = dict(rows)
    order = [r[0] for r in rows]
    found = 0
    for j, r in zip(jobs, [x for x in io.open(A + 'bleed_out.tsv', encoding='utf8').read().splitlines() if '\t' in x]):
        n, own0, got = r.split('\t')[:3]
        if got.count(':') < 2:
            continue
        rng, text, conf = got.split(':', 2)
        k = keys[n].split()
        i = order.index(n)
        other = []
        first = own0 == k[0]
        if first and i:
            other = tails(keys[order[i - 1]].split())
        elif not first and i + 1 < len(order):
            other = heads(keys[order[i + 1]].split())
        if text in other and text not in keys[n] and float(conf.rsplit(':', 1)[-1]) >= .85 and len(text.split()) >= 2:
            found += 1
            print(n, 'start' if first else 'end', rng, '| heard:', text, conf, '| key:', keys[n][:50])
    print('suspects', found)
