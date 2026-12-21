import pathlib
import re
import sys
import xml.dom.minidom

ra = pathlib.Path(sys.argv[1])
repo = pathlib.Path(sys.argv[2])
android = ra / "pkg" / "android"

found = [p for p in android.rglob("RetroActivityFuture.java")]
if not found:
    sys.exit("ERROR: RetroActivityFuture.java not found under " + str(android))
src = found[0]
pkg = None
for line in src.read_text(encoding="utf-8").splitlines():
    m = re.match(r"\s*package\s+([\w.]+)\s*;", line)
    if m:
        pkg = m.group(1)
        break
if not pkg:
    sys.exit("ERROR: package of RetroActivityFuture not found")
retro_cls = pkg + ".RetroActivityFuture"
root = src.parent
for _ in pkg.split("."):
    root = root.parent
dest = root / "com" / "retroarch" / "msa"
dest.mkdir(parents=True, exist_ok=True)

code = src.read_text(encoding="utf-8")
src.write_text(re.sub(r"\bfinal\s+(class\s+RetroActivityFuture\b)", r"\1", code), encoding="utf-8")

unix = ra / "frontend" / "drivers" / "platform_unix.c"
if unix.is_file():
    c = unix.read_text(encoding="utf-8", errors="surrogateescape")
    hits = 0

    def redirect(m):
        global hits
        near = c[max(0, m.start() - 200):m.start()]
        if "path" not in near and "dir" not in near:
            return m.group(0)
        hits += 1
        return '"' + (m.group(1) or "") + "MetalSlugAnthology/data" + (m.group(2) or "") + '"'

    c2 = re.sub(r'"(%s/)?RetroArch(/[^"\n]*)?"', redirect, c)
    unix.write_text(c2, encoding="utf-8", errors="surrogateescape")
    print("RetroArch folder redirected:", hits)

n = 0
for j in sorted((repo / "launcher" / "msa").glob("*.java")):
    text = j.read_text(encoding="utf-8").replace("__RETRO_ACTIVITY__", retro_cls)
    (dest / j.name).write_text(text, encoding="utf-8")
    n += 1
print("launcher java files:", n, "->", dest)
print("retro activity:", retro_cls)

manifests = []
for mf in android.rglob("AndroidManifest.xml"):
    if "build" in mf.parts:
        continue
    t = mf.read_text(encoding="utf-8")
    if "RetroActivityFuture" in t and "<application" in t:
        manifests.append(mf)
if not manifests:
    sys.exit("ERROR: manifest with RetroActivityFuture not found")

for mf in manifests:
    t = mf.read_text(encoding="utf-8")
    t = re.sub(r'[ \t]*<category\s+android:name="android\.intent\.category\.LAUNCHER"\s*/>[ \t]*\r?\n?', "", t)

    def fix_orientation(m):
        tag = m.group(0)
        if "android:screenOrientation" in tag:
            return re.sub(r'android:screenOrientation="[^"]*"', 'android:screenOrientation="sensorLandscape"', tag)
        return tag.replace("<activity", '<activity android:screenOrientation="sensorLandscape"', 1)

    t, k = re.subn(r'<activity(?![\w-])[^>]*android:name="[^"]*RetroActivityFuture"[^>]*>', fix_orientation, t, flags=re.S)
    if k == 0:
        sys.exit("ERROR: RetroActivityFuture activity tag not found in " + str(mf))

    if "com.retroarch.msa.MsaLauncherActivity" not in t:
        block = (
            '\n        <activity android:name="com.retroarch.msa.MsaLauncherActivity"\n'
            '            android:label="Metal Slug Anthology"\n'
            '            android:exported="true"\n'
            '            android:screenOrientation="portrait"\n'
            '            android:theme="@android:style/Theme.Material.NoActionBar">\n'
            '            <intent-filter>\n'
            '                <action android:name="android.intent.action.MAIN" />\n'
            '                <category android:name="android.intent.category.LAUNCHER" />\n'
            '            </intent-filter>\n'
            '        </activity>\n'
            '        <activity android:name="com.retroarch.msa.MsaControlsActivity"\n'
            '            android:label="Atur tombol"\n'
            '            android:exported="false"\n'
            '            android:screenOrientation="sensorLandscape"\n'
            '            android:theme="@android:style/Theme.Material.NoActionBar" />\n'
        )
        t = t.replace("</application>", block + "    </application>", 1)

    if (android / "phoenix" / "msa-res" / "drawable-nodpi" / "msa_icon.png").is_file():
        def fix_icon(m):
            tag = m.group(0)
            for attr in ("icon", "roundIcon"):
                value = 'android:%s="@drawable/msa_icon"' % attr
                tag, hit = re.subn(r'android:%s="[^"]*"' % attr, value, tag)
                if hit == 0:
                    tag = tag.replace("<application", "<application " + value, 1)
            return tag

        t = re.sub(r"<application\b[^>]*>", fix_icon, t, count=1, flags=re.S)

    perms = [
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
    ]
    add = ""
    for p in perms:
        if p not in t:
            add += '\n    <uses-permission android:name="%s" />' % p
    if add:
        t, c = re.subn(r"(<manifest\b[^>]*>)", lambda m: m.group(1) + add, t, count=1, flags=re.S)
        if c == 0:
            sys.exit("ERROR: <manifest> tag not found")

    try:
        xml.dom.minidom.parseString(t.encode("utf-8"))
    except Exception as e:
        lines = t.splitlines()
        print("ERROR: manifest hasil patch tidak valid:", e)
        m = re.search(r"line (\d+)", str(e))
        if m:
            ln = int(m.group(1))
            for i in range(max(0, ln - 4), min(len(lines), ln + 3)):
                print("%4d| %s" % (i + 1, lines[i]))
        sys.exit(1)
    dom = xml.dom.minidom.parseString(t.encode("utf-8"))
    names = [a.getAttribute("android:name") for a in dom.getElementsByTagName("activity")]
    if "com.retroarch.msa.MsaGameActivity" not in names:
        for activity in dom.getElementsByTagName("activity"):
            if not activity.getAttribute("android:name").endswith("RetroActivityFuture"):
                continue
            game = activity.cloneNode(True)
            for child in list(game.getElementsByTagName("intent-filter")):
                child.parentNode.removeChild(child)
            game.setAttribute("android:name", "com.retroarch.msa.MsaGameActivity")
            game.setAttribute("android:process", ":game")
            game.setAttribute("android:exported", "false")
            game.setAttribute("android:launchMode", "singleTop")
            activity.parentNode.appendChild(game)
            break
    t = dom.toxml("utf-8").decode("utf-8")
    mf.write_text(t, encoding="utf-8")
    print("manifest patched:", mf)
