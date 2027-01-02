#!/usr/bin/env bash
# Update the public TestFlight enrollment URL on the gh-pages splash page and push.
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 https://testflight.apple.com/join/XXXXXXXX" >&2
  exit 1
fi

TF_URL="$1"
if [[ ! "$TF_URL" =~ ^https://testflight\.apple\.com/join/[A-Za-z0-9]+$ ]]; then
  echo "Invalid TestFlight URL: $TF_URL" >&2
  echo "Expected format: https://testflight.apple.com/join/XXXXXXXX" >&2
  exit 1
fi
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MAIN_SHA="$(git -C "$ROOT" rev-parse HEAD)"
MAIN_DATE="$(git -C "$ROOT" log -1 --format="%cd" --date=format:"%Y-%m-%d %H:%M")"

TMP_WORKTREE="$(mktemp -d)"
cleanup() {
  git -C "$ROOT" worktree remove --force "$TMP_WORKTREE" >/dev/null 2>&1 || rm -rf "$TMP_WORKTREE"
}
trap cleanup EXIT

git -C "$ROOT" worktree add "$TMP_WORKTREE" gh-pages

python3 - "$TMP_WORKTREE/index.html" "$TF_URL" "$MAIN_SHA" "$MAIN_DATE" <<'PY'
import html as html_mod, json, re, sys
path, tf_url, sha, dt = sys.argv[1:]
js_url = json.dumps(tf_url)
attr_url = html_mod.escape(tf_url, quote=True)
attr_sha = html_mod.escape(sha, quote=True)
text_dt = html_mod.escape(dt)
html = open(path, "r", encoding="utf-8").read()
html = re.sub(r'const TESTFLIGHT_URL = "[^"]*";', lambda _m: f'const TESTFLIGHT_URL = {js_url};', html)
html = re.sub(r'(id="primary-install-btn"[^>]*?)href="[^"]*"', lambda m: f'{m.group(1)}href="{attr_url}"', html)
html = re.sub(
    r'href="https://github\.com/cwmoriarty/brownblaster/commit/[0-9a-f]+"([^>]*)><span>Updated</span><span class="tabular">[^<]+</span>',
    lambda m: f'href="https://github.com/cwmoriarty/brownblaster/commit/{attr_sha}"{m.group(1)}><span>Updated</span><span class="tabular">{text_dt}</span>',
    html,
)
open(path, "w", encoding="utf-8").write(html)
PY

git -C "$TMP_WORKTREE" add index.html
git -C "$TMP_WORKTREE" commit -m "Set TestFlight public enrollment link"
git -C "$TMP_WORKTREE" push origin gh-pages
echo "Updated brownblaster.app TestFlight button to: $TF_URL"
