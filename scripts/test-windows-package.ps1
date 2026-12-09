# Usage: scripts/test-windows-package.ps1 -Zip <package.zip> -Version <version>
# Unpacks the package and checks the launcher and the encryption, with no Java on the path.
param(
    [Parameter(Mandatory)][string]$Zip,
    [Parameter(Mandatory)][string]$Version
)
$ErrorActionPreference = "Stop"

function Assert-That($condition, $message) {
    if (-not $condition) { throw "FAILED: $message" }
    Write-Output "ok   $message"
}

$work = Join-Path ([System.IO.Path]::GetTempPath()) "javacrypt-test-$([guid]::NewGuid())"
Expand-Archive $Zip -DestinationPath $work
$launcher = (Get-ChildItem $work -Recurse -Filter JavaCrypt.exe | Select-Object -First 1).FullName
Assert-That ($null -ne $launcher) "the package has the launcher JavaCrypt.exe"

Assert-That ($null -eq (Get-ChildItem $work -Recurse -Filter ct.sym)) "the runtime has no ct.sym, which the WinGet archive scan reports as malware"

# The package must bring its own Java, so nothing of the installed Java may be reachable
$env:JAVA_HOME = $null
$env:PATH = "$env:SystemRoot\System32;$env:SystemRoot"
Assert-That ($null -eq (Get-Command java -ErrorAction SilentlyContinue)) "no Java is on the path"

$versionLine = (& $launcher --version) -join "`n"
Assert-That ($LASTEXITCODE -eq 0 -and $versionLine -match [regex]::Escape($Version)) "--version names $Version ($versionLine)"

Push-Location $work
try {
    & $launcher -genkeys priv.key pub.key | Out-Null
    Assert-That ($LASTEXITCODE -eq 0 -and (Test-Path priv.key) -and (Test-Path pub.key)) "keys are generated"

    $bytes = New-Object byte[] (3MB + 17)
    (New-Object System.Random 42).NextBytes($bytes)
    [IO.File]::WriteAllBytes((Join-Path $work "plain.bin"), $bytes)

    & $launcher -encrypt pub.key plain.bin plain.enc | Out-Null
    Assert-That ($LASTEXITCODE -eq 0 -and (Test-Path plain.enc)) "a file is encrypted"
    Assert-That ((Get-FileHash plain.enc).Hash -ne (Get-FileHash plain.bin).Hash) "the encrypted file differs from the original"

    & $launcher -decrypt priv.key plain.enc plain.dec | Out-Null
    Assert-That ($LASTEXITCODE -eq 0) "the file is decrypted"
    Assert-That ((Get-FileHash plain.dec).Hash -eq (Get-FileHash plain.bin).Hash) "decrypting gives back the original bytes"

    $tampered = [IO.File]::ReadAllBytes((Join-Path $work "plain.enc"))
    $tampered[$tampered.Length - 5] = $tampered[$tampered.Length - 5] -bxor 0xFF
    [IO.File]::WriteAllBytes((Join-Path $work "tampered.enc"), $tampered)
    & $launcher -decrypt priv.key tampered.enc tampered.dec 2> $null | Out-Null
    Assert-That ($LASTEXITCODE -ne 0) "a changed file is refused (exit code $LASTEXITCODE)"
} finally {
    Pop-Location
}
Remove-Item $work -Recurse -Force
# The last external command failed on purpose, and the step would take its exit code
$global:LASTEXITCODE = 0
