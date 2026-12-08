param(
    [switch]$SkipForge,
    [switch]$SkipFabric,
    [switch]$SkipCoreTests
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

function Assert-InitializedDoc {
    param([string]$Path)
    if (-not (Test-Path $Path)) {
        throw "Missing required spec document: $Path"
    }
    $content = Get-Content -Path $Path -Raw
    if ($content -match '<!--\s*UNINITIALIZED\s*-->') {
        throw "$Path is still UNINITIALIZED."
    }
}

function Find-JdkHome {
    param([int]$MajorVersion)
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $roots = @(
        "C:\Program Files\Java",
        "C:\Program Files\Eclipse Adoptium",
        "C:\Program Files\Microsoft",
        "$env:USERPROFILE\.jdks",
        "$env:USERPROFILE\.gradle\jdks"
    )
    foreach ($r in $roots) {
        if (Test-Path $r) {
            Get-ChildItem -Path $r -Directory -ErrorAction SilentlyContinue | ForEach-Object {
                $candidates += $_.FullName
            }
        }
    }
    foreach ($dir in ($candidates | Select-Object -Unique)) {
        $javac = Join-Path $dir "bin\javac.exe"
        if (Test-Path $javac) {
            $prevPref = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            $verLine = (& cmd /c "`"$javac`" -version 2>&1" | Out-String).Trim()
            $ErrorActionPreference = $prevPref
            if ($MajorVersion -eq 8 -and $verLine -match '1\.8\.') { return $dir }
            if ($MajorVersion -ne 8 -and $verLine -match "javac\s+$MajorVersion(\.|$)") { return $dir }
        }
    }
    return $null
}

Write-Host "==> Checking SPEC.md and FEATURE_MAP.md..."
Assert-InitializedDoc (Join-Path $root "SPEC.md")
Assert-InitializedDoc (Join-Path $root "FEATURE_MAP.md")

$jdk8 = Find-JdkHome -MajorVersion 8
if (-not $jdk8) {
    throw "JDK 8 not found. Required for core-tests and Forge 1.8.9."
}

$jdk25 = Find-JdkHome -MajorVersion 25

if (-not $SkipCoreTests) {
    Write-Host "==> Running core-tests (JDK 8: $jdk8)..."
    $env:JAVA_HOME = $jdk8
    & .\gradlew.bat -b core-tests.gradle test --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "core-tests failed with exit code $LASTEXITCODE" }
}

if (-not $SkipForge) {
    Write-Host "==> Building & testing Forge 1.8.9 (JDK 8: $jdk8)..."
    $env:JAVA_HOME = $jdk8
    & .\gradlew.bat build --no-daemon --max-workers=2
    if ($LASTEXITCODE -ne 0) { throw "Forge 1.8.9 build failed with exit code $LASTEXITCODE" }
}

if (-not $SkipFabric) {
    if (-not $jdk25) {
        throw "JDK 25 not found. Required for Fabric 26.3 (fabric-loom 1.18.4 / Java 25)."
    }
    Write-Host "==> Building & testing Fabric 26.3 (JDK 25: $jdk25)..."
    $env:JAVA_HOME = $jdk25
    & .\fabric-26.3\gradlew.bat -p fabric-26.3 build --no-daemon --max-workers=2
    if ($LASTEXITCODE -ne 0) { throw "Fabric 26.3 build failed with exit code $LASTEXITCODE" }
}

Write-Host "==> verify.ps1 PASSED."
