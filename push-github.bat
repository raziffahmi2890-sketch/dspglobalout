@echo off
set /p msg="Masukkan pesan commit: "
if "%msg%"=="" set msg="Update proyek"

git add .
git commit -m "%msg%"
git push

echo Selesai! Perubahan berhasil dikirim ke GitHub.
pause
