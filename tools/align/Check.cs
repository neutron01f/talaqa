// فحص محتوى كل تسجيل: يقطّعه عند السكتات ويسأل متعرّف ويندوز عن كل كتلة:
// هل هي نص المقطع، أم "next item"، أم نص مقطع مجاور؟
// Check.exe <ffmpeg> <voiceDir> <jobs.tsv: n\tkey\tneighbor|neighbor...> <out.tsv>
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Speech.AudioFormat;
using System.Speech.Recognition;
using System.Text;
using System.Threading;

static class Check
{
    static byte[] Decode(string ffmpeg, string path)
    {
        var p = new Process();
        p.StartInfo = new ProcessStartInfo(ffmpeg, "-v error -i \"" + path + "\" -f s16le -ac 1 -ar 16000 -") { UseShellExecute = false, RedirectStandardOutput = true, CreateNoWindow = true };
        p.Start();
        var ms = new MemoryStream(); p.StandardOutput.BaseStream.CopyTo(ms); p.WaitForExit();
        return ms.ToArray();
    }

    /** الكتل المنطوقة (بالأجزاء من مئة من الثانية)، يفصلها سكوت 250ms فأكثر. */
    static List<int[]> Blocks(byte[] pcm)
    {
        var a = new short[pcm.Length / 2]; Buffer.BlockCopy(pcm, 0, a, 0, a.Length * 2);
        int n = a.Length / 160; var e = new double[n];
        for (int i = 0; i < n; i++) { double s = 0; for (int k = 0; k < 160; k++) { double v = a[i * 160 + k]; s += v * v; } e[i] = Math.Sqrt(s / 160); }
        var sorted = (double[])e.Clone(); Array.Sort(sorted);
        double th = n == 0 ? 80 : Math.Max(80, sorted[(int)(n * 0.95)] * 0.04);
        var res = new List<int[]>(); int start = -1, last = -1;
        for (int i = 0; i < n; i++)
        {
            if (e[i] < th) continue;
            if (start < 0) start = i; else if (i - last > 25) { res.Add(new[] { start, last + 1 }); start = i; }
            last = i;
        }
        if (start >= 0) res.Add(new[] { start, last + 1 });
        return res.Where(b => b[1] - b[0] >= 8).ToList();
    }

    static string Hear(SpeechRecognitionEngine rec, byte[] pcm, int from, int to)
    {
        int a = Math.Max(0, from * 320 - 3200), b = Math.Min(pcm.Length, to * 320 + 3200);
        var ms = new MemoryStream();
        ms.Write(new byte[6400], 0, 6400); ms.Write(pcm, a, b - a); ms.Write(new byte[16000], 0, 16000);
        ms.Position = 0;
        rec.SetInputToAudioStream(ms, new SpeechAudioFormatInfo(16000, AudioBitsPerSample.Sixteen, AudioChannel.Mono));
        RecognitionResult r = null; try { r = rec.Recognize(); } catch { }
        rec.SetInputToNull();
        return r == null ? "-:0" : r.Text + ":" + r.Confidence.ToString("F2", CultureInfo.InvariantCulture);
    }

    static void Main(string[] args)
    {
        string ffmpeg = args[0], dir = args[1];
        var jobs = File.ReadAllLines(args[2], Encoding.UTF8).Where(l => l.Contains('\t')).Select(l => l.Split('\t')).ToArray();
        var output = new string[jobs.Length];
        int next = -1, finished = 0;
        var threads = Enumerable.Range(0, 4).Select(_ => new Thread(() =>
        {
            using (var rec = new SpeechRecognitionEngine())
            {
                rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0);
                int i;
                while ((i = Interlocked.Increment(ref next)) < jobs.Length)
                {
                    string name = jobs[i][0], key = jobs[i][1];
                    try
                    {
                        var choices = new Choices(); var seen = new HashSet<string>();
                        foreach (var c in new[] { key, "next item" }.Concat(jobs[i].Length > 2 ? jobs[i][2].Split('|') : new string[0]))
                            if (c.Length > 0 && seen.Add(c)) choices.Add(c);
                        var gb = new GrammarBuilder(choices); gb.Culture = rec.RecognizerInfo.Culture;
                        rec.UnloadAllGrammars(); rec.LoadGrammar(new Grammar(gb));
                        var pcm = Decode(ffmpeg, Path.Combine(dir, name + ".m4a"));
                        // عمود رابع اختياري "من-إلى,من-إلى": التعرّف على هذه المقاطع نفسها بدل الكتل
                        var blocks = jobs[i].Length > 3
                            ? jobs[i][3].Split(',').Select(x => x.Split('-').Select(int.Parse).ToArray()).ToList()
                            : Blocks(pcm);
                        var parts = blocks.Select(b => b[0] + "-" + b[1] + ":" + Hear(rec, pcm, b[0], b[1])).ToList();
                        var whole = blocks.Count > 1 ? Hear(rec, pcm, blocks[0][0], blocks[blocks.Count - 1][1]) : "";
                        output[i] = name + "\t" + key + "\t" + string.Join(";", parts) + "\t" + whole;
                    }
                    catch (Exception ex) { output[i] = name + "\t" + key + "\tERROR " + ex.Message; }
                    var done = Interlocked.Increment(ref finished);
                    if (done % 500 == 0) Console.WriteLine(done + "/" + jobs.Length);
                }
            }
        })).ToList();
        threads.ForEach(x => x.Start()); threads.ForEach(x => x.Join());
        File.WriteAllLines(args[3], output, new UTF8Encoding(false));
        Console.WriteLine("done " + jobs.Length);
    }
}
