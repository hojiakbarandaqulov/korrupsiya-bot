param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
if (!$SkipBuild) { & "$PSScriptRoot\Build-Bot.ps1" }
$sourceJar = Join-Path $PSScriptRoot 'target\korrupsiya-bot-1.0.0.jar'
if (!(Test-Path -LiteralPath $sourceJar)) { throw 'JAR topilmadi. Avval Build-Bot.ps1 ni bajaring.' }
$distDir = Join-Path $PSScriptRoot 'dist'
$serverDir = Join-Path $distDir 'server'
New-Item -ItemType Directory -Path $serverDir -Force | Out-Null
$standaloneJar = Join-Path $distDir 'korrupsiya-bot.jar'
$serverJar = Join-Path $serverDir 'korrupsiya-bot.jar'
Copy-Item -LiteralPath $sourceJar -Destination $standaloneJar -Force
Copy-Item -LiteralPath $sourceJar -Destination $serverJar -Force
$packageFiles = @($serverJar)
foreach ($fileName in @('run.sh', 'server.env.example', 'korrupsiya-bot.service', 'SERVER-README.md')) {
    $targetFile = Join-Path $serverDir $fileName
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "deploy\$fileName") -Destination $targetFile -Force
    $packageFiles += $targetFile
}
$checksumFile = Join-Path $serverDir 'SHA256SUMS'
$checksumLines = @($packageFiles | ForEach-Object { ((Get-FileHash -LiteralPath $_ -Algorithm SHA256).Hash.ToLowerInvariant()) + '  ' + (Split-Path $_ -Leaf) })
[IO.File]::WriteAllText($checksumFile, ($checksumLines -join "`n") + "`n", [Text.Encoding]::ASCII)
$packageFiles += $checksumFile
$zipPath = Join-Path $distDir 'korrupsiya-bot-server.zip'
# Explicit allowlist: local tokens, database and logs never enter the release archive.
Compress-Archive -LiteralPath $packageFiles -DestinationPath $zipPath -Force
Get-Item -LiteralPath $standaloneJar,$zipPath | Select-Object FullName,Length
