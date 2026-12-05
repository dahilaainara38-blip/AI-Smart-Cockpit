#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUTPUT_DIR="$ROOT/dist"
STAGE_PARENT="$ROOT/.submission"
STAGE="$STAGE_PARENT/AI-Smart-Cockpit"
ARCHIVE="$OUTPUT_DIR/AI-Smart-Cockpit.zip"

mkdir -p "$OUTPUT_DIR"
rm -rf "$STAGE_PARENT"
mkdir -p "$STAGE"

rsync -a \
  --exclude='.git/' \
  --include='.env.example' \
  --exclude='.env' \
  --exclude='.env.*' \
  --exclude='.hallmark/' \
  --exclude='.firecrawl/' \
  --exclude='.dev/' \
  --exclude='.submission/' \
  --exclude='tmp/' \
  --exclude='artifacts/' \
  --exclude='.DS_Store' \
  --exclude='target/' \
  --exclude='dist/' \
  --exclude='frontend/node_modules/' \
  --exclude='frontend/dist/' \
  --exclude='output/SHA256SUMS' \
  --exclude='.venv/' \
  --exclude='__pycache__/' \
  --exclude='*.pyc' \
  "$ROOT/" "$STAGE/"

# The submission receives a safe local-demo environment, never the developer's
# real credentials.
cp "$ROOT/.env.example" "$STAGE/.env"

rm -f "$ARCHIVE"
(
  cd "$STAGE_PARENT"
  zip -qr "$ARCHIVE" AI-Smart-Cockpit
)

size_bytes="$(stat -f%z "$ARCHIVE" 2>/dev/null || stat -c%s "$ARCHIVE")"
if (( size_bytes > 200 * 1024 * 1024 )); then
  echo "提交包超过 200MB: $size_bytes bytes" >&2
  exit 1
fi

rm -rf "$STAGE_PARENT"
(
  cd "$ROOT"
  shasum -a 256 \
    "dist/AI-Smart-Cockpit.zip" \
    "output/pdf/AI-Smart-Cockpit-技术报告.pdf" \
    >"output/SHA256SUMS"
)
echo "提交包: $ARCHIVE"
echo "大小: $size_bytes bytes"
