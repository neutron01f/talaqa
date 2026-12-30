# يفحص كل مقطع: كم مرة يُسمع "next item" داخله، وهل يُسمع نصه
Add-Type -AssemblyName System.Speech
$root = Split-Path $PSScriptRoot
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$w = New-Object IO.StreamWriter("$root\voice_work\audit\leak_all.tsv", $false, [Text.Encoding]::UTF8)
foreach ($line in Get-Content "$root\voice_work\audit\all.tsv" -Encoding UTF8) {
  $n,$k = $line -split "`t"
  $f = @("wav_backup","new_wav","new_wav2") | ForEach-Object { "$root\voice_work\$_\$n.wav" } | Where-Object { Test-Path $_ } | Select-Object -First 1
  $ch = New-Object System.Speech.Recognition.Choices
  $ch.Add($k); $ch.Add("next item")
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
  $rec.UnloadAllGrammars(); $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
  $rec.SetInputToWaveFile($f)
  $all = @(); for ($i=0;$i -lt 6;$i++) { $r=$null; try { $r = $rec.Recognize() } catch {}; if (-not $r) { break }; $all += ('{0}@{1:N2}@{2:N2}@{3:N2}' -f $r.Text,$r.Audio.AudioPosition.TotalSeconds,$r.Audio.Duration.TotalSeconds,$r.Confidence) }
  $rec.SetInputToNull()
  $w.WriteLine("$n`t$k`t$($all -join '|')"); $w.Flush()
}
$w.Close()
