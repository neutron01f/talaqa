"""check_out.tsv -> تصنيف مشاكل المحتوى في كل مقطع (قراءة فقط)."""
import io, collections

A = 'F:/school/english_app/voice_work/align/'
jobs = {l.split('\t')[0]: l.split('\t') for l in io.open(A + 'check_jobs.tsv', encoding='utf8').read().splitlines()}


def parse(s):
    out = []
    for p in s.split(';'):
        if not p:
            continue
        rng, text, conf = p.split(':', 2)
        a, b = rng.split('-')
        out.append((int(a), int(b), text, float(conf.rsplit(':', 1)[-1])))
    return out


cats = collections.defaultdict(list)
errors = 0
for line in io.open(A + 'check_out.tsv', encoding='utf8').read().splitlines():
    p = line.split('\t')
    if len(p) < 3 or p[2].startswith('ERROR'):
        errors += 1
        continue
    n, key, blocks = p[0], p[1], parse(p[2])
    if not blocks:
        cats['silent'].append((n, key, ''))
        continue
    desc = ' | '.join('%.2f-%.2f %s %.2f' % (a / 100, b / 100, t[:40], c) for a, b, t, c in blocks)
    has_key = any(t == key and c >= .6 for a, b, t, c in blocks)
    leak = [i for i, (a, b, t, c) in enumerate(blocks) if t == 'next item' and c >= .9 and key != 'next item']
    other = [i for i, (a, b, t, c) in enumerate(blocks) if t not in (key, 'next item', '-') and c >= .9]
    if leak and len(blocks) > 1:
        cats['leak_next_item'].append((n, key, desc))
    elif leak:
        cats['only_next_item'].append((n, key, desc))
    elif other and len(blocks) > 1 and has_key:
        cats['extra_neighbor'].append((n, key, desc))
    elif other and len(blocks) == 1 and len(key.split()) >= 3:
        cats['wrong_text'].append((n, key, desc))

print('checked', len(jobs), 'errors', errors)
with io.open(A + 'report.tsv', 'w', encoding='utf8') as f:
    for k, v in cats.items():
        print(k, len(v))
        for n, key, d in v:
            f.write('%s\t%s\t%s\t%s\n' % (k, n, key, d))
for k in cats:
    print('==', k)
    for n, key, d in cats[k][:6]:
        print('  ', n, key[:40], '|', d[:170])
