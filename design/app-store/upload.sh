#!/bin/bash
# Uploads the App Store texts and screenshots to the editable version in App Store Connect.
# Replaces the screenshots there. Never uploads a build and never submits for review.
# Usage: upload.sh APP_VERSION   (e.g. upload.sh 1.1)
# Creates that version as a draft if it does not exist yet.
# Needs ~/.config/appstoreconnect/fastlane_api_key.json (key_id, issuer_id, key_filepath).
set -euo pipefail
cd "$(dirname "$0")"
CONFIG="${ASC_API_KEY_PATH:-$HOME/.config/appstoreconnect/fastlane_api_key.json}"
KEY="$(mktemp)"; trap 'rm -f "$KEY"' EXIT   # deliver wants the key inline; mktemp files are private to the user
python3 - "$CONFIG" > "$KEY" <<'P'
import json, sys
c = json.load(open(sys.argv[1]))
print(json.dumps({"key_id": c["key_id"], "issuer_id": c["issuer_id"], "key": open(c["key_filepath"]).read(), "in_house": False}))
P
fastlane deliver --api_key_path "$KEY" --app_identifier dev.koeni.spheres --app_version "${1:?app version}" \
  --metadata_path "$PWD/metadata" --screenshots_path "$PWD/screenshots" --overwrite_screenshots true \
  --skip_binary_upload true --submit_for_review false --run_precheck_before_submit false --force true
