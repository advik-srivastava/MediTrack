<#
.SYNOPSIS
  Publishes a new MediTrack version. Phones running MediTrack 1.2.0 or newer see it under
  Settings > Check for updates, and get a prompt on their next launch.

.EXAMPLE
  .\release.ps1 1.3.0 -Notes "- Weekly adherence chart`n- Faster Today screen"

  Bumps the version, builds a signed release APK, commits, tags v1.3.0, pushes,
  and creates a GitHub release with the APK attached. Lines starting with "- " in
  -Notes appear in the app's "What's new" list.
#>
param(
    [Parameter(Mandatory = $true, Position = 0)][string]$Version,
    [string]$Notes = ""
)
$ErrorActionPreference = "Stop"
# git and gh print progress on stderr; run them without letting PowerShell 5.1 treat that as an error.
function Invoke-Native([scriptblock]$cmd) {
    $prev = $ErrorActionPreference; $ErrorActionPreference = "Continue"
    & $cmd 2>&1 | ForEach-Object { "$_" }
    $code = $LASTEXITCODE; $ErrorActionPreference = $prev
    if ($code -ne 0) { throw "Command failed: $cmd" }
}
Set-Location $PSScriptRoot

if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "Version must look like 1.3.0" }
if (-not (Test-Path keystore.properties)) { throw "keystore.properties is missing. Updates must be signed with the original key, or phones will refuse them." }
if (git tag --list "v$Version") { throw "v$Version already exists." }

if (-not $env:JAVA_HOME) {
    $jdk = Join-Path $HOME "dev-tools\jdk-17.0.21.1+2"
    if (Test-Path $jdk) { $env:JAVA_HOME = $jdk } else { throw "Set JAVA_HOME to a JDK 17." }
}

# 1. Bump versionName and versionCode.
$gradle = "app\build.gradle.kts"
$text = Get-Content $gradle -Raw
$code = [int]([regex]::Match($text, 'versionCode = (\d+)').Groups[1].Value) + 1
$text = $text -replace 'versionCode = \d+', "versionCode = $code"
$text = $text -replace 'versionName = "[^"]+"', "versionName = `"$Version`""
[IO.File]::WriteAllText((Resolve-Path $gradle), $text)
Write-Host "Version $Version (code $code)"

# 2. Build and test.
& .\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw "Build failed. Nothing was pushed." }
New-Item -ItemType Directory -Force dist | Out-Null
$apk = "dist\MediTrack-$Version.apk"
Copy-Item app\build\outputs\apk\release\app-release.apk $apk -Force

# 3. Commit, tag, push, publish.
Invoke-Native { git add -A }
Invoke-Native { git commit -m "Release v$Version" }
Invoke-Native { git tag "v$Version" }
Invoke-Native { git push origin HEAD --tags }
if (-not $Notes) { $Notes = "- Improvements and fixes" }
Invoke-Native { gh release create "v$Version" $apk --title "MediTrack $Version" --notes $Notes }
Write-Host "Published v$Version. Phones will offer it on next launch."
