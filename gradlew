#!/bin/sh
set -e

APP_HOME=$(cd "$(dirname "$0")" && pwd)
CLASSPATH="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [ -f "$CLASSPATH" ]; then
    if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
        JAVACMD="$JAVA_HOME/bin/java"
    else
        JAVACMD="java"
    fi
    exec "$JAVACMD" -Xmx64m -Xms64m \
        -Dorg.gradle.appname=gradlew \
        -classpath "$CLASSPATH" \
        org.gradle.wrapper.GradleWrapperMain "$@"
elif command -v gradle >/dev/null 2>&1; then
    echo "INFO: gradle-wrapper.jar belum ditemukan, menggunakan system gradle..."
    exec gradle "$@"
else
    echo "ERROR: gradle-wrapper.jar tidak ditemukan dan Gradle tidak terpasang di PATH." >&2
    echo "Buka proyek di Android Studio (otomatis mengunduh wrapper) atau jalankan: gradle wrapper --gradle-version 8.14.5" >&2
    exit 1
fi
