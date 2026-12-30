# تحقق بالتعرّف الصوتي: هل المقطع ينطق نصه فقط، أم فيه "next item" زائدة؟
Add-Type -AssemblyName System.Speech
$root = Split-Path $PSScriptRoot
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$out = "$root\voice_work\audit\verify.tsv"
Set-Content $out "" -Encoding utf8
Get-Content "$root\voice_work\audit\check.tsv" -Encoding UTF8 | ForEach-Object {
  $n, $k, $flag, $others = $_ -split "`t"
  $f = "$root\voice_work\wav_backup\$n.wav"
  if (-not (Test-Path $f)) { $f = "$root\voice_work\new_wav\$n.wav" }
  $ch = New-Object System.Speech.Recognition.Choices
  foreach ($c in @($k, "$k next item", "next item $k", "$k next", "next item") + ($others -split '\|')) { $ch.Add($c) }
  $gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
  $rec.UnloadAllGrammars()
  $rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
  $rec.SetInputToWaveFile($f)
  $r = $rec.Recognize()
  $rec.SetInputToNull()
  Add-Content $out "$n`t$k`t$flag`t$($r.Confidence)`t$($r.Text)" -Encoding utf8
}
