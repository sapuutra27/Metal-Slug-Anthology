#!/usr/bin/env bash
set -euo pipefail

RA_DIR="${1:?usage: apply.sh <retroarch-dir>}"
REPO_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PKG="com.twsvn.msanthology"
APP_NAME="Metal Slug Anthology"
P="$RA_DIR/pkg/android/phoenix"

[ -d "$P" ] || { echo "ERROR: $P not found"; exit 1; }

GRADLE="$P/build.gradle"

echo "== defaultConfig context =="
grep -n -A6 "defaultConfig" "$GRADLE" | head -20 || true
echo "== applicationId lines before =="
grep -n "applicationId" "$GRADLE" || true

if grep -qE "^[[:space:]]*applicationId[[:space:]]*=?[[:space:]]*['\"]" "$GRADLE"; then
  sed -i -E "s/^([[:space:]]*applicationId[[:space:]]*=?[[:space:]]*)['\"][^'\"]*['\"]/\1\"$PKG\"/" "$GRADLE"
else
  grep -qE "defaultConfig[[:space:]]*\{" "$GRADLE" || { echo "ERROR: defaultConfig block not found in build.gradle"; exit 1; }
  sed -i -E "0,/defaultConfig[[:space:]]*\{/s//defaultConfig {\n        applicationId \"$PKG\"/" "$GRADLE"
fi

echo "== applicationId lines after =="
grep -n "applicationId" "$GRADLE" || true
grep -qE "^[[:space:]]*applicationId[[:space:]]*=?[[:space:]]*\"$PKG\"" "$GRADLE" || { echo "ERROR: applicationId was not set"; exit 1; }

echo "== app_name before =="
grep -rn 'name="app_name"' "$P" --include=strings.xml || true
CHANGED=0
while IFS= read -r f; do
  sed -i -E "s#(<string name=\"app_name\"[^>]*>)[^<]*(</string>)#\1$APP_NAME\2#" "$f"
  CHANGED=1
done < <(grep -rl 'name="app_name"' "$P" --include=strings.xml)
echo "== app_name after =="
grep -rn 'name="app_name"' "$P" --include=strings.xml || true
[ "$CHANGED" = "1" ] || { echo "ERROR: app_name not found"; exit 1; }

mkdir -p "$P/assets/cores" "$P/assets/info" "$P/assets/overlays/msa"

shopt -s nullglob
CORES=("$REPO_DIR"/core/*.so)
[ ${#CORES[@]} -gt 0 ] || { echo "ERROR: put the arm64-v8a core (*.so) in core/"; exit 1; }
cp -v "${CORES[@]}" "$P/assets/cores/"
INFOS=("$REPO_DIR"/core/*.info)
[ ${#INFOS[@]} -gt 0 ] && cp -v "${INFOS[@]}" "$P/assets/info/"

cp -v "$REPO_DIR"/overlay/* "$P/assets/overlays/msa/"

if [ -f "$REPO_DIR/branding/ic_launcher.png" ]; then
  python3 - "$P" "$REPO_DIR/branding/ic_launcher.png" << 'PY'
import sys, pathlib
from PIL import Image
root, src = pathlib.Path(sys.argv[1]), sys.argv[2]
base = Image.open(src).convert("RGBA")
n = 0
for p in root.rglob("ic_launcher*.png"):
    try:
        w, h = Image.open(p).size
        base.resize((w, h), Image.LANCZOS).save(p)
        n += 1
    except Exception as e:
        print("skip", p, e)
print("icons replaced:", n)
PY
else
  echo "branding/ic_launcher.png not found, keeping default icon"
fi

echo "apply.sh done"
