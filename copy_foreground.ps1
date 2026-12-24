$resBase = 'C:/Users/Administrator/AndroidStudioProjects/DSPGLOBAL/app/src/main/res'
$folders = @('mipmap-mdpi', 'mipmap-hdpi', 'mipmap-xhdpi', 'mipmap-xxhdpi', 'mipmap-xxxhdpi')
foreach ($folder in $folders) {
    $dir = Join-Path $resBase $folder
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir | Out-Null }
    Copy-Item 'app_icon_master_512.png' (Join-Path $dir 'ic_launcher_foreground.png') -Force
}
Write-Host "Foreground icons copied successfully!"
