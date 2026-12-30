param($Wav,$Text)
Add-Type -AssemblyName System.Speech
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$ch = New-Object System.Speech.Recognition.Choices
foreach ($l in (Get-Content $Text -Encoding UTF8 | ForEach-Object { ($_ -replace "[^A-Za-z' ]", ' ' -replace '\s+', ' ').Trim() } | Where-Object { $_ } | Select-Object -Unique)) { $ch.Add($l) }
$gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
$rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
$rec.SetInputToWaveFile($Wav)
while ($true) { try { $r = $rec.Recognize() } catch { break }; if (-not $r) { break }
  if ($r.Text -ne 'Next item') { "{0:n0}:{1:n1}:{2}" -f $r.Audio.AudioPosition.TotalSeconds, $r.Confidence, $r.Text } }
