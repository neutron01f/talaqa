import io
p='F:/school/english_app/tools/align/Align.cs'
s=io.open(p,encoding='utf8').read()
def rep(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a[:70]); s=s.replace(a,b)
rep('''    /** ميزات كل إطار 10ms ضمن [from,to): معاملات MFCC وفرقها وطاقة، مطبّعة لكل مقطع. */
    static float[][] Features(short[] a, int from, int to)
    {
        int n = to - from; var c = new double[n][];''','''    /** أرقام الإطارات المنطوقة: السكتات (100ms فأكثر) تُحذف قبل المطابقة حتى لا تشوّهها. */
    static int[] Speech(double[] rms, double th)
    {
        var on = rms.Select(v => v >= th).ToArray();
        for (int i = 0, last = -1; i < on.Length; i++)
            if (on[i]) { if (last >= 0 && i - last - 1 < 10) for (int k = last + 1; k < i; k++) on[k] = true; last = i; }
        for (int i = 0; i < on.Length; )
        {
            if (!on[i]) { i++; continue; }
            int j = i; while (j < on.Length && on[j]) j++;
            if (j - i < 4) for (int k = i; k < j; k++) on[k] = false;
            i = j;
        }
        return Enumerable.Range(0, on.Length).Where(i => on[i]).ToArray();
    }

    /** ميزات الإطارات المطلوبة: معاملات MFCC وفرقها وطاقة، مطبّعة لكل مقطع. */
    static float[][] Features(short[] a, int[] frames)
    {
        int from = frames[0], n = frames[frames.Length - 1] - from + 1; var c = new double[n][];''')
rep('''        int dim = 2 * (NCEP + 1); var x = new double[n][];
        for (int f = 0; f < n; f++)
        {
            x[f] = new double[dim];
            for (int q = 0; q <= NCEP; q++)
            {
                x[f][q] = c[f][q];
                x[f][NCEP + 1 + q] = (c[Math.Min(n - 1, f + 2)][q] - c[Math.Max(0, f - 2)][q]);
            }
        }''','''        int dim = 2 * (NCEP + 1); var x = new double[frames.Length][];
        for (int i = 0; i < frames.Length; i++)
        {
            int f = frames[i] - from; x[i] = new double[dim];
            for (int q = 0; q <= NCEP; q++)
            {
                x[i][q] = c[f][q];
                x[i][NCEP + 1 + q] = (c[Math.Min(n - 1, f + 2)][q] - c[Math.Max(0, f - 2)][q]);
            }
        }
        n = frames.Length;''')
a=s.index('        int ga, gb, ta, tb; Voiced(')
b=s.index('        // توقيت كل كلمة في المرجع',a)
s=s[:a]+'''        int[] gi = Speech(rg, thg), ti = Speech(rt, tht);
        int ga = gi.Length > 0 ? gi[0] : 0, gb = gi.Length > 0 ? gi[gi.Length - 1] + 1 : 0;
        int ta = ti.Length > 0 ? ti[0] : 0, tb = ti.Length > 0 ? ti[ti.Length - 1] + 1 : 0;
        var res = new Result { Dur = g.Length / (SR / 1000), Lead = ga * 10, Tail = (rg.Length - gb) * 10, RefDur = ti.Length * 10, Voice = gi.Length * 10 };
        double peak = rg.Length == 0 ? 1 : rg.Max();
        res.FirstAmp = rg.Length == 0 ? 0 : (int)(100 * rg[0] / peak);
        res.LastAmp = rg.Length == 0 ? 0 : (int)(100 * rg[rg.Length - 1] / peak);
        var words = text.Split(new[] { ' ' }, StringSplitOptions.RemoveEmptyEntries);
        var starts = Enumerable.Repeat(-1, words.Length).ToArray();
        if (gi.Length < 3 || ti.Length < 3) { res.Starts = starts.Select(v => Math.Max(0, v)).ToArray(); res.Cost = 99; return res; }
'''+s[b:]
rep('var map = Dtw(Features(t, ta, tb), Features(g, ga, gb), out cost);','var map = Dtw(Features(t, ti), Features(g, gi), out cost);')
rep('''            int f = Math.Max(0, Math.Min(map.Length - 1, refMs[i] / 10 - ta));
            int at = i == 0 ? ga : ga + map[f];''','''            int f = 0; while (f < ti.Length - 1 && ti[f] < refMs[i] / 10) f++;
            int at = i == 0 ? ga : gi[map[f]];''')
rep('''                for (int k = Math.Max(ga + 1, at - 30); k < Math.Min(gb, at + 22); k++)
                    if (rg[k] >= thg && rg[k - 1] < thg)
                    {
                        int q = k - 1; while (q > ga && rg[q - 1] < thg) q--;
                        if (k - q >= 9 && Math.Abs(k - at) < bestDist) { bestDist = Math.Abs(k - at); bestEnd = k; }
                    }''','''                for (int k = 1; k < gi.Length; k++)
                    if (gi[k] - gi[k - 1] > 9 && gi[k] >= at - 20 && gi[k] <= at + 18 && Math.Abs(gi[k] - at) < bestDist) { bestDist = Math.Abs(gi[k] - at); bestEnd = gi[k]; }''')
a=s.index('    static void Voiced(')
b=s.index('    class Result',a)
s=s[:a]+s[b:]
io.open(p,'w',encoding='utf8',newline='\n').write(s)
print('ok')
