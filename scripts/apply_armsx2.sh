#!/usr/bin/env bash
set -euo pipefail

SRC="${1:?usage: apply_armsx2.sh <armsx2-dir>}"
REPO_DIR="$(cd "$(dirname "$0")/.." && pwd)"

python3 - "$SRC" "$REPO_DIR" << 'PY'
import pathlib, re, shutil, sys

app = pathlib.Path(sys.argv[1]) / "platforms/android/app"
repo = pathlib.Path(sys.argv[2])
main = app / "src/main"

def fail(msg):
    sys.exit("ERROR: " + msg)

def patch(path, old, new):
    text = path.read_text(encoding="utf-8")
    if old not in text:
        fail("anchor tidak ditemukan di %s: %r" % (path.name, old))
    path.write_text(text.replace(old, new, 1), encoding="utf-8")

dest = main / "java/com/armsx2/msa"
dest.mkdir(parents=True, exist_ok=True)
shutil.copy(repo / "launcher/armsx2/MsaBootActivity.java", dest)
for name in ("MsaCrash.java", "MsaFileBrowser.java"):
    text = (repo / "launcher/msa" / name).read_text(encoding="utf-8")
    if "package com.retroarch.msa;" not in text:
        fail("package tidak ditemukan di " + name)
    (dest / name).write_text(text.replace("package com.retroarch.msa;", "package com.armsx2.msa;"), encoding="utf-8")

icon = repo / "branding/ic_launcher.png"
if not icon.is_file():
    fail("branding/ic_launcher.png tidak ada")
drawable = main / "res/drawable-nodpi"
drawable.mkdir(parents=True, exist_ok=True)
shutil.copy(icon, drawable / "msa_icon.png")

manifest = main / "AndroidManifest.xml"
text = manifest.read_text(encoding="utf-8")

def keep(m):
    block = m.group(0)
    if "android.intent.action.MAIN" in block or 'android:scheme="content"' in block:
        return ""
    return block

text, count = re.subn(r"[ \t]*<intent-filter>.*?</intent-filter>[ \t]*\n", keep, text, flags=re.S)
if count == 0 or "android.intent.action.MAIN" in text:
    fail("intent-filter lama gagal dihapus")
manifest.write_text(text, encoding="utf-8")

patch(manifest, 'android:icon="@mipmap/ic_launcher"', 'android:icon="@drawable/msa_icon"')
patch(manifest, 'android:roundIcon="@mipmap/ic_launcher_round"',
      'android:roundIcon="@drawable/msa_icon"\n        android:requestLegacyExternalStorage="true"')
patch(manifest, 'android:maxSdkVersion="28"', 'android:maxSdkVersion="29"')
patch(manifest, 'android:name=".Main"\n',
      'android:name=".Main"\n            android:screenOrientation="sensorLandscape"\n')
patch(manifest, '        <activity\n            android:name=".BootSplashActivity"',
      '        <activity\n'
      '            android:name="com.armsx2.msa.MsaBootActivity"\n'
      '            android:configChanges="keyboard|keyboardHidden|orientation|screenLayout|uiMode|screenSize|smallestScreenSize|density"\n'
      '            android:exported="true"\n'
      '            android:screenOrientation="sensorLandscape"\n'
      '            android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen">\n'
      '            <intent-filter>\n'
      '                <action android:name="android.intent.action.MAIN" />\n'
      '                <category android:name="android.intent.category.LAUNCHER" />\n'
      '                <category android:name="android.intent.category.GAME" />\n'
      '            </intent-filter>\n'
      '        </activity>\n\n'
      '        <activity\n            android:name=".BootSplashActivity"')

patch(main / "java/com/armsx2/Pasx2Application.kt", "\t\tinstallCrashLogging()\n",
      "\t\tinstallCrashLogging()\n\t\tcom.armsx2.msa.MsaBootActivity.hook(this)\n")
patch(app / "build.gradle.kts", 'buildConfigField("boolean", "IN_APP_UPDATER", "true")',
      'buildConfigField("boolean", "IN_APP_UPDATER", "false")')

print("apply_armsx2 selesai")
PY
