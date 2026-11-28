#!/usr/bin/env bash
# Create (or reset) one demo user per role in the Cognito user pool.
# Passwords are random, set permanently, and PRINTED TO THIS TERMINAL ONLY.
# Nothing is written to disk. Copy them into your private submission notes.
set -euo pipefail
REGION="${REGION:-ap-southeast-2}"
STACK="${STACK:-balamitra-backend}"
AWS="${AWS:-aws}"; command -v "$AWS" >/dev/null || AWS="/c/Program Files/Amazon/AWSCLIV2/aws.exe"
PY="${PY:-python3}"; "$PY" -c "" >/dev/null 2>&1 || PY=python   # python3 may be a Windows Store stub

POOL="$("$AWS" cloudformation describe-stacks --region "$REGION" --stack-name "$STACK" \
  --query "Stacks[0].Outputs[?OutputKey=='UserPoolId'].OutputValue" --output text | tr -d '\r')"

genpw() { "$PY" -c "import secrets,string;a=string.ascii_letters+string.digits;p=''.join(secrets.choice(a) for _ in range(14));print('Bm'+p+'7x')"; }

make_user() { # username group centre mandal
  local user="$1" group="$2" centre="$3" mandal="$4" pw
  pw="$(genpw | tr -d '\r')"
  if ! "$AWS" cognito-idp admin-get-user --region "$REGION" --user-pool-id "$POOL" --username "$user" >/dev/null 2>&1; then
    "$AWS" cognito-idp admin-create-user --region "$REGION" --user-pool-id "$POOL" --username "$user" \
      --message-action SUPPRESS \
      --user-attributes Name=custom:centre_id,Value="$centre" Name=custom:mandal,Value="$mandal" >/dev/null
  fi
  "$AWS" cognito-idp admin-set-user-password --region "$REGION" --user-pool-id "$POOL" --username "$user" \
    --password "$pw" --permanent
  "$AWS" cognito-idp admin-add-user-to-group --region "$REGION" --user-pool-id "$POOL" --username "$user" --group-name "$group"
  printf '  %-12s username: %-18s password: %s\n' "$group" "$user" "$pw"
}

echo "Demo users (synthetic data only) - copy these now, they are not saved anywhere:"
make_user demo-worker worker AWC-SHB-01 Shamshabad
make_user demo-supervisor supervisor AWC-SHB-01 Shamshabad
echo "Run this script again to reset both passwords."
