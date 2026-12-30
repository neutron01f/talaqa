# Ends when no other session's build is running (two looks, 20 s apart). At most 110 minutes.
$n = 0
for ($i = 0; $i -lt 330; $i++) {
  $b = Get-CimInstance Win32_Process | Where-Object { $_.Name -match '^(cargo|rustc|link|dart|gen_snapshot|cl|MSBuild)\.exe$' -or ($_.Name -eq 'java.exe' -and $_.CommandLine -match 'GradleMain|GradleWrapperMain|GradleWorkerMain') }
  if ($b) { $n = 0 } else { $n++; if ($n -ge 2) { "slot free $(Get-Date -Format HH:mm:ss)"; exit } }
  Start-Sleep 20
}
"still busy"
