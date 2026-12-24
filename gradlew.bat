@echo off
setlocal
set APP_HOME=%~dp0
set CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar

if exist "%CLASSPATH%" (
    if defined JAVA_HOME (
        set "JAVACMD=%JAVA_HOME%\bin\java.exe"
    ) else (
        set "JAVACMD=java.exe"
    )
    "%JAVACMD%" -Xmx64m -Xms64m "-Dorg.gradle.appname=gradlew" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*
    exit /b %ERRORLEVEL%
)

where gradle >nul 2>nul
if %ERRORLEVEL%==0 (
    echo INFO: gradle-wrapper.jar belum ditemukan, menggunakan system gradle...
    gradle %*
    exit /b %ERRORLEVEL%
)

echo ERROR: gradle-wrapper.jar tidak ditemukan dan Gradle tidak ada di PATH.
echo Buka proyek di Android Studio atau jalankan: gradle wrapper --gradle-version 9.5.3
exit /b 1
