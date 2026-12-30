$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$releaseDir = Join-Path $root 'dist\windows-release'
$storePackage = Join-Path $releaseDir 'TypeAndCommand-MicrosoftStore-x64.msix'
$signedPackage = Join-Path $releaseDir 'TypeAndCommand-MicrosoftStore-Sideload-signed-x64.msix'

if ([string]::IsNullOrWhiteSpace($env:MSIX_SIGNING_CERT_BASE64)) {
    throw 'MSIX_SIGNING_CERT_BASE64 is not configured.'
}
if (-not (Test-Path -LiteralPath $storePackage -PathType Leaf)) {
    throw "Unsigned Store MSIX not found: $storePackage"
}

$signToolCommand = Get-Command signtool.exe -ErrorAction SilentlyContinue
if ($signToolCommand) {
    $signToolPath = $signToolCommand.Source
} else {
    $sdkRoots = @(
        (Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'),
        (Join-Path $env:ProgramFiles 'Windows Kits\10\bin')
    ) | Where-Object { Test-Path -LiteralPath $_ }
    foreach ($sdkRoot in $sdkRoots) {
        $candidate = Get-ChildItem -Path $sdkRoot -Filter signtool.exe -Recurse -File -ErrorAction SilentlyContinue |
            Where-Object { $_.Directory.Name -eq 'x64' } |
            Sort-Object FullName -Descending |
            Select-Object -First 1
        if ($candidate) {
            $signToolPath = $candidate.FullName
            break
        }
    }
}
if (-not $signToolPath) {
    throw 'Windows SDK signtool.exe was not found.'
}

$certificatePath = Join-Path $env:RUNNER_TEMP 'typeandcommand-sideload.pfx'
try {
    $certificateBytes = [Convert]::FromBase64String($env:MSIX_SIGNING_CERT_BASE64)
    [System.IO.File]::WriteAllBytes($certificatePath, $certificateBytes)
    Copy-Item -LiteralPath $storePackage -Destination $signedPackage -Force

    $arguments = @(
        'sign',
        '/fd', 'SHA256',
        '/f', $certificatePath,
        '/tr', 'http://timestamp.digicert.com',
        '/td', 'SHA256'
    )
    if (-not [string]::IsNullOrWhiteSpace($env:MSIX_SIGNING_CERT_PASSWORD)) {
        $arguments += @('/p', $env:MSIX_SIGNING_CERT_PASSWORD)
    }
    $arguments += $signedPackage
    & $signToolPath @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "signtool.exe failed with exit code $LASTEXITCODE."
    }
} finally {
    if (Test-Path -LiteralPath $certificatePath) {
        Remove-Item -LiteralPath $certificatePath -Force
    }
}
