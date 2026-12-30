# ماذا في كل كتلة: نصّها أم "next item"، مع إملاء حر للمقارنة
param($List, $Out)
Add-Type -AssemblyName System.Speech
$dir = $PSScriptRoot
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$res = New-Object Collections.Generic.List[string]
function Hear($g, $file) {
  $rec.UnloadAllGrammars(); $rec.LoadGrammar($g); $rec.SetInputToWaveFile($file)
  $r = $null; try { $r = $rec.Recognize() } catch {}
  $rec.SetInputToNull()
  if ($r) { '{0}@{1:N2}' -f $r.Text, $r.Confidence } else { '-' }
}
$dict = New-Object System.Speech.Recognition.DictationGrammar
foreach ($line in Get-Content $List -Encoding UTF8) {
  $n,$k,$x,$y = $line -split "`t"
  $ch = New-Object System.Speech.Recognition.Choices
  $ch.Add($k); $ch.Add("next item")
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
  $a = Hear (New-Object System.Speech.Recognition.Grammar($gb)) "$dir\blk\$n.wav"
  $b = Hear $dict "$dir\blk\$n.wav"
  $res.Add("$n`t$k`t$x`t$y`t$a`t$b")
}
[IO.File]::WriteAllLines($Out, $res)
"heard $($res.Count)"
