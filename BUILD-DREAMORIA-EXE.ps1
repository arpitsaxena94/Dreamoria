$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$DesktopDir = Join-Path $ProjectRoot "dreamoria-desktop-package"
$ResourcesDir = Join-Path $DesktopDir "resources"
$BackendDir = Join-Path $ResourcesDir "backend"
$RuntimeDir = Join-Path $ResourcesDir "runtime"

Write-Host "=== DREAMORIA WINDOWS INSTALLER BUILD ===" -ForegroundColor Cyan

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven was not found in PATH. Install Maven 3.8+ and reopen PowerShell."
}

$JavaHome = $env:JAVA_HOME
if (-not $JavaHome -or -not (Test-Path (Join-Path $JavaHome "bin\jlink.exe"))) {
    $Javac = Get-Command javac -ErrorAction SilentlyContinue
    if ($Javac) { $JavaHome = Split-Path (Split-Path $Javac.Source -Parent) -Parent }
}
$JLink = if ($JavaHome) { Join-Path $JavaHome "bin\jlink.exe" } else { $null }
if (-not $JLink -or -not (Test-Path $JLink)) {
    throw "Java 17 JDK with jlink.exe was not found. Set JAVA_HOME to your JDK 17 folder."
}

Write-Host "[1/5] Building Spring Boot backend..." -ForegroundColor Yellow
Push-Location $ProjectRoot
try {
    & mvn clean package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed." }
} finally {
    Pop-Location
}

$Jar = Join-Path $ProjectRoot "target\dreamoria-1.0.0.jar"
if (-not (Test-Path $Jar)) {
    $Jar = Get-ChildItem (Join-Path $ProjectRoot "target") -Filter "*.jar" |
        Where-Object { $_.Name -notlike "*.original" } |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $Jar -or -not (Test-Path $Jar)) { throw "Spring Boot executable JAR was not created." }

Write-Host "[2/5] Preparing bundled backend..." -ForegroundColor Yellow
New-Item -ItemType Directory -Force -Path $BackendDir | Out-Null
Copy-Item $Jar (Join-Path $BackendDir "dreamoria.jar") -Force

Write-Host "[3/5] Creating compact Java runtime..." -ForegroundColor Yellow
if (Test-Path $RuntimeDir) { Remove-Item $RuntimeDir -Recurse -Force }
& $JLink --add-modules ALL-MODULE-PATH --strip-debug --no-man-pages --no-header-files --compress=2 --output $RuntimeDir
if ($LASTEXITCODE -ne 0 -or -not (Test-Path (Join-Path $RuntimeDir "bin\java.exe"))) {
    throw "Bundled Java runtime creation failed."
}

Write-Host "[4/5] Installing desktop build dependencies..." -ForegroundColor Yellow
Push-Location $DesktopDir
try {
    npm install
    if ($LASTEXITCODE -ne 0) { throw "npm install failed." }

    Write-Host "[5/5] Creating Windows installer..." -ForegroundColor Yellow
    npm run dist:win
    if ($LASTEXITCODE -ne 0) { throw "Electron installer build failed." }
} finally {
    Pop-Location
}

Write-Host ""
Write-Host "BUILD COMPLETE" -ForegroundColor Green
Write-Host "Installer folder: $DesktopDir\release"
Write-Host "Install Dreamoria using the generated Setup.exe."
Write-Host "NOTE: MySQL 8 must be installed and running separately. Create database 'dreamoria' before first launch."
