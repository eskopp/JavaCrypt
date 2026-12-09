# Usage: scripts/package-windows.ps1 -Version <version> -Architecture <x64|arm64> [-Jar target/JavaCrypt.jar] [-Output dist]
# Builds a portable Windows package with jpackage: a native console launcher and its own Java runtime, in a zip file.
param(
    [Parameter(Mandatory)][string]$Version,
    [Parameter(Mandatory)][ValidateSet("x64", "arm64")][string]$Architecture,
    [string]$Jar = "target/JavaCrypt.jar",
    [string]$Output = "dist"
)
$ErrorActionPreference = "Stop"

$name = "JavaCrypt-$Version-windows-$Architecture"
$staging = Join-Path ([System.IO.Path]::GetTempPath()) "javacrypt-staging-$([guid]::NewGuid())"
$work = Join-Path ([System.IO.Path]::GetTempPath()) "javacrypt-package-$([guid]::NewGuid())"
New-Item -ItemType Directory -Path $staging, $work, $Output -Force | Out-Null
Copy-Item $Jar (Join-Path $staging "JavaCrypt.jar")

# jpackage takes numbers only as the app version, so a suffix such as -rc.1 is left out
$appVersion = ($Version -split "-")[0]

# jdeps shows that the jar needs java.base only. The default runtime has the whole JDK, which is much larger and has files such as ct.sym that a scanner may report
jpackage --type app-image --name JavaCrypt --input $staging --main-jar JavaCrypt.jar `
    --main-class javacrypt.JavaCryptMain --win-console --add-modules java.base --app-version $appVersion `
    --vendor "Erik Skopp" --description "File encryption with AES-256-GCM and RSA-3072" --dest $work
if ($LASTEXITCODE -ne 0) { throw "jpackage failed with exit code $LASTEXITCODE" }

Rename-Item (Join-Path $work "JavaCrypt") $name
$zip = Join-Path $Output "$name.zip"
if (Test-Path $zip) { Remove-Item $zip }
Compress-Archive -Path (Join-Path $work $name) -DestinationPath $zip
Remove-Item $staging, $work -Recurse -Force
Write-Output $zip
