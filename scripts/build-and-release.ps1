# Script PowerShell untuk Build & Release ke GitHub
# Dibuat untuk DSP Global Out (RAFA AUDIO)

$ErrorActionPreference = "Stop"
$RootDir = Get-Location
$ApkPath = "$RootDir\app\build\outputs\apk\release\app-release.apk"

Write-Host "==> [RAFA AUDIO] Building DSP Global Out APK..." -ForegroundColor Cyan

# 1. Jalankan Gradle
if (Test-Path ".\gradlew.bat") {
    .\gradlew.bat clean assembleRelease
} else {
    Write-Error "gradlew.bat tidak ditemukan!"
    exit 1
}

if (-not (Test-Path $ApkPath)) {
    Write-Error "APK tidak ditemukan di $ApkPath"
    exit 1
}

# 2. Release ke GitHub (Menggunakan GitHub CLI - gh)
if (Get-Command "gh" -ErrorAction SilentlyContinue -and $env:GITHUB_TOKEN) {
    Write-Host "==> Mengunggah ke GitHub Release 'latest'..." -ForegroundColor Cyan

    $ReleaseTag = "latest"
    $Changelog = "Build otomatis dari DSP Global Out"

    # Cek apakah release sudah ada
    try {
        gh release view $ReleaseTag | Out-Null
        gh release upload $ReleaseTag $ApkPath --clobber
        gh release edit $ReleaseTag --title "DSP Global Out - Latest Build" --notes $Changelog
    } catch {
        gh release create $ReleaseTag $ApkPath --title "DSP Global Out - Latest Build" --notes $Changelog
    }
    Write-Host "==> Rilis berhasil!" -ForegroundColor Green
} else {
    Write-Warning "GitHub CLI (gh) atau GITHUB_TOKEN tidak ditemukan. Lewati unggahan."
}
