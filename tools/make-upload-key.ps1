# Makes the upload key for Google Play, and keystore.properties so that release builds are signed with it.
# Asks for a password, which is only written to keystore.properties (git ignores that file).
#   powershell -ExecutionPolicy Bypass -File tools\make-upload-key.ps1
param(
    [string]$Folder = (Join-Path $HOME 'keys'),
    [string]$Properties = (Join-Path (Split-Path $PSScriptRoot) 'keystore.properties'),
    [securestring]$Password
)
$ErrorActionPreference = 'Stop'

function ConvertTo-Text([securestring]$Secret) { (New-Object System.Net.NetworkCredential('', $Secret)).Password }

$key = Join-Path $Folder 'ikkensei-upload.jks'
foreach ($file in $key, $Properties) {
    if (Test-Path $file) { Write-Host "$file already exists, so nothing was changed." -ForegroundColor Yellow; exit 1 }
}

$homes = @($env:JAVA_HOME) + @(Get-ChildItem "$HOME\.jdks" -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }) + 'C:\Program Files\Android\Android Studio\jbr'
$keytool = $homes | Where-Object { $_ } | ForEach-Object { Join-Path $_ 'bin\keytool.exe' } | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $keytool) { Write-Host 'No keytool found. Install Android Studio or a JDK.' -ForegroundColor Red; exit 1 }

if ($Password) { $text = ConvertTo-Text $Password }
while (-not $text) {
    $first = ConvertTo-Text (Read-Host 'New password for the upload key (nothing shows while you type)' -AsSecureString)
    if ($first -cnotmatch '^[!-~]{12,}$') { Write-Host 'Use at least 12 English letters, digits or signs, without spaces.' -ForegroundColor Yellow; continue }
    if ($first -cne (ConvertTo-Text (Read-Host 'The same password again' -AsSecureString))) { Write-Host "They don't match. Try again." -ForegroundColor Yellow; continue }
    $text = $first
}

New-Item -ItemType Directory -Force $Folder | Out-Null
$env:IKKENSEI_KEY_PASSWORD = $text # so that it isn't part of the command
try {
    & $keytool -genkeypair -keystore $key -storetype PKCS12 -alias upload -keyalg RSA -keysize 4096 -validity 10000 `
        -dname 'CN=Ikkensei' -storepass:env IKKENSEI_KEY_PASSWORD -keypass:env IKKENSEI_KEY_PASSWORD
    if ($LASTEXITCODE -ne 0) { Write-Host 'keytool could not make the key.' -ForegroundColor Red; exit 1 }
} finally { Remove-Item Env:\IKKENSEI_KEY_PASSWORD }

$escaped = $text.Replace('\', '\\')
$lines = "storeFile=$($key.Replace('\', '/'))", "storePassword=$escaped", 'keyAlias=upload', "keyPassword=$escaped"
[IO.File]::WriteAllText($Properties, ($lines -join "`n") + "`n", [Text.Encoding]::ASCII)

Write-Host ''
Write-Host 'Done. The upload key is at:' -ForegroundColor Green
Write-Host "  $key"
Write-Host 'Now save the password in a password manager, and copy the key file to a second safe place.'
