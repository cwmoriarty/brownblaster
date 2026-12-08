#!/usr/bin/env bash
# Update the public TestFlight enrollment URL on the gh-pages splash page and push.
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 https://testflight.apple.com/join/XXXXXXXX" >&2
  exit 1
fi

TF_URL="$1"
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
import re, sys
path, tf_url, sha, dt = sys.argv[1:]
html = open(path, "r", encoding="utf-8").read()
html = re.sub(r'const TESTFLIGHT_URL = "[^"]*";', f'const TESTFLIGHT_URL = "{tf_url}";', html)
html = re.sub(r'id="primary-install-btn"([^>]*?)href="[^"]*"', f'id="primary-install-btn"\\1href="{tf_url}"', html)
html = re.sub(
    r'href="https://github\.com/cwmoriarty/brownblaster/commit/[0-9a-f]+"([^>]*)><span>Updated</span><span class="tabular">[^<]+</span>',
    f'href="https://github.com/cwmoriarty/brownblaster/commit/{sha}"\\1><span>Updated</span><span class="tabular">{dt}</span>',
    html,
)
open(path, "w", encoding="utf-8").write(html)
PY

git -C "$TMP_WORKTREE" add index.html
git -C "$TMP_WORKTREE" commit -m "Set TestFlight public enrollment link"
git -C "$TMP_WORKTREE" push origin gh-pages
echo "Updated brownblaster.app TestFlight button to: $TF_URL"
