param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
if (!$SkipBuild) { & "$PSScriptRoot\Build-Bot.ps1" }
$packageDir = Join-Path $PSScriptRoot 'dist\docker'
New-Item -ItemType Directory -Path $packageDir -Force | Out-Null
$files = [ordered]@{
    'Dockerfile' = (Join-Path $PSScriptRoot 'Dockerfile')
    'compose.yaml' = (Join-Path $PSScriptRoot 'compose.yaml')
    '.dockerignore' = (Join-Path $PSScriptRoot '.dockerignore')
    'deploy/server.env.example' = (Join-Path $PSScriptRoot 'deploy\server.env.example')
    'DOCKER-README.md' = (Join-Path $PSScriptRoot 'deploy\DOCKER-README.md')
    'pom.xml' = (Join-Path $PSScriptRoot 'pom.xml')
}
# The Docker build compiles the same source inputs as a Git checkout, without a local target directory.
foreach ($sourceFile in Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src\main') -Recurse -File) {
    $relativeName = $sourceFile.FullName.Substring($PSScriptRoot.Length + 1).Replace('\','/')
    $files[$relativeName] = $sourceFile.FullName
}
$checksums = @()
foreach ($entry in $files.GetEnumerator()) {
    $destination = Join-Path $packageDir $entry.Key
    New-Item -ItemType Directory -Path (Split-Path $destination -Parent) -Force | Out-Null
    Copy-Item -LiteralPath $entry.Value -Destination $destination -Force
    $checksums += (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash.ToLowerInvariant() + '  ' + $entry.Key
}
$checksumPath = Join-Path $packageDir 'SHA256SUMS'
[IO.File]::WriteAllText($checksumPath, ($checksums -join "`n") + "`n", [Text.Encoding]::ASCII)
$files['SHA256SUMS'] = $checksumPath
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zipPath = Join-Path $PSScriptRoot 'dist\korrupsiya-bot-docker.zip'
$stream = [IO.File]::Open($zipPath, [IO.FileMode]::Create)
$archive = New-Object IO.Compression.ZipArchive($stream, [IO.Compression.ZipArchiveMode]::Create)
try {
    # Fixed allowlist: even a server.env added to dist/docker later is never packaged.
    foreach ($entryName in $files.Keys) {
        $path = Join-Path $packageDir $entryName
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $path, $entryName, [IO.Compression.CompressionLevel]::Optimal) | Out-Null
    }
} finally {
    $archive.Dispose()
    $stream.Dispose()
}
Get-Item -LiteralPath $zipPath | Select-Object FullName,Length
