param(
    [string]$Adb = 'C:\Users\user\AppData\Local\Android\Sdk\platform-tools\adb.exe',
    [string]$Serial = '1207025489102239'
)
$ErrorActionPreference = 'Stop'
$directory = Join-Path $PSScriptRoot '../../tmp/moo-on-launch'
New-Item -ItemType Directory -Path $directory -Force | Out-Null
& $Adb -s $Serial shell am force-stop com.example.myexpenseapp
& $Adb -s $Serial shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.example.myexpenseapp/.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'Could not launch Moo On.' }
foreach ($index in 0..2) {
    if ($index -gt 0) { Start-Sleep -Milliseconds 250 }
    & $Adb -s $Serial shell screencap -p "/sdcard/moo-on-launch-$index.png"
    if ($LASTEXITCODE -ne 0) { throw 'Could not capture the launch frame.' }
}
foreach ($index in 0..2) {
    & $Adb -s $Serial pull "/sdcard/moo-on-launch-$index.png" (Join-Path $directory "launch-$index.png")
    if ($LASTEXITCODE -ne 0) { throw 'Could not copy the launch frame.' }
    & $Adb -s $Serial shell rm "/sdcard/moo-on-launch-$index.png"
}
Write-Output $directory
