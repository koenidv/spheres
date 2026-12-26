#!/bin/bash
# Uploads the store texts and phone screenshots to Google Play and sends them for review.
# Replaces the live phone screenshots. Doesn't touch app bundles, icon or feature graphic.
# Usage: upload.sh [--validate_only true]
# Needs a Play Console service account key outside the repo (override the path with PLAY_API_KEY_PATH).
set -euo pipefail
cd "$(dirname "$0")"
exec fastlane supply --package_name dev.koeni.spheres \
  --json_key "${PLAY_API_KEY_PATH:-$HOME/.config/playconsole/claudius-sa.json}" \
  --metadata_path "$PWD/metadata" \
  --skip_upload_apk true --skip_upload_aab true --skip_upload_changelogs true --skip_upload_images true "$@"
