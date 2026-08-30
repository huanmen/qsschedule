#!/usr/bin/env bash
set -euo pipefail

repo_root="$(git rev-parse --show-toplevel)"
cd "$repo_root"

failed=0

if git ls-files | grep -Eiq '(^|/)(local\.properties|.*\.(apk|aab|jks|keystore|p12|pem|der|mht|mhtml)|1\.txt|google-services\.json)$'; then
  echo 'Tracked files include a local, credential, capture, signing, or build artifact.' >&2
  git ls-files | grep -Ei '(^|/)(local\.properties|.*\.(apk|aab|jks|keystore|p12|pem|der|mht|mhtml)|1\.txt|google-services\.json)$' >&2 || true
  failed=1
fi

secret_pattern='(ghp_[A-Za-z0-9]{36}|github_pat_[A-Za-z0-9_]{40,}|sk-[A-Za-z0-9_-]{24,}|AKIA[0-9A-Z]{16}|账号[：:][^;[:space:]]+;密码[：:])'
if matches="$(git grep -n -I -E "$secret_pattern" -- . ':!scripts/verify-repository.sh' 2>/dev/null || true)" && [[ -n "$matches" ]]; then
  echo 'Tracked text appears to contain a credential. Remove it before committing.' >&2
  echo "$matches" >&2
  failed=1
fi

if [[ "$failed" -ne 0 ]]; then
  exit 1
fi

echo 'Repository file and credential check passed.'
