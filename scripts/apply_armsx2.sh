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
sources = sorted((repo / "launcher/armsx2").glob("*.java"))
if not sources:
    fail("launcher/armsx2 kosong")
for src in sources:
    shutil.copy(src, dest)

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
      '            <meta-data android:name="android.app.shortcuts" android:resource="@xml/msa_shortcuts" />\n'
      '        </activity>\n\n'
      '        <activity\n            android:name=".BootSplashActivity"')

xml_dir = main / "res/xml"
xml_dir.mkdir(parents=True, exist_ok=True)
(xml_dir / "msa_shortcuts.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<shortcuts xmlns:android="http://schemas.android.com/apk/res/android">\n'
    '    <shortcut\n'
    '        android:shortcutId="msa_setup"\n'
    '        android:enabled="true"\n'
    '        android:icon="@drawable/msa_icon"\n'
    '        android:shortcutShortLabel="@string/msa_shortcut_setup"\n'
    '        android:shortcutLongLabel="@string/msa_shortcut_setup">\n'
    '        <intent\n'
    '            android:action="android.intent.action.MAIN"\n'
    '            android:targetPackage="com.twsvn.msanthology"\n'
    '            android:targetClass="com.armsx2.msa.MsaBootActivity">\n'
    '            <extra android:name="setup" android:value="true" />\n'
    '        </intent>\n'
    '    </shortcut>\n'
    '</shortcuts>\n', encoding="utf-8")
(main / "res/values/msa_strings.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n'
    '<resources>\n'
    '    <string name="msa_shortcut_setup">Ganti ISO / BIOS</string>\n'
    '</resources>\n', encoding="utf-8")

patch(main / "java/com/armsx2/Pasx2Application.kt", "\t\tinstallCrashLogging()\n",
      "\t\tinstallCrashLogging()\n\t\tcom.armsx2.msa.MsaBootActivity.hook(this)\n")
patch(app / "build.gradle.kts", 'buildConfigField("boolean", "IN_APP_UPDATER", "true")',
      'buildConfigField("boolean", "IN_APP_UPDATER", "false")')

def match_end(text, open_idx, open_c="(", close_c=")"):
    depth = 0
    i = open_idx
    in_str = False
    while i < len(text):
        c = text[i]
        if in_str:
            if c == "\\":
                i += 1
            elif c == '"':
                in_str = False
        elif c == '"':
            in_str = True
        elif c == open_c:
            depth += 1
        elif c == close_c:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    fail("tanda kurung tidak seimbang")

def drop_drawer(text, key):
    start = text.find('DrawerItem("%s"' % key)
    if start < 0:
        fail("DrawerItem tidak ditemukan: " + key)
    end = match_end(text, text.index("(", start))
    tail = end + 1
    if text[tail] == ",":
        tail += 1
    line_start = text.rfind("\n", 0, start) + 1
    if text[line_start:start].strip():
        fail("DrawerItem tidak di awal baris: " + key)
    return text[:line_start] + text[tail:].lstrip(" \t").lstrip("\n")

drawer = main / "java/com/armsx2/navigation/NavigationDrawer.kt"
text = drawer.read_text(encoding="utf-8")
for key in ("bios.boot.title", "ps2.mode", "action.launchGame", "ra.title", "games.overflow.setup",
            "setup.step.bios.title", "patches.dialog.patchesAndCheats", "renderer.section.texturePacks",
            "arcade.title", "about.discord", "about.github", "about.website", "news.title",
            "friends.title", "remoteplay.title", "underclock.title", "about.title", "bugreport.menu.title"):
    text = drop_drawer(text, key)
for old in ('        DrawerSection(str("about.section.header"), about, selected, onNavigate)\n'
            '        Spacer(Modifier.height(14.dp))\n'
            '        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))\n'
            '        Spacer(Modifier.height(14.dp))\n',):
    if old not in text:
        fail("seksi about drawer tidak ditemukan")
    text = text.replace(old, "", 1)
decl = text.find("val about = listOf(")
if decl < 0:
    fail("daftar about tidak ditemukan")
decl_end = match_end(text, text.index("(", decl)) + 1
decl_start = text.rfind("\n", 0, decl) + 1
text = text[:decl_start] + text[decl_end:].lstrip("\n")
drawer.write_text(text, encoding="utf-8")

screen = main / "java/com/armsx2/ui/settingshub/SettingsScreen.kt"
text = screen.read_text(encoding="utf-8")
for cat in ("General", "Info", "Hotkeys", "Skins", "Network", "Patches"):
    pattern = re.compile(r"^    SettingsSection\(SettingsCategory\.%s,.*\n" % cat, re.M)
    text, n = pattern.subn("", text, count=1)
    if n != 1:
        fail("SettingsSection tidak ditemukan: " + cat)
screen.write_text(text, encoding="utf-8")

route = main / "java/com/armsx2/navigation/AppRoute.kt"
patch(route, "val category: SettingsCategory = SettingsCategory.General,",
      "val category: SettingsCategory = SettingsCategory.Graphics,")

menu = main / "java/com/armsx2/ui/emulation/EmulationMenuScreen.kt"
text = menu.read_text(encoding="utf-8")
text, n = re.subn(r"(EmulationMenuTab\.entries)(\.forEach|\.associateWith)",
                  r"\1.filter { it != EmulationMenuTab.Achievements }\2", text)
if n != 3:
    fail("daftar tab menu in-game tidak cocok: %d" % n)
anchor = "        Spacer(Modifier.width(8.dp))\n        Surface(\n            onClick = onOpenFriends,"
start = text.find(anchor)
if start < 0:
    fail("tombol Friends tidak ditemukan")
surface = text.index("Surface(", start)
end = match_end(text, surface + len("Surface"))
rest = end + 1
while text[rest] in " \t":
    rest += 1
if text[rest] == "{":
    end = match_end(text, rest, "{", "}")
text = text[:start] + "        if (false) {\n" + text[start:end + 1] + "\n        }" + text[end + 1:]
menu.write_text(text, encoding="utf-8")

def drop_stmt(path, call, key=None):
    text = path.read_text(encoding="utf-8")
    head = re.escape(call) + (re.escape('(str("%s")' % key) if key else r"\(")
    m = re.search(r"(?m)^[ \t]*" + head, text)
    if not m:
        fail("pernyataan tidak ditemukan di %s: %s %s" % (path.name, call, key or ""))
    start = m.start()
    end = match_end(text, text.index("(", m.start()))
    rest = end + 1
    while text[rest] in " \t":
        rest += 1
    if text[rest] == "{":
        end = match_end(text, rest, "{", "}")
    chunk = text[start:end + 1]
    if chunk.count("{") != chunk.count("}") or chunk.count("(") != chunk.count(")"):
        fail("blok yang dihapus tidak seimbang: %s %s" % (call, key or ""))
    tail = end + 1
    if text[tail:tail + 1] == "\n":
        tail += 1
    path.write_text(text[:start] + text[tail:], encoding="utf-8")

ui = main / "java/com/armsx2/ui"
renderer = ui / "settings/RendererTab.kt"
for key in ("renderer.section.displayEffects", "renderer.section.overlayArt", "renderer.section.blendingAdvanced"):
    drop_stmt(renderer, "CollapsibleSection", key)
drop_stmt(ui / "settings/PerformanceTab.kt", "CollapsibleSection", "perf.advancedSpeedhacks.title")
fixes = ui / "settings/FixesTab.kt"
for key in ("fixes.section.display", "fixes.section.software"):
    drop_stmt(fixes, "CollapsibleSection", key)
for call in ("GameDbSection", "RecompilerSection", "MemorySection", "PineSection"):
    drop_stmt(fixes, call)
drop_stmt(ui / "settings/AudioTab.kt", "MicrophoneSection")
pad = ui / "settings/PadTab.kt"
for call in ("MacrosSection", "ArcadeControlsSection", "GyroSection", "UsbDeviceSection", "GestureControlSection"):
    drop_stmt(pad, call)
drop_stmt(pad, "CollapsibleSection", "pad.section.padProfiles")
menu = ui / "emulation/EmulationMenuScreen.kt"
for key in ("renderer.section.texturePacks", "patches.dialog.patchesAndCheats", "tab.skins", "tab.hotkeys", "pad.preview.title"):
    drop_stmt(menu, "CompactAction", key)
drop_stmt(menu, "SectionCard", "tab.recompiler")

print("apply_armsx2 selesai")
PY
python3 "$REPO_DIR/scripts/patch_controls.py" "$SRC" "$REPO_DIR"
python3 "$REPO_DIR/scripts/patch_ui.py" "$SRC" "$REPO_DIR"
