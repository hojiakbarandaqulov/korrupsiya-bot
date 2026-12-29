param([switch]$SkipTests, [switch]$Offline)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\scripts\Java-Tools.ps1"
$javaExecutable = Find-Java
$mavenExecutable = Find-Maven
Push-Location $PSScriptRoot
try {
    $mavenArguments = @('-B', '-Dmaven.repo.local=D:\.m2-korrupsiya')
    if ($Offline) { $mavenArguments += '-o' }
    if ($SkipTests) { $mavenArguments += '-DskipTests' }
    $mavenArguments += 'package'
    & $mavenExecutable @mavenArguments
    if ($LASTEXITCODE -ne 0) { throw 'Build/test muvaffaqiyatsiz. Yuqoridagi xatoni tekshiring.' }
} finally { Pop-Location }
