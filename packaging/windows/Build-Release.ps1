[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^\d+\.\d+\.\d+$')]
    [string]$ReleaseVersion
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

function Invoke-RequiredCommand {
    param(
        [Parameter(Mandatory = $true)][string]$Command,
        [Parameter(Mandatory = $true)][string[]]$Arguments
    )

    & $Command @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$Command failed with exit code $LASTEXITCODE."
    }
}

function Escape-Xml {
    param([Parameter(Mandatory = $true)][string]$Value)
    return [System.Security.SecurityElement]::Escape($Value)
}

function New-StoreAsset {
    param(
        [Parameter(Mandatory = $true)][System.Drawing.Image]$Source,
        [Parameter(Mandatory = $true)][string]$Path,
        [Parameter(Mandatory = $true)][int]$Width,
        [Parameter(Mandatory = $true)][int]$Height,
        [switch]$DarkBackground
    )

    $bitmap = New-Object System.Drawing.Bitmap -ArgumentList $Width, $Height
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    try {
        $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
        if ($DarkBackground) {
            $graphics.Clear([System.Drawing.ColorTranslator]::FromHtml('#05070a'))
        } else {
            $graphics.Clear([System.Drawing.Color]::Transparent)
        }

        $margin = if ($DarkBackground) { 0.68 } else { 1.0 }
        $scale = [Math]::Min(($Width * $margin) / $Source.Width, ($Height * $margin) / $Source.Height)
        $drawWidth = [Math]::Max(1, [int][Math]::Round($Source.Width * $scale))
        $drawHeight = [Math]::Max(1, [int][Math]::Round($Source.Height * $scale))
        $x = [int][Math]::Floor(($Width - $drawWidth) / 2)
        $y = [int][Math]::Floor(($Height - $drawHeight) / 2)
        $graphics.DrawImage($Source, $x, $y, $drawWidth, $drawHeight)
        $bitmap.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    } finally {
        $graphics.Dispose()
        $bitmap.Dispose()
    }
}

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$target = Join-Path $root 'target'
$appInput = Join-Path $target 'jpackage-input'
$javafxModulePath = Join-Path $target 'jpackage-javafx-modules'
$pomPath = Join-Path $root 'pom.xml'
[xml]$pom = Get-Content -LiteralPath $pomPath -Raw
$artifactId = $pom.SelectSingleNode("/*[local-name()='project']/*[local-name()='artifactId']")
$projectVersion = $pom.SelectSingleNode("/*[local-name()='project']/*[local-name()='version']")
if (-not $artifactId -or -not $projectVersion) {
    throw "Could not read Maven artifactId and version from $pomPath"
}
$jar = Join-Path $target "$($artifactId.InnerText.Trim())-$($projectVersion.InnerText.Trim()).jar"
$libs = Join-Path $target 'libs'
$resourceIcons = Join-Path $root 'src\main\resources\icons'
$dist = Join-Path $root 'dist\windows-release'
$imageParent = Join-Path $dist 'app-image'
$appImage = Join-Path $imageParent 'TypeAndCommand'
$installerDir = Join-Path $dist 'installer'
$msixRoot = Join-Path $dist 'msix'
$mainClass = 'github.com.mekkiseghier.TypeAndCommand.Launcher'
$manifestExecutable = 'TypeAndCommand.exe'
$runtimeModules = 'java.se,java.desktop,jdk.accessibility,jdk.jsobject,jdk.unsupported,jdk.unsupported.desktop,jdk.crypto.ec,javafx.base,javafx.controls,javafx.fxml,javafx.graphics,javafx.media,javafx.swing,javafx.web'
$iconSource = Join-Path $resourceIcons 'icon-512.png'
$iconFile = Join-Path $PSScriptRoot 'app.ico'
$windowsVersion = "$ReleaseVersion.0"

if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) {
    throw "Maven application JAR not found: $jar"
}
if (-not (Test-Path -LiteralPath $libs -PathType Container)) {
    throw "Maven dependency directory not found: $libs"
}
$dependencyJars = @(Get-ChildItem -LiteralPath $libs -Filter '*.jar' -File)
if ($dependencyJars.Count -eq 0) {
    throw "No Maven dependency JARs found in $libs"
}
if (-not (Test-Path -LiteralPath $iconSource -PathType Leaf)) {
    throw "Application icon not found: $iconSource"
}

$magickCommand = Get-Command magick.exe -ErrorAction SilentlyContinue
if (-not $magickCommand) {
    throw 'ImageMagick (magick.exe) is required to generate the multi-size Windows icon.'
}
$magickPath = $magickCommand.Source

New-Item -ItemType Directory -Path $dist -Force | Out-Null
foreach ($path in @($imageParent, $installerDir, $msixRoot)) {
    if (Test-Path -LiteralPath $path) {
        Remove-Item -LiteralPath $path -Recurse -Force
    }
}
foreach ($name in @(
    'TypeAndCommand-Test-Portable-win-x64.zip',
    'TypeAndCommand-Standalone-Installer-win-x64.exe',
    'TypeAndCommand-MicrosoftStore-x64.msix'
)) {
    $path = Join-Path $dist $name
    if (Test-Path -LiteralPath $path) {
        Remove-Item -LiteralPath $path -Force
    }
}

Invoke-RequiredCommand -Command $magickPath -Arguments @(
    $iconSource,
    '-define',
    'icon:auto-resize=16,24,32,48,64,128,256',
    $iconFile
)

$jpackage = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage -PathType Leaf)) {
    throw "jpackage.exe was not found under JAVA_HOME: $env:JAVA_HOME"
}
$mainJarName = Split-Path -Leaf $jar
$javafxJars = @($dependencyJars | Where-Object {
    $_.Name -like 'javafx-*-win.jar'
})
foreach ($module in @('javafx-base', 'javafx-controls', 'javafx-fxml', 'javafx-graphics', 'javafx-media', 'javafx-swing', 'javafx-web')) {
    if (-not ($javafxJars | Where-Object { $_.BaseName -match "^$module-\d.*-win$" })) {
        throw "JavaFX module JAR for $module was not found in $libs"
    }
}
foreach ($path in @($appInput, $javafxModulePath)) {
    if (Test-Path -LiteralPath $path) {
        Remove-Item -LiteralPath $path -Recurse -Force
    }
    New-Item -ItemType Directory -Path $path -Force | Out-Null
}
Copy-Item -LiteralPath $dependencyJars.FullName -Destination $appInput
Copy-Item -LiteralPath $jar -Destination (Join-Path $appInput $mainJarName)
Copy-Item -LiteralPath $javafxJars.FullName -Destination $javafxModulePath
$commonArguments = @(
    '--name', 'TypeAndCommand',
    '--input', $appInput,
    '--main-jar', $mainJarName,
    '--main-class', $mainClass,
    '--module-path', $javafxModulePath,
    '--add-modules', $runtimeModules,
    '--app-version', $ReleaseVersion,
    '--vendor', 'Mekki Seghier',
    '--description', 'Type & Command - Floating Keyboard, Command Bar & Productivity Suite',
    '--icon', $iconFile
)

Invoke-RequiredCommand -Command $jpackage -Arguments (@(
    '--type', 'app-image',
    '--dest', $imageParent
) + $commonArguments)

if (-not (Test-Path -LiteralPath (Join-Path $appImage 'TypeAndCommand.exe') -PathType Leaf)) {
    throw "jpackage did not create the expected application image: $appImage"
}
foreach ($requiredPath in @(
    'app\TypeAndCommand.cfg',
    'runtime\lib\modules'
)) {
    if (-not (Test-Path -LiteralPath (Join-Path $appImage $requiredPath) -PathType Leaf)) {
        throw "jpackage application image is missing required file '$requiredPath': $appImage"
    }
}
$expectedJars = @($dependencyJars | ForEach-Object { $_.Name }) + $mainJarName
foreach ($jarName in $expectedJars) {
    if (-not (Test-Path -LiteralPath (Join-Path $appImage "app\$jarName") -PathType Leaf)) {
        throw "jpackage application image is missing dependency JAR '$jarName': $appImage"
    }
}

$testReadme = @'
Type & Command - Portable Windows Test Build

Run TypeAndCommand.exe in this folder. No separate Java installation is needed.
Your user data is stored in %USERPROFILE%\.typeandcommand\.
'@
Set-Content -LiteralPath (Join-Path $appImage 'README-TEST.txt') -Value $testReadme -Encoding UTF8
Compress-Archive -LiteralPath $appImage -DestinationPath (Join-Path $dist 'TypeAndCommand-Test-Portable-win-x64.zip')

New-Item -ItemType Directory -Path $installerDir -Force | Out-Null
Invoke-RequiredCommand -Command $jpackage -Arguments (@(
    '--type', 'exe',
    '--dest', $installerDir,
    '--win-dir-chooser',
    '--win-menu',
    '--win-shortcut',
    '--win-per-user-install'
) + $commonArguments)
$generatedInstaller = Join-Path $installerDir "TypeAndCommand-$ReleaseVersion.exe"
if (-not (Test-Path -LiteralPath $generatedInstaller -PathType Leaf)) {
    throw "jpackage did not create the expected installer: $generatedInstaller"
}
Move-Item -LiteralPath $generatedInstaller -Destination (Join-Path $dist 'TypeAndCommand-Standalone-Installer-win-x64.exe')

$makeappxCommand = Get-Command makeappx.exe -ErrorAction SilentlyContinue
if ($makeappxCommand) {
    $makeappxPath = $makeappxCommand.Source
} else {
    $sdkRoots = @(
        (Join-Path ${env:ProgramFiles(x86)} 'Windows Kits\10\bin'),
        (Join-Path $env:ProgramFiles 'Windows Kits\10\bin')
    ) | Where-Object { Test-Path -LiteralPath $_ }
    foreach ($sdkRoot in $sdkRoots) {
        $candidate = Get-ChildItem -Path $sdkRoot -Filter makeappx.exe -Recurse -File -ErrorAction SilentlyContinue |
            Where-Object { $_.Directory.Name -eq 'x64' } |
            Sort-Object FullName -Descending |
            Select-Object -First 1
        if ($candidate) {
            $makeappxPath = $candidate.FullName
            break
        }
    }
}
if (-not $makeappxPath) {
    throw 'Windows SDK makeappx.exe was not found. Install the Windows 10/11 SDK on the runner.'
}

New-Item -ItemType Directory -Path $msixRoot -Force | Out-Null
foreach ($item in Get-ChildItem -LiteralPath $appImage -Force) {
    Copy-Item -LiteralPath $item.FullName -Destination (Join-Path $msixRoot $item.Name) -Recurse -Force
}
foreach ($requiredPath in @(
    $manifestExecutable,
    "app\TypeAndCommand.cfg",
    'runtime\lib\modules'
)) {
    if (-not (Test-Path -LiteralPath (Join-Path $msixRoot $requiredPath) -PathType Leaf)) {
        throw "MSIX staging is missing required file '$requiredPath': $msixRoot"
    }
}
foreach ($jarName in $expectedJars) {
    if (-not (Test-Path -LiteralPath (Join-Path $msixRoot "app\$jarName") -PathType Leaf)) {
        throw "MSIX staging is missing dependency JAR '$jarName': $msixRoot"
    }
}
$assets = Join-Path $msixRoot 'Assets'
New-Item -ItemType Directory -Path $assets -Force | Out-Null
$sourceImage = [System.Drawing.Image]::FromFile($iconSource)
try {
    New-StoreAsset -Source $sourceImage -Path (Join-Path $assets 'StoreLogo.png') -Width 50 -Height 50
    New-StoreAsset -Source $sourceImage -Path (Join-Path $assets 'Square44x44Logo.png') -Width 44 -Height 44
    New-StoreAsset -Source $sourceImage -Path (Join-Path $assets 'Square150x150Logo.png') -Width 150 -Height 150
    New-StoreAsset -Source $sourceImage -Path (Join-Path $assets 'Wide310x150Logo.png') -Width 310 -Height 150 -DarkBackground
    New-StoreAsset -Source $sourceImage -Path (Join-Path $assets 'SplashScreen.png') -Width 620 -Height 300 -DarkBackground
} finally {
    $sourceImage.Dispose()
}

$identityName = $env:MSIX_IDENTITY_NAME
$publisher = $env:MSIX_PUBLISHER
$publisherDisplayName = $env:MSIX_PUBLISHER_DISPLAY_NAME
$displayName = $env:MSIX_DISPLAY_NAME
$usedPlaceholder = $false
if ([string]::IsNullOrWhiteSpace($identityName)) {
    $identityName = 'TypeAndCommand.LocalTest'
    $usedPlaceholder = $true
}
if ([string]::IsNullOrWhiteSpace($publisher)) {
    $publisher = 'CN=00000000-0000-0000-0000-000000000000'
    $usedPlaceholder = $true
}
if ([string]::IsNullOrWhiteSpace($publisherDisplayName)) {
    $publisherDisplayName = 'Mekki Seghier'
}
if ([string]::IsNullOrWhiteSpace($displayName)) {
    $displayName = 'Type & Command'
}
if ($usedPlaceholder) {
    Write-Warning 'MSIX placeholder identity values are in use. Configure MSIX_IDENTITY_NAME and MSIX_PUBLISHER with Partner Center values before Store submission.'
}

$msixVersion = $env:MSIX_VERSION
if ([string]::IsNullOrWhiteSpace($msixVersion)) {
    $msixVersion = $windowsVersion
}
if ($msixVersion -notmatch '^\d+\.\d+\.\d+\.\d+$') {
    throw "MSIX_VERSION must be a four-part version (X.Y.Z.0); received '$msixVersion'."
}
foreach ($part in $msixVersion.Split('.')) {
    if ([int]$part -gt 65535) {
        throw "MSIX_VERSION components must not exceed 65535: '$msixVersion'."
    }
}

$escapedIdentityName = Escape-Xml $identityName
$escapedPublisher = Escape-Xml $publisher
$escapedDisplayName = Escape-Xml $displayName
$escapedPublisherDisplayName = Escape-Xml $publisherDisplayName
$manifest = @"
<?xml version="1.0" encoding="utf-8"?>
<Package xmlns="http://schemas.microsoft.com/appx/manifest/foundation/windows10"
         xmlns:uap="http://schemas.microsoft.com/appx/manifest/uap/windows10"
         xmlns:rescap="http://schemas.microsoft.com/appx/manifest/foundation/windows10/restrictedcapabilities"
         IgnorableNamespaces="uap rescap">
  <Identity Name="$escapedIdentityName" Publisher="$escapedPublisher" Version="$msixVersion" ProcessorArchitecture="x64" />
  <Properties>
    <DisplayName>$escapedDisplayName</DisplayName>
    <PublisherDisplayName>$escapedPublisherDisplayName</PublisherDisplayName>
    <Logo>Assets\StoreLogo.png</Logo>
  </Properties>
  <Dependencies>
    <TargetDeviceFamily Name="Windows.Desktop" MinVersion="10.0.17763.0" MaxVersionTested="10.0.22621.0" />
  </Dependencies>
  <Resources>
    <Resource Language="en-us" />
  </Resources>
  <Applications>
    <Application Id="TypeAndCommandApp" Executable="$manifestExecutable" EntryPoint="Windows.FullTrustApplication">
      <uap:VisualElements DisplayName="$escapedDisplayName" Description="Type &amp; Command - Floating Keyboard, Command Bar &amp; Productivity Suite"
                          BackgroundColor="#05070a" Square44x44Logo="Assets\Square44x44Logo.png"
                          Square150x150Logo="Assets\Square150x150Logo.png">
        <uap:DefaultTile Wide310x150Logo="Assets\Wide310x150Logo.png" />
        <uap:SplashScreen Image="Assets\SplashScreen.png" />
      </uap:VisualElements>
    </Application>
  </Applications>
  <Capabilities>
    <rescap:Capability Name="runFullTrust" />
  </Capabilities>
</Package>
"@

try {
    [xml]$validatedManifest = $manifest
} catch {
    throw "Generated AppxManifest.xml is invalid XML: $($_.Exception.Message)"
}
$manifestPath = Join-Path $msixRoot 'AppxManifest.xml'
$utf8WithoutBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($manifestPath, $validatedManifest.OuterXml, $utf8WithoutBom)

$msixPath = Join-Path $dist 'TypeAndCommand-MicrosoftStore-x64.msix'
Invoke-RequiredCommand -Command $makeappxPath -Arguments @(
    'pack',
    '/d', $msixRoot,
    '/p', $msixPath,
    '/o'
)

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$msixArchive = [System.IO.Compression.ZipFile]::OpenRead($msixPath)
try {
    $archivePaths = @($msixArchive.Entries | ForEach-Object { $_.FullName.Replace('\', '/') })
    $packedManifestEntry = $msixArchive.GetEntry('AppxManifest.xml')
    if (-not $packedManifestEntry) {
        throw "Generated MSIX does not contain AppxManifest.xml: $msixPath"
    }
    $manifestReader = New-Object System.IO.StreamReader($packedManifestEntry.Open())
    try {
        [xml]$packedManifest = $manifestReader.ReadToEnd()
    } finally {
        $manifestReader.Dispose()
    }
    $packedApplication = $packedManifest.SelectSingleNode("//*[local-name()='Application']")
    if (-not $packedApplication) {
        throw "Generated MSIX manifest has no Application element: $msixPath"
    }
    $executablePath = $packedApplication.GetAttribute('Executable').Replace('\', '/')
    if ([string]::IsNullOrWhiteSpace($executablePath) -or
        [System.IO.Path]::IsPathRooted($executablePath) -or
        $executablePath -match '(^|/)\.\.(/|$)') {
        throw "Generated MSIX manifest has an invalid executable path: '$executablePath'"
    }
    $executableDirectory = [System.IO.Path]::GetDirectoryName($executablePath.Replace('/', '\')).Replace('\', '/')
    $relativePrefix = if ([string]::IsNullOrEmpty($executableDirectory)) { '' } else { "$executableDirectory/" }
    $requiredEntries = @(
        $executablePath,
        "${relativePrefix}app/TypeAndCommand.cfg",
        "${relativePrefix}runtime/lib/modules"
    ) + @($expectedJars | ForEach-Object { "${relativePrefix}app/$_" })
    foreach ($entry in $requiredEntries) {
        if ($archivePaths -notcontains $entry) {
            throw "Generated MSIX is missing '$entry' beside manifest executable '$executablePath': $msixPath"
        }
    }
} finally {
    $msixArchive.Dispose()
}

Write-Host "Created Windows release artifacts in $dist"
