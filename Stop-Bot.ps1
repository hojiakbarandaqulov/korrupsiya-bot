$ErrorActionPreference = 'Stop'
$jarPath = Join-Path $PSScriptRoot 'target\korrupsiya-bot-1.0.0.jar'
$botProcesses = @(Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object {
    $_.CommandLine -and $_.CommandLine.Contains($jarPath)
})
if ($botProcesses.Count -eq 0) { Write-Host 'Bu loyiha uchun fon bot jarayoni topilmadi.'; return }
foreach ($botProcess in $botProcesses) {
    Stop-Process -Id $botProcess.ProcessId
    Write-Host "Bot toxtatildi. PID: $($botProcess.ProcessId)"
}
