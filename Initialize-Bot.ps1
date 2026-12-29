param([long]$OwnerId = 0)
$ErrorActionPreference = 'Stop'
if ($OwnerId -lt 0) { throw 'OwnerId musbat raqam bolishi kerak.' }
$secretToken = Read-Host 'BotFather tokenini kiriting (ekranda korinmaydi)' -AsSecureString
$bstrPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secretToken)
try {
    $tokenValue = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstrPointer)
    if ($tokenValue -notmatch '^\d+:[A-Za-z0-9_-]+$') { throw 'Token formati notogri.' }
    $configPath = Join-Path $PSScriptRoot 'bot.local.properties'
    $content = "bot.token=$tokenValue`nbot.owner-id=$OwnerId`nbot.polling-enabled=true`nbot.require-contact=true`n"
    [IO.File]::WriteAllText($configPath, $content, (New-Object Text.UTF8Encoding $false))
    Write-Host 'Lokal sozlama saqlandi. Bot tokeni Gitga qoshilmaydi.'
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstrPointer)
    $tokenValue = $null
}
