param([long]$OwnerId = 0, [switch]$Build)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\scripts\Java-Tools.ps1"
$javaExecutable = Find-Java
Push-Location $PSScriptRoot
try {
    if (!(Test-Path -LiteralPath '.\bot.local.properties') -and !$env:BOT_TOKEN) {
        throw 'Avval Initialize-Bot.ps1 orqali tokenni kiriting.'
    }
    if ($Build -or !(Test-Path -LiteralPath '.\target\korrupsiya-bot-1.0.0.jar')) { & '.\Build-Bot.ps1' }
    $javaArguments = @('-Dfile.encoding=UTF-8', '-jar', '.\target\korrupsiya-bot-1.0.0.jar', '--bot.polling-enabled=true')
    if ($OwnerId -gt 0) { $javaArguments += "--bot.owner-id=$OwnerId" }
    Write-Host 'Bot ishga tushmoqda. Toxtatish: Ctrl+C. Shu kompyuter yoqilgan va internetga ulangan bolishi kerak.'
    & $javaExecutable @javaArguments
    if ($LASTEXITCODE -ne 0) { throw 'Bot ishga tushmadi. Token va ulanishni tekshiring.' }
} finally { Pop-Location }
