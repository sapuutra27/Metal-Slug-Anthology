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

python3 - "$GRADLE" << 'PY'
import pathlib, re, sys
p = pathlib.Path(sys.argv[1])
t = p.read_text(encoding="utf-8")

def raise_sdk(m):
    return m.group(1) + str(max(int(m.group(2)), 30))

t, n = re.subn(r"(\bcompileSdk(?:Version)?[ \t]*=?[ \t]*)(\d+)", raise_sdk, t)
p.write_text(t, encoding="utf-8")
print("compileSdk lines checked:", n)
PY

APP_VERSION="$(tr -d '[:space:]' < "$REPO_DIR/VERSION")"
[ -n "$APP_VERSION" ] || { echo "ERROR: VERSION file is empty"; exit 1; }

sed -i -E "s/^([[:space:]]*)(applicationIdSuffix|versionNameSuffix)/\1\/\/ \2/" "$GRADLE"

if grep -qE "^[[:space:]]*versionName([[:space:]]|=)" "$GRADLE"; then
  sed -i -E "s/^([[:space:]]*)versionName([[:space:]]|=).*/\1versionName \"$APP_VERSION\"/" "$GRADLE"
else
  sed -i -E "0,/defaultConfig[[:space:]]*\{/s//defaultConfig {\n        versionName \"$APP_VERSION\"/" "$GRADLE"
fi
grep -qE "versionName \"$APP_VERSION\"" "$GRADLE" || { echo "ERROR: versionName was not set"; exit 1; }

echo "== final id and version lines =="
grep -nE "applicationId|versionName|versionCode" "$GRADLE" || true


echo "== name references before =="
grep -rn --include=AndroidManifest.xml --include=strings.xml --include=build.gradle -E 'app_name|android:label' "$P" || true

CHANGED=0

while IFS= read -r f; do
  sed -i -E "s#(<string name=\"app_name\"[^>]*>)[^<]*(</string>)#\1$APP_NAME\2#" "$f"
  CHANGED=1
done < <(grep -rl --include=strings.xml 'name="app_name"' "$P" || true)

if grep -qE 'resValue[[:space:]]*\(?[[:space:]]*"string"[[:space:]]*,[[:space:]]*"app_name"' "$GRADLE"; then
  sed -i -E "s#(resValue[[:space:]]*\(?[[:space:]]*\"string\"[[:space:]]*,[[:space:]]*\"app_name\"[[:space:]]*,[[:space:]]*)\"[^\"]*\"#\1\"$APP_NAME\"#" "$GRADLE"
  CHANGED=1
fi

while IFS= read -r f; do
  sed -i -E "s#android:label=\"RetroArch[^\"]*\"#android:label=\"$APP_NAME\"#g" "$f"
  CHANGED=1
done < <(grep -rl --include=AndroidManifest.xml -E 'android:label="RetroArch' "$P" || true)

echo "== name references after =="
grep -rn --include=AndroidManifest.xml --include=strings.xml --include=build.gradle -E 'app_name|android:label' "$P" || true
[ "$CHANGED" = "1" ] || { echo "ERROR: app name not found in manifest, strings.xml or build.gradle"; exit 1; }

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

mkdir -p "$P/assets/msa" "$P/msa-res/drawable-nodpi"
cp -v "$REPO_DIR/assets/logo.png" "$P/assets/msa/logo.png"
if [ -f "$REPO_DIR/branding/ic_launcher.png" ]; then
  cp -v "$REPO_DIR/branding/ic_launcher.png" "$P/msa-res/drawable-nodpi/msa_icon.png"
  if ! grep -q "msa-res" "$GRADLE"; then
    printf "\nandroid {\n    sourceSets {\n        main {\n            res.srcDir 'msa-res'\n        }\n    }\n}\n" >> "$GRADLE"
  fi
fi

echo "== inject native launcher =="
python3 "$REPO_DIR/scripts/inject_launcher.py" "$RA_DIR" "$REPO_DIR"
echo "== MainMenuActivity.startRetroActivity (reference) =="
grep -rn --include=MainMenuActivity.java -A28 "void startRetroActivity" "$RA_DIR/pkg/android" | head -60 || true

echo "apply.sh done"
