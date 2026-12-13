param([string]$Alias="lithiofactor",[string]$KeystorePath="$PWD\release-key.jks")
$ErrorActionPreference="Stop"
if (-not (Get-Command keytool -ErrorAction SilentlyContinue)) { throw "Install JDK 17 and add keytool to PATH." }
if (Test-Path $KeystorePath) { throw "File already exists: $KeystorePath" }
keytool -genkeypair -v -keystore $KeystorePath -alias $Alias -keyalg RSA -keysize 4096 -validity 9125 -storetype JKS
if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
$b64=[Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $KeystorePath)))
Write-Host "Create these GitHub Actions repository secrets:"
Write-Host "ANDROID_KEYSTORE_BASE64 = $b64"
Write-Host "ANDROID_KEYSTORE_PASSWORD = (the store password you entered)"
Write-Host "ANDROID_KEY_ALIAS = $Alias"
Write-Host "ANDROID_KEY_PASSWORD = (the key password you entered)"
Write-Warning "Back up the keystore and passwords offline. Never commit them."
