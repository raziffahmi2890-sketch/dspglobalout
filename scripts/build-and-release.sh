#!/usr/bin/env bash
set -euo pipefail

# Channel rilis tetap (otomatis diperbarui tiap push ke master tanpa minta tag manual)
# Catatan: GitHub Releases secara teknis selalu menempel pada satu tag internal.
TARGET_BRANCH="${GITHUB_REF_NAME:-master}"
RELEASE_CHANNEL="latest"
BUILD_DATE="$(TZ='Asia/Jakarta' date '+%Y-%m-%d %H:%M WIB' 2>/dev/null || date -u '+%Y-%m-%d %H:%M UTC')"
SHORT_SHA="$(git rev-parse --short HEAD 2>/dev/null || echo 'unknown')"
RELEASE_TITLE="DSP Global Out (${TARGET_BRANCH} - ${SHORT_SHA})"

NOTES_FILE="$(mktemp)"
trap 'rm -f "$NOTES_FILE"' EXIT

echo "Memulai auto-build branch '${TARGET_BRANCH}' (commit ${SHORT_SHA})..."

if [[ ! -f ./gradlew ]]; then
  echo "::error::File gradlew tidak ditemukan di root repository."
  exit 1
fi
chmod +x ./gradlew

# 1. Build Release APK
./gradlew assembleRelease --no-daemon --stacktrace

# 2. Cari APK hasil build (utamakan APK yang sudah signed)
APK_PATH="$(find app/build/outputs/apk/release -maxdepth 1 -type f -name '*.apk' ! -name '*-unsigned.apk' 2>/dev/null | sort | head -n 1 || true)"
if [[ -z "$APK_PATH" ]]; then
  APK_PATH="$(find app/build/outputs/apk/release -maxdepth 1 -type f -name '*-unsigned.apk' 2>/dev/null | sort | head -n 1 || true)"
  if [[ -z "$APK_PATH" ]]; then
    echo "::error::Tidak ada file APK ditemukan di app/build/outputs/apk/release/"
    exit 1
  fi
  echo "::warning::APK yang ditemukan masih unsigned: ${APK_PATH}"
fi

APK_NAME="$(basename "$APK_PATH")"
echo "APK siap dipublikasikan: ${APK_PATH}"

# 3. Lewati publish jika dijalankan lokal tanpa GH_TOKEN
if [[ -z "${GH_TOKEN:-}" ]]; then
  echo "::warning::GH_TOKEN tidak tersedia; melewati publish GitHub Release."
  exit 0
fi

# 4. Siapkan release notes (Gemini CLI jika tersedia, fallback otomatis ke git log)
COMMIT_LOG="$(git log -n 10 --pretty=format:'- %s (%h)' 2>/dev/null || true)"

if [[ -n "${GEMINI_API_KEY:-}" ]] && command -v gemini >/dev/null 2>&1 && [[ -n "$COMMIT_LOG" ]]; then
  PROMPT="Ringkas daftar commit berikut dalam Bahasa Indonesia untuk release notes aplikasi Android DSP Global Out (maksimal 5 poin singkat, tanpa basa-basi): ${COMMIT_LOG}"
  if timeout 60 gemini -p "$PROMPT" > "$NOTES_FILE" 2>/dev/null && [[ -s "$NOTES_FILE" ]]; then
    echo "Release notes berhasil dibuat dengan Gemini CLI."
  else
    echo "::warning::Gemini CLI gagal, timeout, atau kuota habis; menggunakan ringkasan commit otomatis."
    : > "$NOTES_FILE"
  fi
fi

if [[ ! -s "$NOTES_FILE" ]]; then
  {
    echo "### Build Otomatis DSP Global Out"
    echo ""
    echo "- **Branch:** \`${TARGET_BRANCH}\`"
    echo "- **Commit:** \`${SHORT_SHA}\`"
    echo "- **Waktu build:** ${BUILD_DATE}"
    echo "- **File APK:** \`${APK_NAME}\`"
    if [[ -n "$COMMIT_LOG" ]]; then
      echo ""
      echo "### Perubahan Terbaru"
      echo "$COMMIT_LOG"
    fi
  } > "$NOTES_FILE"
fi

# 5. Publish atau perbarui rilis 'latest' (tanpa menumpuk tag versi manual)
if gh release view "$RELEASE_CHANNEL" >/dev/null 2>&1; then
  if git tag -f "$RELEASE_CHANNEL" HEAD && git push -f origin "refs/tags/${RELEASE_CHANNEL}"; then
    echo "Tag internal '${RELEASE_CHANNEL}' diperbarui ke ${SHORT_SHA}."
  else
    echo "::warning::Gagal memindahkan tag '${RELEASE_CHANNEL}'; melanjutkan timpa file APK di rilis yang ada."
  fi

  gh release edit "$RELEASE_CHANNEL" \
    --target "$TARGET_BRANCH" \
    --title "$RELEASE_TITLE" \
    --notes-file "$NOTES_FILE"

  gh release upload "$RELEASE_CHANNEL" "$APK_PATH" --clobber
else
  gh release create "$RELEASE_CHANNEL" "$APK_PATH" \
    --target "$TARGET_BRANCH" \
    --title "$RELEASE_TITLE" \
    --notes-file "$NOTES_FILE"
fi

echo "Selesai! ${APK_NAME} sudah dipublikasikan di release '${RELEASE_CHANNEL}'."
