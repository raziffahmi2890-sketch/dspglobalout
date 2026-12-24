#!/usr/bin/env bash
set -euo pipefail

tag="${1:-${GITHUB_REF_NAME:-}}"
if [[ -z "$tag" ]]; then
  echo "Usage: bash scripts/generate-release-notes.sh <tag>" >&2
  exit 2
fi

if [[ -z "${GEMINI_API_KEY:-}" ]]; then
  echo "GEMINI_API_KEY is required to generate release notes." >&2
  exit 2
fi

gemini_cli="${GEMINI_CLI:-gemini}"
if ! command -v "$gemini_cli" >/dev/null 2>&1; then
  echo "Gemini CLI not found: $gemini_cli" >&2
  exit 127
fi

tag_ref="refs/tags/$tag"
if target_commit="$(git rev-parse --verify --quiet "$tag_ref^{commit}")"; then
  :
elif [[ "${GITHUB_EVENT_NAME:-}" == "workflow_dispatch" && "${GITHUB_REF_TYPE:-}" != "tag" ]]; then
  target_commit="$(git rev-parse --verify HEAD)"
else
  echo "Tag not found: $tag" >&2
  exit 2
fi

previous_tag="$(git describe --tags --abbrev=0 "${target_commit}^" 2>/dev/null || true)"
if [[ -n "$previous_tag" ]]; then
  commit_range="$previous_tag..$target_commit"
else
  commit_range="$target_commit"
fi

commits="$(git log --no-merges --format='- %s' "$commit_range")"
if [[ -z "$commits" ]]; then
  commits="- Tidak ada ringkasan commit yang ditemukan."
fi

prompt="$(cat <<EOF
Buat catatan rilis singkat dalam bahasa Indonesia untuk aplikasi Android DSP GlobalOut.
Gunakan hanya ringkasan commit berikut. Kelompokkan perubahan sebagai fitur, perbaikan,
atau lainnya bila sesuai. Jangan mengarang perubahan atau menambahkan klaim yang tidak
didukung ringkasan commit. Keluarkan hanya Markdown catatan rilis, tanpa pengantar.

Versi: $tag
Ringkasan commit sejak rilis sebelumnya:
$commits
EOF
)"

scratch_dir="$(mktemp -d)"
trap 'rm -rf "$scratch_dir"' EXIT
generated_notes="$(
  cd "$scratch_dir"
  "$gemini_cli" \
    --approval-mode=plan \
    --output-format=text \
    --prompt "$prompt"
)"
if [[ -z "${generated_notes//[[:space:]]/}" ]]; then
  echo "Gemini CLI returned empty release notes." >&2
  exit 1
fi

printf '%s\n' "$generated_notes"
