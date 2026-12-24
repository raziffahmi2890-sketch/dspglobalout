#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

echo "==> [RAFA AUDIO] Building DSP Global Out APK..."

if [ -f "./gradlew" ]; then
    chmod +x ./gradlew
    GRADLE_CMD="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
    GRADLE_CMD="gradle"
else
    echo "ERROR: gradlew maupun system gradle tidak ditemukan!" >&2
    exit 1
fi

# Verifikasi keystore jika secret disiapkan
if [ -n "${KEYSTORE_BASE64:-}" ]; then
    echo "==> Decoding release keystore dari KEYSTORE_BASE64..."
    echo "$KEYSTORE_BASE64" | base64 -d > "$ROOT_DIR/app/release.jks"
    export KEYSTORE_PATH="release.jks"
    export KEY_ALIAS="${KEY_ALIAS:-rafa-audio-key}"
    if [ -z "${KEYSTORE_PASSWORD:-}" ] || [ -z "${KEY_PASSWORD:-}" ]; then
        echo "PERINGATAN: KEYSTORE_PASSWORD atau KEY_PASSWORD kosong, build fallback ke debug signature." >&2
    fi
else
    echo "==> INFO: KEYSTORE_BASE64 tidak di-set; release APK akan ditandatangani dengan debug keystore."
fi

# Build Release APK (plus fallback info)
$GRADLE_CMD --no-daemon clean assembleRelease

# Prioritaskan signed release APK, fallback ke unsigned atau debug
APK_PATH=""
for candidate in \
    "app/build/outputs/apk/release/app-release.apk" \
    "app/build/outputs/apk/release/app-release-unsigned.apk" \
    "app/build/outputs/apk/debug/app-debug.apk"; do
    if [ -f "$candidate" ]; then
        APK_PATH="$candidate"
        break
    fi
done

if [ -z "$APK_PATH" ]; then
    echo "ERROR: Tidak ada file APK ditemukan di app/build/outputs/apk/" >&2
    exit 1
fi

echo "==> APK siap: $APK_PATH"
ls -lh "$APK_PATH"

# Generate changelog singkat menggunakan git log fallback
CHANGELOG=$(git log -n 8 --pretty=format:"- %s (%h)" 2>/dev/null || echo "- Automated build DSP Global Out")

# Auto-publish ke GitHub Release "latest" jika gh CLI & token tersedia
if command -v gh >/dev/null 2>&1 && [ -n "${GITHUB_TOKEN:-}" ]; then
    export GH_TOKEN="$GITHUB_TOKEN"
    RELEASE_TAG="latest"
    echo "==> Memperbarui GitHub Release tag '$RELEASE_TAG'..."

    if gh release view "$RELEASE_TAG" >/dev/null 2>&1; then
        gh release upload "$RELEASE_TAG" "$APK_PATH" --clobber
        gh release edit "$RELEASE_TAG" \
            --title "DSP Global Out — Latest Build" \
            --notes "$(printf '### Build Otomatis RAFA AUDIO DSP Global Out\n\n%s\n' "$CHANGELOG")"
    else
        gh release create "$RELEASE_TAG" "$APK_PATH" \
            --title "DSP Global Out — Latest Build" \
            --notes "$(printf '### Build Otomatis RAFA AUDIO DSP Global Out\n\n%s\n' "$CHANGELOG")"
    fi
    echo "==> Rilis '$RELEASE_TAG' berhasil dipublikasikan!"
else
    echo "==> Lewati upload GitHub Release (gh/GITHUB_TOKEN tidak tersedia)."
fi
