param($Wav,$Sec)
Add-Type -AssemblyName System.Speech
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
$rec.SetInputToWaveFile($Wav)
while ($true) { try { $r = $rec.Recognize() } catch { break }; if (-not $r -or $r.Audio.AudioPosition.TotalSeconds -gt $Sec) { break }; "{0:n0}s {1}" -f $r.Audio.AudioPosition.TotalSeconds, $r.Text }
