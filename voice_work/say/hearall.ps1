param($Jobs, $Words, $Out, $Alt = 8)
# Every clip against ONE grammar that holds the whole vocabulary.
(Get-Process -Id $PID).PriorityClass = 'BelowNormal'
Add-Type -AssemblyName System.Speech
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0); $rec.MaxAlternates = [int]$Alt
$gb = New-Object System.Speech.Recognition.GrammarBuilder((New-Object System.Speech.Recognition.Choices(,[IO.File]::ReadAllLines($Words)))); $gb.Culture = $rec.RecognizerInfo.Culture
$t0 = Get-Date; $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb))); "load $([int]((Get-Date)-$t0).TotalSeconds)s"
$w = New-Object IO.StreamWriter($Out, $true, (New-Object Text.UTF8Encoding($false))); $w.AutoFlush = $true
$t0 = Get-Date; $n = 0
foreach ($f in [IO.File]::ReadAllLines($Jobs)) {
  $r = $null; try { $rec.SetInputToWaveFile($f); $r = $rec.Recognize() } catch {}; $rec.SetInputToNull(); $n++
  $t = if ($r) { ($r.Alternates | ForEach-Object { '{0}:{1:N2}' -f $_.Text, $_.Confidence }) -join ' ' } else { '-' }
  $w.WriteLine([IO.Path]::GetFileNameWithoutExtension($f) + "`t$t")
}
$w.Close(); "clips $n in $([int]((Get-Date)-$t0).TotalSeconds)s"
