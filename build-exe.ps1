$ErrorActionPreference = "Stop"

function Resolve-JPackage {
    $cmd = Get-Command "jpackage" -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME "bin\jpackage.exe"
        if (Test-Path $candidate) { return $candidate }
    }

    $prevEAP = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $props = & cmd /c "java -XshowSettings:properties -version 2>&1"
    $ErrorActionPreference = $prevEAP
    $javaHomeLine = $props | Select-String "java\.home\s*=\s*(.+)" | Select-Object -First 1
    if ($javaHomeLine) {
        $jdkHome = $javaHomeLine.Matches[0].Groups[1].Value.Trim()
        $candidate = Join-Path $jdkHome "bin\jpackage.exe"
        if (Test-Path $candidate) { return $candidate }
    }

    throw "jpackage.exe was not found. Make sure a full JDK 21 (not JRE-only) is installed or set JAVA_HOME."
}

Write-Host "1. Building runnable JAR..." -ForegroundColor Cyan
& .\mvnw.cmd package
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$jpackageExe = Resolve-JPackage
Write-Host "Using jpackage: $jpackageExe" -ForegroundColor DarkGray

$inputDir = "target\jpackage-input"
$distDir = "target\dist"
$appDir = Join-Path $distDir "TouchDeck"

if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
if (Test-Path $appDir) { Remove-Item $appDir -Recurse -Force }

New-Item -ItemType Directory -Path $inputDir -Force | Out-Null
New-Item -ItemType Directory -Path $distDir -Force | Out-Null

Copy-Item "target\touch-keymap-1.0.0.jar" -Destination $inputDir

Write-Host "2. Packaging TouchDeck.exe with jpackage..." -ForegroundColor Cyan
& $jpackageExe `
    --type app-image `
    --name TouchDeck `
    --app-version 1.0.0 `
    --input $inputDir `
    --main-jar touch-keymap-1.0.0.jar `
    --main-class com.touchkeymap.Launcher `
    --dest $distDir

if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Write-Host "Done! Launch: $appDir\TouchDeck.exe" -ForegroundColor Green
