// محاذاة قسرية بلا إنترنت: ينطق محرك ويندوز النص نفسه (ومعه توقيت كل كلمة)،
// ثم يطابق MFCC + DTW بينه وبين تسجيل جمناي لنقل التوقيت إليه.
// Align.exe <ffmpeg> <voiceDir> <jobs.tsv: n\ttext> <out.tsv> [selftest]
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Speech.AudioFormat;
using System.Speech.Synthesis;
using System.Text;
using System.Threading;

class Inline : SynchronizationContext
{
    public override void Post(SendOrPostCallback d, object state) { d(state); }
    public override void Send(SendOrPostCallback d, object state) { d(state); }
}

static class Align
{
    const int SR = 16000, HOP = 160, WIN = 400, NFFT = 512, NMEL = 26, NCEP = 12;

    static short[] Decode(string ffmpeg, string path)
    {
        var p = new Process();
        p.StartInfo = new ProcessStartInfo(ffmpeg, "-v error -i \"" + path + "\" -f s16le -ac 1 -ar 16000 -") { UseShellExecute = false, RedirectStandardOutput = true, CreateNoWindow = true };
        p.Start();
        var ms = new MemoryStream(); p.StandardOutput.BaseStream.CopyTo(ms); p.WaitForExit();
        return ToShorts(ms.ToArray());
    }

    static short[] ToShorts(byte[] b) { var s = new short[b.Length / 2]; Buffer.BlockCopy(b, 0, s, 0, s.Length * 2); return s; }

    static short[] Speak(SpeechSynthesizer synth, string text, List<int[]> marks)
    {
        var ms = new MemoryStream();
        EventHandler<SpeakProgressEventArgs> h = (o, e) => marks.Add(new[] { e.CharacterPosition, (int)e.AudioPosition.TotalMilliseconds });
        synth.SpeakProgress += h;
        synth.SetOutputToAudioStream(ms, new SpeechAudioFormatInfo(SR, AudioBitsPerSample.Sixteen, AudioChannel.Mono));
        synth.Speak(text);
        synth.SetOutputToNull();
        synth.SpeakProgress -= h;
        return ToShorts(ms.ToArray());
    }

    static double[] Rms(short[] a)
    {
        int n = a.Length / HOP; var r = new double[n];
        for (int i = 0; i < n; i++) { double s = 0; for (int k = 0; k < HOP; k++) { double v = a[i * HOP + k]; s += v * v; } r[i] = Math.Sqrt(s / HOP); }
        return r;
    }

    static double Threshold(double[] rms)
    {
        if (rms.Length == 0) return 100;
        var sorted = (double[])rms.Clone(); Array.Sort(sorted);
        double loud = sorted[(int)(sorted.Length * 0.95)];
        return Math.Max(80, loud * 0.04);
    }

    static void Fft(double[] re, double[] im)
    {
        int n = re.Length;
        for (int i = 1, j = 0; i < n; i++)
        {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; }
        }
        for (int len = 2; len <= n; len <<= 1)
        {
            double ang = -2 * Math.PI / len, wr = Math.Cos(ang), wi = Math.Sin(ang);
            for (int i = 0; i < n; i += len)
            {
                double cr = 1, ci = 0;
                for (int k = 0; k < len / 2; k++)
                {
                    int a = i + k, b = a + len / 2;
                    double xr = re[b] * cr - im[b] * ci, xi = re[b] * ci + im[b] * cr;
                    re[b] = re[a] - xr; im[b] = im[a] - xi; re[a] += xr; im[a] += xi;
                    double nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr;
                }
            }
        }
    }

    static double[][] bank;
    static double[] hamming;
    static void Init()
    {
        hamming = Enumerable.Range(0, WIN).Select(i => 0.54 - 0.46 * Math.Cos(2 * Math.PI * i / (WIN - 1))).ToArray();
        Func<double, double> mel = f => 2595 * Math.Log10(1 + f / 700);
        Func<double, double> hz = m => 700 * (Math.Pow(10, m / 2595) - 1);
        double lo = mel(80), hi = mel(7600);
        var pts = Enumerable.Range(0, NMEL + 2).Select(i => hz(lo + (hi - lo) * i / (NMEL + 1)) * NFFT / SR).ToArray();
        bank = new double[NMEL][];
        for (int m = 0; m < NMEL; m++)
        {
            bank[m] = new double[NFFT / 2 + 1];
            for (int k = 0; k <= NFFT / 2; k++)
            {
                double up = (k - pts[m]) / (pts[m + 1] - pts[m]), down = (pts[m + 2] - k) / (pts[m + 2] - pts[m + 1]);
                bank[m][k] = Math.Max(0, Math.Min(up, down));
            }
        }
    }

    /** أرقام الإطارات المنطوقة: السكتات (100ms فأكثر) تُحذف قبل المطابقة حتى لا تشوّهها. */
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
        int from = frames[0], n = frames[frames.Length - 1] - from + 1; var c = new double[n][];
        var re = new double[NFFT]; var im = new double[NFFT]; var e = new double[NMEL];
        for (int f = 0; f < n; f++)
        {
            int start = (from + f) * HOP - (WIN - HOP) / 2;
            Array.Clear(re, 0, NFFT); Array.Clear(im, 0, NFFT);
            for (int i = 0; i < WIN; i++)
            {
                int j = start + i; if (j < 1 || j >= a.Length) continue;
                re[i] = (a[j] - 0.97 * a[j - 1]) * hamming[i];
            }
            Fft(re, im);
            for (int m = 0; m < NMEL; m++) { double s = 0; for (int k = 0; k <= NFFT / 2; k++) if (bank[m][k] > 0) s += bank[m][k] * (re[k] * re[k] + im[k] * im[k]); e[m] = Math.Log(s + 1000); }
            c[f] = new double[NCEP + 1];
            for (int q = 0; q <= NCEP; q++) { double s = 0; for (int m = 0; m < NMEL; m++) s += e[m] * Math.Cos(Math.PI * q * (m + 0.5) / NMEL); c[f][q] = s; }
        }
        int dim = 2 * (NCEP + 1); var x = new double[frames.Length][];
        for (int i = 0; i < frames.Length; i++)
        {
            int f = frames[i] - from; x[i] = new double[dim];
            for (int q = 0; q <= NCEP; q++)
            {
                x[i][q] = c[f][q];
                x[i][NCEP + 1 + q] = (c[Math.Min(n - 1, f + 2)][q] - c[Math.Max(0, f - 2)][q]);
            }
        }
        n = frames.Length;
        for (int d = 0; d < dim; d++)
        {
            double mean = 0, var = 0;
            for (int f = 0; f < n; f++) mean += x[f][d];
            mean /= n;
            for (int f = 0; f < n; f++) var += (x[f][d] - mean) * (x[f][d] - mean);
            double sd = Math.Sqrt(var / n) + 1e-6, w = (d == 0 || d == NCEP + 1) ? 1.6 : 1.0;
            for (int f = 0; f < n; f++) x[f][d] = (x[f][d] - mean) / sd * w;
        }
        return x.Select(v => v.Select(z => (float)z).ToArray()).ToArray();
    }

    /** يعيد لكل إطار من المرجع أول إطار يقابله في التسجيل، ومتوسط الكلفة. */
    static int[] Dtw(float[][] r, float[][] g, out double cost)
    {
        int n = r.Length, m = g.Length;
        var D = new double[n, m]; var back = new byte[n, m];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < m; j++)
            {
                double s = 0; var a = r[i]; var b = g[j];
                for (int d = 0; d < a.Length; d++) { double t = a[d] - b[d]; s += t * t; }
                double c = Math.Sqrt(s), best = 0; byte from = 0;
                if (i > 0 && j > 0) { best = D[i - 1, j - 1] + 2 * c; from = 1; }
                if (i > 0) { double v = D[i - 1, j] + 1.15 * c; if (from == 0 || v < best) { best = v; from = 2; } }
                if (j > 0) { double v = D[i, j - 1] + 1.15 * c; if (from == 0 || v < best) { best = v; from = 3; } }
                D[i, j] = from == 0 ? 2 * c : best; back[i, j] = from;
            }
        var first = new int[n]; int x = n - 1, y = m - 1;
        while (true)
        {
            first[x] = y;
            byte f = back[x, y];
            if (f == 0) break;
            if (f == 1) { x--; y--; } else if (f == 2) x--; else y--;
        }
        cost = D[n - 1, m - 1] / (n + m);
        return first;
    }

    class Result { public int Dur, Lead, Tail, FirstAmp, LastAmp, RefDur, Voice; public int[] Starts; public double Cost; }

    static Result Run(SpeechSynthesizer synth, string text, short[] g)
    {
        var marks = new List<int[]>();
        var t = Speak(synth, text, marks);
        var rg = Rms(g); var rt = Rms(t);
        double thg = Threshold(rg), tht = Threshold(rt);
        int[] gi = Speech(rg, thg), ti = Speech(rt, tht);
        int ga = gi.Length > 0 ? gi[0] : 0, gb = gi.Length > 0 ? gi[gi.Length - 1] + 1 : 0;
        int ta = ti.Length > 0 ? ti[0] : 0, tb = ti.Length > 0 ? ti[ti.Length - 1] + 1 : 0;
        var res = new Result { Dur = g.Length / (SR / 1000), Lead = ga * 10, Tail = (rg.Length - gb) * 10, RefDur = ti.Length * 10, Voice = gi.Length * 10 };
        double peak = rg.Length == 0 ? 1 : rg.Max();
        res.FirstAmp = rg.Length == 0 ? 0 : (int)(100 * rg[0] / peak);
        res.LastAmp = rg.Length == 0 ? 0 : (int)(100 * rg[rg.Length - 1] / peak);
        var words = text.Split(new[] { ' ' }, StringSplitOptions.RemoveEmptyEntries);
        var starts = Enumerable.Repeat(-1, words.Length).ToArray();
        if (gi.Length < 3 || ti.Length < 3) { res.Starts = starts.Select(v => Math.Max(0, v)).ToArray(); res.Cost = 99; return res; }
        // توقيت كل كلمة في المرجع
        var offs = new int[words.Length]; { int at = 0; for (int i = 0; i < words.Length; i++) { at = text.IndexOf(words[i], at, StringComparison.Ordinal); offs[i] = at; at += words[i].Length; } }
        var refMs = Enumerable.Repeat(-1, words.Length).ToArray();
        foreach (var mk in marks)
        {
            int w = 0; while (w + 1 < words.Length && offs[w + 1] <= mk[0]) w++;
            if (refMs[w] < 0) refMs[w] = mk[1];
        }
        refMs[0] = ta * 10;
        for (int i = 1; i < words.Length; i++)
            if (refMs[i] < 0) { int j = i; while (j < words.Length && refMs[j] < 0) j++; int end = j < words.Length ? refMs[j] : tb * 10; for (int k = i; k < j; k++) refMs[k] = refMs[i - 1] + (end - refMs[i - 1]) * (k - i + 1) / (j - i + 1); }
        double cost;
        var map = Dtw(Features(t, ti), Features(g, gi), out cost);
        res.Cost = cost;
        for (int i = 0; i < words.Length; i++)
        {
            int f = 0; while (f < ti.Length - 1 && ti[f] < refMs[i] / 10) f++;
            int at = i == 0 ? ga : gi[map[f]];
            if (i > 0)
            {
                // إذا وُجد سكوت قريب فبداية الكلمة هي نهايته
                int bestEnd = -1, bestDist = 1000;
                for (int k = 1; k < gi.Length; k++)
                    if (gi[k] - gi[k - 1] > 9 && gi[k] >= at - 20 && gi[k] <= at + 18 && Math.Abs(gi[k] - at) < bestDist) { bestDist = Math.Abs(gi[k] - at); bestEnd = gi[k]; }
                if (bestEnd >= 0) at = bestEnd;
            }
            starts[i] = at * 10;
        }
        for (int i = 1; i < starts.Length; i++) if (starts[i] < starts[i - 1] + 40) starts[i] = starts[i - 1] + 40;
        res.Starts = starts;
        return res;
    }

    static void Main(string[] args)
    {
        Init();
        string ffmpeg = args[0], dir = args[1];
        bool selftest = args.Length > 4;
        var jobs = File.ReadAllLines(args[2], Encoding.UTF8).Where(l => l.Contains('\t')).Select(l => l.Split('\t')).ToArray();
        var output = new string[jobs.Length];
        int next = -1, finished = 0;
        var threads = Enumerable.Range(0, 4).Select(_ => new Thread(() =>
        {
            SynchronizationContext.SetSynchronizationContext(new Inline());
            using (var synth = new SpeechSynthesizer())
            using (var other = new SpeechSynthesizer())
            {
                synth.SelectVoice("Microsoft David Desktop");
                other.SelectVoice("Microsoft Zira Desktop"); other.Rate = -1;
                int i;
                while ((i = Interlocked.Increment(ref next)) < jobs.Length)
                {
                    string name = jobs[i][0], text = jobs[i][1];
                    try
                    {
                        if (selftest)
                        {
                            // اختبار الدقة: صوت آخر توقيته معروف يقوم مقام التسجيل
                            var truth = new List<int[]>();
                            var g = Speak(other, text, truth);
                            var res = Run(synth, text, g);
                            output[i] = name + "\t" + string.Join(",", res.Starts) + "\t" + string.Join(",", truth.Select(m => m[1]));
                        }
                        else
                        {
                            var res = Run(synth, text, Decode(ffmpeg, Path.Combine(dir, name + ".m4a")));
                            output[i] = string.Join("\t", name, text, res.Dur, res.Lead, res.Tail, res.FirstAmp, res.LastAmp, res.Voice, res.RefDur,
                                res.Cost.ToString("F3", CultureInfo.InvariantCulture), string.Join(",", res.Starts));
                        }
                    }
                    catch (Exception ex) { output[i] = name + "\tERROR\t" + ex.Message; }
                    var done = Interlocked.Increment(ref finished);
                    if (done % 1000 == 0) Console.WriteLine(done + "/" + jobs.Length);
                }
            }
        })).ToList();
        threads.ForEach(x => x.Start()); threads.ForEach(x => x.Join());
        File.WriteAllLines(args[3], output, new UTF8Encoding(false));
        Console.WriteLine("done " + jobs.Length);
    }
}
