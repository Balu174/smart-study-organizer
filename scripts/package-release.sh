#!/usr/bin/env bash
# Builds dist/smart-study-organizer-v1.0.0-source.zip from the files Git tracks (plus new, non-ignored files).
# Because .gitignore hides .env, node_modules, target, storage, logs and reports, none of those can enter the ZIP.
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="${1:-1.0.0}"
OUT="dist/smart-study-organizer-v${VERSION}-source.zip"
mkdir -p dist && rm -f "$OUT"
git ls-files -co --exclude-standard \
  | grep -Ev '^(backend/)?storage/|(^|/)(node_modules|target|dist|release|\.git|\.idea|\.vscode|playwright-report|test-results)/|(^|/)\.env$|(^|/)\.env\.[^/]*$|\.log$|\.DS_Store$|Thumbs\.db$' \
  | grep -v '^$' > dist/filelist.txt || true
# .env.example files are wanted (the pattern above removed them; add them back)
git ls-files -co --exclude-standard | grep -E '(^|/)\.env\.example$' >> dist/filelist.txt
sort -u dist/filelist.txt | zip -q -@ "$OUT"
rm dist/filelist.txt
echo "Created $OUT ($(du -h "$OUT" | cut -f1))"
