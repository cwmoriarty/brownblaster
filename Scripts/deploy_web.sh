#!/usr/bin/env bash
# Deploy BrownBlaster web app to https://brownblaster.cwmoriarty.com via cwmoriarty/brownblaster-web GitHub Pages.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

cp -R "$ROOT/web/." "$TMP_DIR/"
printf "brownblaster.cwmoriarty.com\n" > "$TMP_DIR/CNAME"
touch "$TMP_DIR/.nojekyll"

cd "$TMP_DIR"
git init -b main
git add -A
git commit -m "Deploy BrownBlaster web app to brownblaster.cwmoriarty.com"
git remote add origin "https://github.com/cwmoriarty/brownblaster-web.git"
git push --force origin main

echo "Deployed to https://brownblaster.cwmoriarty.com (and https://cwmoriarty.github.io/brownblaster-web/)"
