# تشغيل Gradle مع مخزن ومؤقّتات على القرص F:  .\tools\gradle.ps1 assembleRelease
param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Tasks)
$ErrorActionPreference = 'Stop'
$env:JAVA_HOME = 'F:\tools\jdk-17\jdk-17.0.12+7'
$env:GRADLE_USER_HOME = 'F:\tools\gradle-home'
New-Item -ItemType Directory -Force F:\tools\tmp, F:\tools\robolectric-home | Out-Null
$env:TMP = 'F:\tools\tmp'; $env:TEMP = 'F:\tools\tmp'
$gradle = 'C:\Users\Neutron\.gradle\wrapper\dists\gradle-8.3-all\6en3ugtfdg5xnpx44z4qbwgas\gradle-8.3\bin\gradle.bat'
$root = Split-Path -Parent $PSScriptRoot
$log = Join-Path $root 'build_last.log'
# Start-Process يمنع انتظار خيط الخدمة (daemon) الذي يبقي المخرجات مفتوحة
$p = Start-Process cmd -ArgumentList '/c', ('""{0}" -p "{1}" {2} --console=plain > "{3}" 2>&1"' -f $gradle, $root, ($Tasks -join ' '), $log) -PassThru -WindowStyle Hidden
$p.Handle | Out-Null
if (-not $p.WaitForExit(3000000)) { "TIMEOUT (see $log)"; exit 2 }
Select-String -Path $log -Pattern '^e:|error:|FAILED|What went wrong|Caused by|BUILD |Tests? .*failed|^\s+at com\.iqadam' | Select-Object -First 60 | ForEach-Object { $_.Line }
"exit=$($p.ExitCode)"
exit $p.ExitCode
