@echo off
setlocal

echo === LOGIN AKUN GITHUB ===
set /p gh_user="Masukkan Username GitHub: "
set /p gh_email="Masukkan Email GitHub: "
set /p gh_token="Masukkan Personal Access Token (PAT): "

echo.
set /p msg="Masukkan pesan commit: "
if "%msg%"=="" set msg="Update proyek"

:: Mengatur identitas pembuat commit
git config user.name "%gh_user%"
if not "%gh_email%"=="" git config user.email "%gh_email%"

:: Mengambil URL repository origin yang sudah terhubung
for /f "delims=" %%i in ('git remote get-url origin 2^>nul') do set repo_url=%%i
if "%repo_url%"=="" (
    set /p repo_url="Masukkan URL Repository (contoh: https://github.com): "
    git remote add origin %repo_url%
)

:: Membersihkan awalan https:// untuk menyisipkan kredensial login sementara
set clean_url=%repo_url:https://=%

git add .
git commit -m "%msg%"
git push https://%gh_user%:%gh_token%@%clean_url%

echo.
echo Proses selesai!
pause
