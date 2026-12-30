param($List,$Out)
Add-Type -AssemblyName System.Speech
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$rec.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
$rec.EndSilenceTimeout=[TimeSpan]::FromMilliseconds(500); $L=@()
foreach ($w in Get-Content $List) { $t=@(); try { $rec.SetInputToWaveFile($w); while ($true) { $r=$rec.Recognize(); if (-not $r) { break }; $t+=$r.Text } } catch {}; $rec.SetInputToNull(); $L+="$w`t$($t -join ' ')" }
[IO.File]::WriteAllLines($Out,$L)
