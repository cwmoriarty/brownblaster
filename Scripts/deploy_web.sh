#!/usr/bin/env bash
# Deploy BrownBlaster32 / BraunPflaster web app to both:
#   - https://brownblaster.cwmoriarty.com (cwmoriarty/brownblaster-web)
#   - https://bp32.cwmoriarty.com         (cwmoriarty/bp32-web)
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

deploy_target() {
  local repo="$1"
  local cname="$2"
  local tmp_dir
  tmp_dir="$(mktemp -d)"

  cp -R "$ROOT/web/." "$tmp_dir/"
  printf "%s\n" "$cname" > "$tmp_dir/CNAME"
  touch "$tmp_dir/.nojekyll"

  (
    cd "$tmp_dir"
    git init -b main
    git add -A
    git commit -m "Deploy web app to $cname"
    git remote add origin "https://github.com/cwmoriarty/${repo}.git"
    git push --force origin main
  )
  rm -rf "$tmp_dir"
  echo "Deployed to https://${cname}"
}

deploy_target "brownblaster-web" "brownblaster.cwmoriarty.com"
deploy_target "bp32-web" "bp32.cwmoriarty.com"
