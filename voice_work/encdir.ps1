param($Dir,$OutDir,[int]$Part,[int]$Parts)
$null = [Windows.Media.Transcoding.MediaTranscoder, Windows.Media.Transcoding, ContentType=WindowsRuntime]
$null = [Windows.Storage.StorageFile, Windows.Storage, ContentType=WindowsRuntime]
$null = [Windows.Media.MediaProperties.MediaEncodingProfile, Windows.Media.MediaProperties, ContentType=WindowsRuntime]
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | ? { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $t.Wait(); $t.Result }
$files = @(Get-ChildItem $Dir -Filter *.wav | Sort-Object Name)
$folder = Await ([Windows.Storage.StorageFolder]::GetFolderFromPathAsync($OutDir)) ([Windows.Storage.StorageFolder])
$m = ([System.WindowsRuntimeSystemExtensions].GetMethods() | ? { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncActionWithProgress`1' })[0].MakeGenericMethod([double])
$tc = New-Object Windows.Media.Transcoding.MediaTranscoder
$n = 0
for ($i = $Part; $i -lt $files.Count; $i += $Parts) {
  $f = $files[$i]; $out = Join-Path $OutDir ($f.BaseName + '.m4a')
  if ((Test-Path $out) -and ((Get-Item $out).Length -gt 2000)) { continue }
  $src = Await ([Windows.Storage.StorageFile]::GetFileFromPathAsync($f.FullName)) ([Windows.Storage.StorageFile])
  $dst = Await ($folder.CreateFileAsync(($f.BaseName + '.m4a'), [Windows.Storage.CreationCollisionOption]::ReplaceExisting)) ([Windows.Storage.StorageFile])
  $profile = [Windows.Media.MediaProperties.MediaEncodingProfile]::CreateM4a([Windows.Media.MediaProperties.AudioEncodingQuality]::Low)
  $profile.Audio.ChannelCount = 1; $profile.Audio.SampleRate = 24000
  $prep = Await ($tc.PrepareFileTranscodeAsync($src, $dst, $profile)) ([Windows.Media.Transcoding.PrepareTranscodeResult])
  if ($prep.CanTranscode) { $m.Invoke($null, @($prep.TranscodeAsync())).Wait(); if ((Get-Item $out).Length -gt 2000) { $n++ } else { "short: $($f.Name)" } } else { "cannot: $($f.Name)" }
}
"done $n"
