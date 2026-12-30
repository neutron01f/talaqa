# أي المقاطع ما زال فيها "next item"، وأين (بالثواني)
Add-Type -AssemblyName System.Speech
$dir = $PSScriptRoot
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$out = New-Object Collections.Generic.List[string]
foreach ($line in Get-Content "$dir\leak_jobs.tsv" -Encoding UTF8) {
  $n,$k = $line -split "`t"
  $ch = New-Object System.Speech.Recognition.Choices
  $ch.Add($k); $ch.Add("next item")
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
  $rec.UnloadAllGrammars(); $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
  $rec.SetInputToWaveFile("$dir\leak\$n.wav")
  $all = @(); for ($i=0;$i -lt 6;$i++) { $r=$null; try { $r = $rec.Recognize() } catch {}; if (-not $r) { break }; $all += ('{0}@{1:N2}@{2:N2}@{3:N2}' -f $r.Text,$r.Audio.AudioPosition.TotalSeconds,$r.Audio.Duration.TotalSeconds,$r.Confidence) }
  $rec.SetInputToNull()
  $out.Add("$n`t$k`t$($all -join '|')")
}
[IO.File]::WriteAllLines("$dir\leak_now.tsv", $out)
"checked $($out.Count)"
