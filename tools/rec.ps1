param($Work, $Text, $Name)
# يتعرف على كل مقطع مرشح من ملف صوتي، بقواعد مقصورة على أسطر ذلك الملف
Add-Type -AssemblyName System.Speech
$lines = @(Get-Content $Text -Encoding UTF8 | Where-Object { $_ })
$rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
$ch = New-Object System.Speech.Recognition.Choices
foreach ($l in ($lines | ForEach-Object { ($_ -replace "[^A-Za-z' ]", ' ' -replace '\s+', ' ').Trim() } | Where-Object { $_ } | Select-Object -Unique)) { $ch.Add($l) }
$gb = New-Object System.Speech.Recognition.GrammarBuilder($ch); $gb.Culture = $rec.RecognizerInfo.Culture
$rec.LoadGrammar((New-Object System.Speech.Recognition.Grammar($gb)))
$rec.UpdateRecognizerSetting("CFGConfidenceRejectionThreshold", 0)
Get-Content "$Work\$Name.tsv" | ForEach-Object {
  $p, $j = $_ -split "`t"
  $rec.SetInputToWaveFile("$Work\$Name`_$p`_$j.wav")
  $r = $rec.Recognize()
  if ($r) { "$p`t$j`t$($r.Confidence)`t$($r.Text)" }
} | Out-File "$Work\$Name.rec" -Encoding utf8
