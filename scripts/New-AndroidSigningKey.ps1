param(
    [string]$Alias = "lithiofactor",
    [string]$KeystorePath = (Join-Path (Get-Location) "release-key.jks")
)

$ErrorActionPreference = "Stop"

# Find keytool in PATH, configured JDKs, or Android Studio's bundled JBR.
$keytoolCommand = Get-Command "keytool.exe" -ErrorAction SilentlyContinue
if (-not $keytoolCommand) {
    $keytoolCommand = Get-Command "keytool" -ErrorAction SilentlyContinue
}

$keytoolPath = $null
if ($keytoolCommand) {
    $keytoolPath = $keytoolCommand.Source
}

if (-not $keytoolPath) {
    $javaHomes = @()
    if ($env:JAVA_HOME) { $javaHomes += $env:JAVA_HOME }
    if ($env:JDK_HOME) { $javaHomes += $env:JDK_HOME }
    if ($env:ProgramFiles) {
        $javaHomes += (Join-Path $env:ProgramFiles "AndroidAndroid Studiojbr")
    }
    if ($env:LOCALAPPDATA) {
        $javaHomes += (Join-Path $env:LOCALAPPDATA "ProgramsAndroid Studiojbr")
    }

    foreach ($javaHome in ($javaHomes | Select-Object -Unique)) {
        $candidate = Join-Path $javaHome "binkeytool.exe"
        if (Test-Path $candidate) {
            $keytoolPath = $candidate
            break
        }
    }
}

if (-not $keytoolPath) {
    throw "Could not find keytool. Install JDK 17 or set JAVA_HOME to your JDK/Android Studio JBR folder, then reopen PowerShell."
}

if (Test-Path $KeystorePath) {
    throw "File already exists: $KeystorePath. Refusing to overwrite a signing key."
}

$parent = Split-Path -Parent $KeystorePath
if ($parent -and -not (Test-Path $parent)) {
    New-Item -ItemType Directory -Path $parent -Force | Out-Null
}

Write-Host "Using keytool: $keytoolPath"
Write-Warning "Only create the production signing key once. Keep the keystore and passwords backed up securely."
& $keytoolPath -genkeypair -v -keystore $KeystorePath -alias $Alias -keyalg RSA -keysize 4096 -validity 9125 -storetype JKS
if ($LASTEXITCODE -ne 0) {
    throw "keytool failed to create the signing key."
}

$resolvedKeystore = (Resolve-Path $KeystorePath).Path
$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($resolvedKeystore))

Write-Host ""
Write-Host "Create these GitHub Actions repository secrets:"
Write-Host "ANDROID_KEYSTORE_BASE64 = $b64"
Write-Host "ANDROID_KEYSTORE_PASSWORD = (the store password you entered)"
Write-Host "ANDROID_KEY_ALIAS = $Alias"
Write-Host "ANDROID_KEY_PASSWORD = (the key password you entered)"
Write-Warning "Back up the keystore and passwords offline. Never commit them."
