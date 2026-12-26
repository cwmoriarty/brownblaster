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
  local app_name="$4"
  local short_name="$5"
  local tmp_dir
  tmp_dir="$(mktemp -d)"

  cp -R "$ROOT/web/." "$tmp_dir/"
  chmod 644 "$tmp_dir/og-image.png" "$tmp_dir/icon.png" 2>/dev/null || true
  printf "%s\n" "$cname" > "$tmp_dir/CNAME"
  printf "User-agent: *\nAllow: /\n" > "$tmp_dir/robots.txt"
  touch "$tmp_dir/.nojekyll"

  python3 - "$tmp_dir/index.html" "$tmp_dir/manifest.webmanifest" "$cname" "$og_title" "$app_name" "$short_name" <<'PY'
import json, sys
html_path, man_path, cname, title, app_name, short_name = sys.argv[1:7]
with open(html_path, "r") as f:
    html = f.read()
html = html.replace('content="./og-image.png"', f'content="https://{cname}/og-image.png"')
html = html.replace('content="BrownBlaster32 / BP32"', f'content="{title}"')
if 'rel="canonical"' not in html:
    html = html.replace('<meta property="og:type" content="website">', f'<link rel="canonical" href="https://{cname}/">\n  <meta property="og:type" content="website">\n  <meta property="og:url" content="https://{cname}/">')
elif 'property="og:url"' not in html:
    html = html.replace('<meta property="og:type" content="website">', f'<meta property="og:type" content="website">\n  <meta property="og:url" content="https://{cname}/">')
with open(html_path, "w") as f:
    f.write(html)

with open(man_path, "r") as f:
    manifest = json.load(f)
manifest["name"] = app_name
manifest["short_name"] = short_name
with open(man_path, "w") as f:
    json.dump(manifest, f, indent=2)
    f.write("\n")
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

deploy_target "brownblaster-web" "brownblaster.cwmoriarty.com" "BrownBlaster32 — 12-Band Brown Noise & BP32 Synth" "BrownBlaster32" "BrownBlaster"
deploy_target "bp32-web" "bp32.cwmoriarty.com" "BP32 — Vintage Synthesizer & 11 Studio FX" "BP32 Synth" "BP32"
