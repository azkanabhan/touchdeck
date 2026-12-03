$ErrorActionPreference = "Stop"

Write-Host "1. Building runnable JAR..." -ForegroundColor Cyan
& .\mvnw.cmd package
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

$inputDir = "target\jpackage-input"
$distDir = "target\dist"
$appDir = Join-Path $distDir "TouchDeck"

if (Test-Path $inputDir) { Remove-Item $inputDir -Recurse -Force }
if (Test-Path $appDir) { Remove-Item $appDir -Recurse -Force }

New-Item -ItemType Directory -Path $inputDir -Force | Out-Null
New-Item -ItemType Directory -Path $distDir -Force | Out-Null

Copy-Item "target\touch-keymap-1.0.0.jar" -Destination $inputDir

Write-Host "2. Packaging TouchDeck.exe with jpackage..." -ForegroundColor Cyan
jpackage `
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
