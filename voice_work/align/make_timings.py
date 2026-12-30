"""align.tsv -> assets/timings.tsv : v_N <TAB> مدة المقطع ms <TAB> بداية كل كلمة ms"""
import io, sys

A = 'F:/school/english_app/voice_work/align/'
OUT = 'F:/school/english_app/app/src/main/assets/timings.tsv'
src = sys.argv[1] if len(sys.argv) > 1 else 'align.tsv'

rows = [l.split('\t') for l in io.open(A + src, encoding='utf8').read().splitlines()]
want = {l.split('\t')[0] for l in io.open(A + 'jobs_all.tsv', encoding='utf8').read().splitlines()}
out, bad = [], []
for r in rows:
    if len(r) < 11 or not r[10]:
        bad.append(r[0])
        continue
    starts = [int(x) for x in r[10].split(',')]
    for i in range(1, len(starts)):  # لا يرجع التلوين إلى الخلف
        starts[i] = max(starts[i], starts[i - 1])
    out.append('%s\t%s\t%s\n' % (r[0], r[2], ','.join(map(str, starts))))

missing = want - {r[0] for r in rows}
io.open(OUT, 'w', encoding='utf8', newline='\n').write(''.join(out))
print('clips', len(out), 'bad', len(bad), 'missing', len(missing))
