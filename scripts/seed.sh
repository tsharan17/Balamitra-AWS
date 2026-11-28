#!/usr/bin/env bash
# Seed the deployed stack with SYNTHETIC data:
#   1. regenerate data/synthetic/*.json (seeded, reproducible)
#   2. load centre aggregates into DynamoDB
# Demo users are created separately by scripts/create-demo-users.sh (prints passwords to your terminal only).
set -euo pipefail
REGION="${REGION:-ap-southeast-2}"
STACK="${STACK:-balamitra-backend}"
AWS="${AWS:-aws}"; command -v "$AWS" >/dev/null || AWS="/c/Program Files/Amazon/AWSCLIV2/aws.exe"
PY="${PY:-python3}"; "$PY" -c "" >/dev/null 2>&1 || PY=python   # python3 may be a Windows Store stub
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

eval "$("$AWS" configure export-credentials --format env | tr -d '\r')"
export AWS_DEFAULT_REGION="$REGION"
TABLE="$("$AWS" cloudformation describe-stacks --stack-name "$STACK" \
  --query "Stacks[0].Outputs[?OutputKey=='AggregatesTableName'].OutputValue" --output text | tr -d '\r')"

"$PY" "$ROOT/data/generate_synthetic.py"
"$PY" "$ROOT/scripts/seed_aggregates.py" "$TABLE"
