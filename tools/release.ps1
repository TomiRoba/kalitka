# Tests, builds and publishes the version set in app/build.gradle.kts.
# Installed copies pick the release up by themselves.
param([string]$Notes = "")
$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot)

if (-not (Test-Path "$HOME/.android/kalitka.properties")) { throw "No release key: $HOME/.android/kalitka.properties" }
if (git status --porcelain) { throw "Commit your changes first" }
$version = [regex]::Match((Get-Content app/build.gradle.kts -Raw), 'appVersion = "([^"]+)"').Groups[1].Value

# Java keeps a socket in the temp folder; a short path avoids "Unable to establish loopback connection".
New-Item -ItemType Directory -Force "$HOME/.gradle/t" | Out-Null
$env:JAVA_TOOL_OPTIONS = "-Djdk.net.unixdomain.tmpdir=$($HOME -replace '\\', '/')/.gradle/t"
./gradlew.bat testDebugUnitTest assembleRelease
if ($LASTEXITCODE) { throw "Build failed" }

$apk = "app/build/outputs/kalitka-$version.apk"
Copy-Item app/build/outputs/apk/release/app-release.apk $apk
git push
if ($LASTEXITCODE) { throw "Push failed" }
$text = if ($Notes) { @("--notes", $Notes) } else { @("--generate-notes") }
gh release create "v$version" $apk --title "Kalitka $version" --target (git rev-parse HEAD) @text
if ($LASTEXITCODE) { throw "Release failed" }
