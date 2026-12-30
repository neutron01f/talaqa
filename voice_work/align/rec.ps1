# توقيت الكلمات من متعرّف ويندوز، للمقارنة مع المحاذاة
Add-Type -AssemblyName System.Speech
$dir = $PSScriptRoot
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$out = New-Object Collections.Generic.List[string]
foreach ($line in Get-Content "$dir\jobs_test.tsv" -Encoding UTF8) {
  $n,$k = $line -split "`t"
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($k); $gb.Culture = $rec.RecognizerInfo.Culture
  $rec.UnloadAllGrammars(); $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
  $rec.SetInputToWaveFile("$dir\rec\$n.wav")
  $r = $null; try { $r = $rec.Recognize() } catch {}
  if ($r) {
    $ms = foreach ($w in $r.Words) { [int]$r.GetAudioForWordRange($w,$w).AudioPosition.TotalMilliseconds }
    $out.Add("$n`t$($ms -join ',')`t$($r.Confidence)`t$([int]$r.Audio.AudioPosition.TotalMilliseconds)")
  }
  $rec.SetInputToNull()
}
[IO.File]::WriteAllLines("$dir\rec.tsv", $out)
"recognized $($out.Count)"
