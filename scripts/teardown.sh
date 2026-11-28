#!/usr/bin/env bash
# Delete everything Balamitra created in AWS: the SAM stack (API, Lambdas, DynamoDB,
# Cognito, logs, alarms) and the Amplify app. Asks before deleting.
# Usage: scripts/teardown.sh            (REGION / STACK / AMPLIFY_APP_NAME can be overridden)
set -euo pipefail
REGION="${REGION:-ap-southeast-2}"
STACK="${STACK:-balamitra-backend}"
AMPLIFY_APP_NAME="${AMPLIFY_APP_NAME:-balamitra}"
AWS="${AWS:-aws}"; command -v "$AWS" >/dev/null || AWS="/c/Program Files/Amazon/AWSCLIV2/aws.exe"

if ! "$AWS" sts get-caller-identity >/dev/null 2>&1; then
  echo "Not signed in. Run: aws login --region $REGION" >&2; exit 1
fi

APP_ID="$("$AWS" amplify list-apps --region "$REGION" \
  --query "apps[?name=='$AMPLIFY_APP_NAME'].appId | [0]" --output text 2>/dev/null | tr -d '\r')"

echo "This will permanently delete, in $REGION:"
echo "  - CloudFormation stack '$STACK' (API, Lambdas, DynamoDB table and its data, Cognito users, logs, alarms)"
[ -n "$APP_ID" ] && [ "$APP_ID" != "None" ] && echo "  - Amplify app '$AMPLIFY_APP_NAME' ($APP_ID)"
read -r -p "Type DELETE to continue: " answer
[ "$answer" = "DELETE" ] || { echo "Cancelled."; exit 0; }

if [ -n "$APP_ID" ] && [ "$APP_ID" != "None" ]; then
  "$AWS" amplify delete-app --region "$REGION" --app-id "$APP_ID" >/dev/null
  echo "Amplify app deleted."
fi

"$AWS" cloudformation delete-stack --region "$REGION" --stack-name "$STACK"
echo "Waiting for the stack to be deleted..."
"$AWS" cloudformation wait stack-delete-complete --region "$REGION" --stack-name "$STACK"
echo "Stack deleted. The SAM artifacts bucket (aws-sam-cli-managed-default) is left in place; delete it from the S3 console if you no longer use SAM."
