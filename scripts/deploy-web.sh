#!/usr/bin/env bash
# Build the web app and publish it to AWS Amplify Hosting (manual deployment, no Git connection needed).
# Usage: scripts/deploy-web.sh        (REGION, APP_NAME, VITE_API_BASE optional)
set -euo pipefail

REGION="${REGION:-ap-southeast-2}"
APP_NAME="${APP_NAME:-balamitra}"
BRANCH="${BRANCH:-main}"
AWS="${AWS:-aws}"
command -v "$AWS" >/dev/null || AWS="/c/Program Files/Amazon/AWSCLIV2/aws.exe"
PY="${PY:-python3}"; "$PY" -c "" >/dev/null 2>&1 || PY=python   # python3 may be a Windows Store stub

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/web"
npm run build

APP_ID="$("$AWS" amplify list-apps --region "$REGION" --query "apps[?name=='$APP_NAME'].appId | [0]" --output text | tr -d '\r')"

# Keep the previous build's hashed files: a phone that still has the old page cached
# would otherwise get a 404 for its stylesheet and show the page unstyled.
if [ -n "$APP_ID" ] && [ "$APP_ID" != "None" ]; then
  LIVE="https://$BRANCH.$APP_ID.amplifyapp.com"
  for a in $(curl -s "$LIVE/" | grep -o '/assets/[A-Za-z0-9._-]*' | sort -u); do
    [ -f "dist$a" ] || curl -sf "$LIVE$a" -o "dist$a" || true
  done
fi

ZIP="$(mktemp -d)/web.zip"
# Zip with forward-slash paths (Amplify requires them).
"$PY" - "$ROOT/web/dist" "$ZIP" <<'EOF'
import os, sys, zipfile
src, dst = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as z:
    for base, _, files in os.walk(src):
        for f in files:
            full = os.path.join(base, f)
            z.write(full, os.path.relpath(full, src).replace(os.sep, "/"))
EOF

if [ -z "$APP_ID" ] || [ "$APP_ID" = "None" ]; then
  APP_ID="$("$AWS" amplify create-app --region "$REGION" --name "$APP_NAME" --platform WEB \
    --tags project=balamitra \
    --custom-rules '[{"source":"/<*>","target":"/index.html","status":"404-200"}]' \
    --query app.appId --output text)"
  echo "Created Amplify app $APP_ID"
fi
# Browsers must re-check the page on every visit, so they never pair an old page with new files.
"$AWS" amplify update-app --region "$REGION" --app-id "$APP_ID" --custom-headers "$(printf '%s\n' \
  'customHeaders:' \
  "  - pattern: '**'" \
  '    headers:' \
  '      - key: Cache-Control' \
  '        value: no-cache')" >/dev/null

if ! "$AWS" amplify get-branch --region "$REGION" --app-id "$APP_ID" --branch-name "$BRANCH" >/dev/null 2>&1; then
  "$AWS" amplify create-branch --region "$REGION" --app-id "$APP_ID" --branch-name "$BRANCH" --stage PRODUCTION >/dev/null
fi

read -r JOB_ID UPLOAD_URL < <("$AWS" amplify create-deployment --region "$REGION" --app-id "$APP_ID" \
  --branch-name "$BRANCH" --query "[jobId,zipUploadUrl]" --output text | tr -d '\r')
curl -sS --fail -X PUT -H "Content-Type: application/zip" --data-binary "@$ZIP" "$UPLOAD_URL"
"$AWS" amplify start-deployment --region "$REGION" --app-id "$APP_ID" --branch-name "$BRANCH" --job-id "$JOB_ID" >/dev/null

for _ in $(seq 1 30); do
  STATUS="$("$AWS" amplify get-job --region "$REGION" --app-id "$APP_ID" --branch-name "$BRANCH" --job-id "$JOB_ID" \
    --query job.summary.status --output text | tr -d '\r')"
  [ "$STATUS" = "SUCCEED" ] || [ "$STATUS" = "FAILED" ] && break
  sleep 4
done
echo "Deployment $JOB_ID: $STATUS"
echo "Live URL: https://$BRANCH.$APP_ID.amplifyapp.com"
