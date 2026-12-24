#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

build_only=false
release_tag="${RELEASE_TAG:-}"
if [[ "${1:-}" == "--build-only" ]]; then
  build_only=true
elif [[ $# -gt 1 ]]; then
  echo "Usage: bash scripts/build-and-release.sh [--build-only|<release-tag>]" >&2
  exit 2
elif [[ $# -eq 1 ]]; then
  release_tag="$1"
fi

app_version="$(sed -nE 's/^[[:space:]]*versionName = "([^"]+)".*/\1/p' app/build.gradle.kts | head -n 1)"
if [[ -z "$app_version" ]]; then
  echo "Could not read versionName from app/build.gradle.kts." >&2
  exit 1
fi

if [[ "$build_only" == true ]]; then
  release_tag="${release_tag:-v$app_version}"
elif [[ -z "$release_tag" && "${GITHUB_REF_TYPE:-}" == "tag" ]]; then
  release_tag="$GITHUB_REF_NAME"
elif [[ -z "$release_tag" && "${GITHUB_EVENT_NAME:-}" == "workflow_dispatch" ]]; then
  echo "For manual runs from a branch, set the release_tag input or select a tag as the workflow ref." >&2
  exit 2
elif [[ -z "$release_tag" ]]; then
  echo "Use --build-only locally or run this script from a release tag." >&2
  exit 2
fi

if [[ ! "$release_tag" =~ ^v[[:alnum:]._-]+$ ]]; then
  echo "Invalid release tag: $release_tag" >&2
  exit 2
fi

if [[ "${GITHUB_EVENT_NAME:-}" == "workflow_dispatch" ]]; then
  git fetch --tags --force
  if git rev-parse --verify --quiet "refs/tags/$release_tag^{commit}" >/dev/null; then
    git checkout --detach "refs/tags/$release_tag"
  fi
  app_version="$(sed -nE 's/^[[:space:]]*versionName = "([^"]+)".*/\1/p' app/build.gradle.kts | head -n 1)"
fi

if [[ "$release_tag" != "v$app_version" ]]; then
  echo "Release tag $release_tag must match app version v$app_version." >&2
  exit 1
fi

release_target="$(git rev-parse HEAD)"
asset_name="dspglobalout-$release_tag.apk"
unsigned_apk="app/build/outputs/apk/release/app-release-unsigned.apk"

gradle_args=(
  --no-daemon
  "--max-workers=${ORG_GRADLE_MAX_WORKERS:-1}"
  "-Dorg.gradle.jvmargs=${ORG_GRADLE_JVMARGS:--Xmx768m -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8}"
  -Pkotlin.compiler.execution.strategy=in-process
)
bash ./gradlew "${gradle_args[@]}" :app:testDebugUnitTest :app:assembleRelease
if [[ ! -s "$unsigned_apk" ]]; then
  echo "Release APK was not produced: $unsigned_apk" >&2
  exit 1
fi

sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
if [[ -z "$sdk_root" ]]; then
  echo "Set ANDROID_SDK_ROOT or ANDROID_HOME to sign the APK." >&2
  exit 1
fi
apksigner="$sdk_root/build-tools/35.0.0/apksigner"
if [[ ! -x "$apksigner" ]]; then
  echo "Android Build Tools 35.0.0 (apksigner) is required." >&2
  exit 1
fi
command -v keytool >/dev/null || {
  echo "keytool is required to create a temporary signing key." >&2
  exit 127
}
command -v openssl >/dev/null || {
  echo "openssl is required to create a temporary signing password." >&2
  exit 127
}

temp_dir="$(mktemp -d "${TMPDIR:-/tmp}/dspglobalout-release.XXXXXX")"
trap 'rm -rf "$temp_dir"' EXIT
keystore="$temp_dir/release-keystore.p12"
password_file="$temp_dir/keystore-password"
export DSP_TEMP_SIGNING_PASSWORD
DSP_TEMP_SIGNING_PASSWORD="$(openssl rand -hex 32)"
printf '%s\n%s\n' "$DSP_TEMP_SIGNING_PASSWORD" "$DSP_TEMP_SIGNING_PASSWORD" > "$password_file"
chmod 600 "$password_file"

keytool -genkeypair \
  -noprompt \
  -alias dspglobalout-release \
  -keyalg RSA \
  -keysize 2048 \
  -validity 3650 \
  -dname "CN=DSP GlobalOut Temporary Release" \
  -storetype PKCS12 \
  -keystore "$keystore" \
  -storepass:env DSP_TEMP_SIGNING_PASSWORD \
  -keypass:env DSP_TEMP_SIGNING_PASSWORD

"$apksigner" sign \
  --ks "$keystore" \
  --ks-key-alias dspglobalout-release \
  --ks-pass "file:$password_file" \
  --key-pass "file:$password_file" \
  --out "$asset_name" \
  "$unsigned_apk"
unset DSP_TEMP_SIGNING_PASSWORD
"$apksigner" verify --verbose "$asset_name"

if [[ "$build_only" == true ]]; then
  echo "Signed APK created: $asset_name"
  exit 0
fi

: "${GITHUB_REPOSITORY:?GITHUB_REPOSITORY is required to publish a release}"
: "${GH_TOKEN:?GH_TOKEN is required to publish a release}"
notes_file="$temp_dir/release-notes.md"
: > "$notes_file"
if [[ -n "${GEMINI_API_KEY:-}" ]]; then
  if command -v gemini >/dev/null 2>&1; then
    if ! bash scripts/generate-release-notes.sh "$release_tag" > "$notes_file"; then
      echo "::warning::Gemini release notes failed; GitHub will generate release notes."
      : > "$notes_file"
    fi
  else
    echo "::warning::Gemini CLI is unavailable; GitHub will generate release notes."
  fi
fi

title="DSP GlobalOut $release_tag"
if gh release view "$release_tag" --repo "$GITHUB_REPOSITORY" >/dev/null 2>&1; then
  gh release upload "$release_tag" "$asset_name" --clobber --repo "$GITHUB_REPOSITORY"
  if [[ -s "$notes_file" ]]; then
    gh release edit "$release_tag" \
      --title "$title" \
      --notes-file "$notes_file" \
      --repo "$GITHUB_REPOSITORY"
  fi
else
  release_args=(
    gh release create "$release_tag" "$asset_name"
    --title "$title"
    --latest
    --target "$release_target"
    --repo "$GITHUB_REPOSITORY"
  )
  if [[ -s "$notes_file" ]]; then
    release_args+=(--notes-file "$notes_file")
  else
    release_args+=(--generate-notes)
  fi
  "${release_args[@]}"
fi

latest_tag="$(gh release view --repo "$GITHUB_REPOSITORY" --json tagName --jq '.tagName')"
if [[ "$latest_tag" != "$release_tag" ]]; then
  echo "Expected latest release $release_tag, got $latest_tag." >&2
  exit 1
fi
gh release view "$release_tag" \
  --repo "$GITHUB_REPOSITORY" \
  --json assets \
  --jq ".assets[].name" | grep -Fx "$asset_name" >/dev/null

echo "Published signed APK: $asset_name"
