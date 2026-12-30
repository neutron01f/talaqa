param($Jobs, $Out)
# Jobs: file<TAB>word|word|...   Out: file<TAB>top words with confidence. One grammar per line.
Add-Type -AssemblyName System.Speech
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0); $rec.MaxAlternates = 6
$w = New-Object IO.StreamWriter($Out, $false, (New-Object Text.UTF8Encoding($false)))
foreach ($l in [IO.File]::ReadAllLines($Jobs)) {
  $f, $c = $l -split "`t"
  $ch = New-Object System.Speech.Recognition.Choices; foreach ($x in $c -split '\|') { $ch.Add($x) }
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
  $rec.UnloadAllGrammars(); $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
  $rec.SetInputToWaveFile($f); $r = $null; try { $r = $rec.Recognize() } catch {}; $rec.SetInputToNull()
  $t = if ($r) { ($r.Alternates | Select-Object -First 5 | ForEach-Object { '{0}:{1:N2}' -f $_.Text, $_.Confidence }) -join ' ' } else { '-' }
  $w.WriteLine("$f`t$t")
}
$w.Close()
