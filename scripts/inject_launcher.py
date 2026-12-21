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
        return '"' + (m.group(1) or "") + "MetalSlugAnthology" + (m.group(2) or "") + '"'

    c2 = re.sub(r'"(%s/)?RetroArch(/[^"\n]*)?"', redirect, c)
    unix.write_text(c2, encoding="utf-8", errors="surrogateescape")
    print("RetroArch folder redirected:", hits)

loop = ra / "runloop.c"
if loop.is_file():
    c = loop.read_text(encoding="utf-8", errors="surrogateescape")
    if "msa_apply" not in c:
        native = r'''#include <jni.h>
#include <pthread.h>

static pthread_mutex_t msa_lock = PTHREAD_MUTEX_INITIALIZER;
static char msa_keys[48][48];
static char msa_vals[48][256];
static volatile int msa_count = 0;

JNIEXPORT void JNICALL Java_com_retroarch_msa_MsaGameActivity_nativeSet(
      JNIEnv *env, jclass cls, jstring key, jstring value)
{
   const char *k = (*env)->GetStringUTFChars(env, key, NULL);
   const char *v = (*env)->GetStringUTFChars(env, value, NULL);
   if (k && v)
   {
      int i;
      pthread_mutex_lock(&msa_lock);
      for (i = 0; i < msa_count; i++)
         if (!strcmp(msa_keys[i], k))
            break;
      if (i < 48)
      {
         snprintf(msa_keys[i], sizeof(msa_keys[i]), "%s", k);
         snprintf(msa_vals[i], sizeof(msa_vals[i]), "%s", v);
         if (i == msa_count)
            msa_count = i + 1;
      }
      pthread_mutex_unlock(&msa_lock);
   }
   if (k)
      (*env)->ReleaseStringUTFChars(env, key, k);
   if (v)
      (*env)->ReleaseStringUTFChars(env, value, v);
}

static void msa_apply_one(const char *k, const char *v)
{
   settings_t *settings = config_get_ptr();
   runloop_state_t *st  = runloop_state_get_ptr();
   bool on              = !strcmp(v, "true");

   if (!strncmp(k, "armsx2_", 7))
   {
      size_t i = 0;
      size_t j = 0;
      if (     st->core_options
            && core_option_manager_get_idx(st->core_options, k, &i)
            && core_option_manager_get_val_idx(st->core_options, i, v, &j))
         core_option_manager_set_val(st->core_options, i, j, false);
   }
   else if (!strcmp(k, "custom_viewport_x"))
      settings->video_vp_custom.x = atoi(v);
   else if (!strcmp(k, "custom_viewport_y"))
      settings->video_vp_custom.y = atoi(v);
   else if (!strcmp(k, "custom_viewport_width"))
      settings->video_vp_custom.width = atoi(v);
   else if (!strcmp(k, "custom_viewport_height"))
      settings->video_vp_custom.height = atoi(v);
   else if (!strcmp(k, "video_force_aspect"))
      settings->bools.video_force_aspect = on;
   else if (!strcmp(k, "video_aspect_ratio_auto"))
      settings->bools.video_aspect_ratio_auto = on;
   else if (!strcmp(k, "aspect_ratio_index"))
      settings->uints.video_aspect_ratio_idx = (unsigned)atoi(v);
   else if (!strcmp(k, "video_font_enable"))
      settings->bools.video_font_enable = on;
   else if (!strcmp(k, "fps_show"))
      settings->bools.video_fps_show = on;
   else if (!strcmp(k, "video_message_pos_x"))
      settings->floats.video_msg_pos_x = (float)atof(v);
   else if (!strcmp(k, "video_message_pos_y"))
      settings->floats.video_msg_pos_y = (float)atof(v);
   else if (!strcmp(k, "vibrate_on_keypress"))
      settings->bools.vibrate_on_keypress = on;
   else if (!strcmp(k, "msa_shader"))
   {
      video_driver_state_t *vs = video_state_get_ptr();
      if (vs->current_video && vs->current_video->set_shader)
         vs->current_video->set_shader(vs->data,
               strstr(v, ".slangp") || (!*v && vs->current_video->ident && !strcmp(vs->current_video->ident, "vulkan"))
                  ? RARCH_SHADER_SLANG : RARCH_SHADER_GLSL,
               *v ? v : NULL);
   }
   else if (!strcmp(k, "msa_overlay"))
      command_event(CMD_EVENT_OVERLAY_INIT, NULL);
   else if (!strcmp(k, "msa_state"))
      command_event(!strcmp(v, "save") ? CMD_EVENT_SAVE_STATE : CMD_EVENT_LOAD_STATE, NULL);
   else if (!strcmp(k, "input_overlay_opacity"))
   {
      settings->floats.input_overlay_opacity = (float)atof(v);
      command_event(CMD_EVENT_OVERLAY_SET_ALPHA_MOD, NULL);
   }
}

static void msa_apply(void)
{
   int i;
   video_state_get_ptr()->hw_render.cache_context = false;
   if (!msa_count)
      return;
   pthread_mutex_lock(&msa_lock);
   for (i = 0; i < msa_count; i++)
      msa_apply_one(msa_keys[i], msa_vals[i]);
   msa_count = 0;
   pthread_mutex_unlock(&msa_lock);
   video_driver_set_aspect_ratio();
   command_event(CMD_EVENT_VIDEO_APPLY_STATE_CHANGES, NULL);
}

'''
        m = re.search(r"^int runloop_iterate\(void\)\s*\{[ \t]*\n", c, re.M)
        if not m:
            print("ERROR: runloop_iterate tidak ditemukan di runloop.c")
            sys.exit(1)
        c = c[:m.start()] + native + c[m.start():m.end()] + "   msa_apply();\n" + c[m.end():]
        loop.write_text(c, encoding="utf-8", errors="surrogateescape")
        print("runloop.c patched")

anim = r'''if (     desc->image.width
             && desc->image.height
             && ol->iface->vertex_geom
             && desc->type != OVERLAY_TYPE_ANALOG_LEFT
             && desc->type != OVERLAY_TYPE_ANALOG_RIGHT)
      {
         float msa_s = desc->touch_mask ? 0.86f : 1.0f;
         ol->iface->vertex_geom(ol->iface_data, desc->image_index,
               desc->mod_x + desc->mod_w * (1.0f - msa_s) * 0.5f,
               desc->mod_y + desc->mod_h * (1.0f - msa_s) * 0.5f,
               desc->mod_w * msa_s,
               desc->mod_h * msa_s);
      }

      '''
done = False
for f in (ra / "input" / "input_driver.c", ra / "input" / "input_overlay.c"):
    if not f.is_file():
        continue
    c = f.read_text(encoding="utf-8", errors="surrogateescape")
    if "msa_s" in c:
        done = True
        break
    head = re.search(r"^(?:static\s+)?void\s+input_overlay_post_poll\s*\([^;{]*\)\s*\{", c, re.M)
    if not head:
        continue
    close = re.compile(r"^\}", re.M).search(c, head.end())
    call = re.compile(r"input_overlay_update_desc_geom\s*\(\s*ol\s*,\s*desc\s*\)\s*;").search(c, head.end(), close.start())
    if not call:
        continue
    f.write_text(c[:call.start()] + anim + c[call.start():], encoding="utf-8", errors="surrogateescape")
    print("button animation patched:", f.name)
    done = True
    break
if not done:
    sys.exit("ERROR: input_overlay_post_poll tidak cocok, animasi tombol gagal dipasang")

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
            '            android:screenOrientation="sensorLandscape"\n'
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
