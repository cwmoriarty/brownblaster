#!/usr/bin/env bash
# Deploy BrownBlaster32 / BP32 web app to both:
#   - https://brownblaster.cwmoriarty.com (cwmoriarty/brownblaster-web)
#   - https://bp32.cwmoriarty.com         (cwmoriarty/bp32-web)
# Tailors absolute og:url, og:image, and og:title per domain for reliable social cards.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"

deploy_target() {
  local repo="$1"
  local cname="$2"
  local og_title="$3"
  local tmp_dir
  tmp_dir="$(mktemp -d)"

  cp -R "$ROOT/web/." "$tmp_dir/"
  printf "%s\n" "$cname" > "$tmp_dir/CNAME"
  touch "$tmp_dir/.nojekyll"

  python3 - "$tmp_dir/index.html" "$cname" "$og_title" <<'PY'
import sys
path, cname, title = sys.argv[1], sys.argv[2], sys.argv[3]
with open(path, "r") as f:
    html = f.read()
html = html.replace('content="./og-image.png"', f'content="https://{cname}/og-image.png"')
html = html.replace('content="BrownBlaster32 / BP32"', f'content="{title}"')
if 'property="og:url"' not in html:
    html = html.replace('<meta property="og:type" content="website">', f'<meta property="og:type" content="website">\n  <meta property="og:url" content="https://{cname}/">')
with open(path, "w") as f:
    f.write(html)
PY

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

deploy_target "brownblaster-web" "brownblaster.cwmoriarty.com" "BrownBlaster32 — 12-Band Brown Noise & BP32 Synth"
deploy_target "bp32-web" "bp32.cwmoriarty.com" "BP32 — Hardware-Grade Web Synthesizer & 11 Studio FX"
