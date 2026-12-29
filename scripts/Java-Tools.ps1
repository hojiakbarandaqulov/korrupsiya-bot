$ErrorActionPreference = 'Stop'
function Find-Java {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME 'bin\java.exe' }
    $candidates += @(Get-ChildItem -Path 'C:\Program Files\Java\jdk-21*\bin\java.exe' -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    $candidates += @(Get-ChildItem -Path "$env:USERPROFILE\.jdks\*21*\bin\java.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate) {
            $previousPreference = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            $javaVersion = & $candidate -XshowSettings:properties -version 2>&1 | Out-String
            $ErrorActionPreference = $previousPreference
            if ($javaVersion -match 'java.specification.version\s*=\s*(\d+)' -and [int]$Matches[1] -ge 21) {
                $env:JAVA_HOME = Split-Path (Split-Path $candidate -Parent) -Parent
                $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
                return $candidate
            }
        }
    }
    throw 'Java 21 JDK topilmadi. JAVA_HOME ni JDK 21 papkasiga belgilang.'
}
function Find-Maven {
    $ideaMaven = Get-ChildItem -Path 'C:\Program Files\JetBrains\IntelliJ IDEA *\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' -ErrorAction SilentlyContinue | Select-Object -Last 1
    if ($ideaMaven) { return $ideaMaven.FullName }
    $cached = Get-ChildItem -Path "$env:USERPROFILE\.m2\wrapper\dists" -Filter mvn.cmd -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($cached) { return $cached.FullName }
    $mavenCommand = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if ($mavenCommand) { return $mavenCommand.Source }
    return Join-Path $PSScriptRoot '..\mvnw.cmd'
}
