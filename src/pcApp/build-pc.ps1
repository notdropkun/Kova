$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$project = Join-Path $PSScriptRoot 'OrbitPC\OrbitPC.csproj'
$out = Join-Path $PSScriptRoot 'dist'
if (-not (Get-Command dotnet -ErrorAction SilentlyContinue)) {
    throw 'The .NET 8 SDK is required. Install it with: winget install --id Microsoft.DotNet.SDK.8 --exact'
}
dotnet publish $project -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -o $out
if ($LASTEXITCODE -ne 0) { throw 'Publish failed.' }
$exe = Join-Path $out 'Kova.exe'
if (-not (Test-Path $exe)) { throw "Kova.exe was not produced at $exe" }
Remove-Item (Join-Path $out 'Kova.pdb') -ErrorAction SilentlyContinue

$assetsDir = Join-Path $PSScriptRoot 'KovaInstaller\Assets'
New-Item -ItemType Directory -Force -Path $assetsDir | Out-Null
$gzPath = Join-Path $assetsDir 'Kova.exe.gz'
$inFs = [System.IO.File]::OpenRead($exe)
$outFs = [System.IO.File]::Create($gzPath)
$gzip = New-Object System.IO.Compression.GZipStream($outFs, [System.IO.Compression.CompressionLevel]::Optimal)
$inFs.CopyTo($gzip)
$gzip.Dispose(); $outFs.Dispose(); $inFs.Dispose()

$installerProj = Join-Path $PSScriptRoot 'KovaInstaller\KovaInstaller.csproj'
$installerOut = Join-Path $PSScriptRoot 'dist-installer'
if (Test-Path $installerProj) {
    dotnet publish $installerProj -c Release -r win-x64 --self-contained -o $installerOut
    if ($LASTEXITCODE -ne 0) { throw 'Installer publish failed.' }
    Get-ChildItem $installerOut -Filter '*.pdb' -ErrorAction SilentlyContinue | Remove-Item -Force
}

$repoRoot = Split-Path $root -Parent
$releasesDir = Join-Path $repoRoot 'releases'
if (Test-Path $releasesDir) {
    Copy-Item $exe (Join-Path $releasesDir 'Kova.exe') -Force
}
$binWin = Join-Path $repoRoot 'binaries\windows\Kova.exe'
if (Test-Path (Split-Path $binWin -Parent)) {
    Copy-Item $exe $binWin -Force
}
$setupSrc = Join-Path $installerOut 'Kova-Setup-1.0.exe'
$setupDst = Join-Path $repoRoot 'installer\Kova-Setup-1.0.exe'
if ((Test-Path $setupSrc) -and (Test-Path (Split-Path $setupDst -Parent))) {
    Copy-Item $setupSrc $setupDst -Force
}
if ((Test-Path $setupSrc) -and (Test-Path (Split-Path $binWin -Parent))) {
    Copy-Item $setupSrc (Join-Path $repoRoot 'binaries\windows\Kova-Setup-1.0.exe') -Force
}

$installedExe = Join-Path $env:LOCALAPPDATA 'Programs\Kova\Kova.exe'
$installedDir = Split-Path $installedExe -Parent
if (Test-Path $installedDir) {
    Copy-Item $exe $installedExe -Force
}

Write-Host "Built $exe" -ForegroundColor Green
