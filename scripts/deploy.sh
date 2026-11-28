#!/usr/bin/env bash
# Deploy the Balamitra backend (SAM) with short-lived credentials from `aws login`.
# Usage: scripts/deploy.sh [extra sam deploy args]
#   REGION=ap-southeast-2 MODEL_ID=google.gemma-3-27b-it ALLOWED_ORIGIN=https://... scripts/deploy.sh
set -euo pipefail

REGION="${REGION:-ap-southeast-2}"   # Free plan projects for India are placed in Sydney
STACK="${STACK:-balamitra-backend}"
MODEL_ID="${MODEL_ID:-google.gemma-3-27b-it}"
ALLOWED_ORIGIN="${ALLOWED_ORIGIN:-https://main.d2h4jjnb2ynnns.amplifyapp.com}"
ALARM_EMAIL="${ALARM_EMAIL:-}"

AWS="${AWS:-aws}"
SAM="${SAM:-sam}"
command -v "$AWS" >/dev/null || AWS="/c/Program Files/Amazon/AWSCLIV2/aws.exe"
command -v "$SAM" >/dev/null || SAM="/c/Program Files/Amazon/AWSSAMCLI/bin/sam.cmd"

# Credentials stay in this process's environment only (never written to disk).
if ! "$AWS" sts get-caller-identity >/dev/null 2>&1; then
  echo "Not signed in. Run: aws login --region $REGION" >&2; exit 1
fi
eval "$("$AWS" configure export-credentials --format env | tr -d '\r')"
export AWS_DEFAULT_REGION="$REGION" SAM_CLI_TELEMETRY=0

PARAMS=("BedrockModelId=$MODEL_ID" "AllowedOrigin=$ALLOWED_ORIGIN")
[ -n "$ALARM_EMAIL" ] && PARAMS+=("AlarmEmail=$ALARM_EMAIL")

cd "$(dirname "$0")/../backend"
"$SAM" validate --lint
"$SAM" deploy \
  --stack-name "$STACK" \
  --region "$REGION" \
  --resolve-s3 \
  --capabilities CAPABILITY_IAM \
  --no-fail-on-empty-changeset \
  --tags project=balamitra \
  --parameter-overrides "${PARAMS[@]}" \
  "$@"

"$AWS" cloudformation describe-stacks --stack-name "$STACK" --region "$REGION" \
  --query "Stacks[0].Outputs" --output table
