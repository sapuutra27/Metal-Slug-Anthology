import pathlib, re, shutil, sys

main = pathlib.Path(sys.argv[1]) / "platforms/android/app/src/main"
art = pathlib.Path(sys.argv[2]) / "controls"

def fail(msg):
    sys.exit("ERROR: " + msg)

def sub(text, pattern, repl, count=1):
    text, n = re.subn(pattern, repl, text, flags=re.S | re.M)
    if n != count:
        fail("anchor tombol tidak cocok (%d, harus %d): %s" % (n, count, pattern))
    return text

def put(src, folder, name):
    if not (art / src).is_file():
        fail("gambar tidak ada: " + src)
    (main / "res" / folder).mkdir(parents=True, exist_ok=True)
    shutil.copy(art / src, main / "res" / folder / name)

for name in ("fire", "bomb", "jump", "weapon", "alt_fire"):
    put(name + ".png", "drawable-nodpi", "msa_%s.png" % name)
for name in ("up", "down", "left", "right"):
    put("DPAD/dpad_%s.png" % name, "drawable-nodpi", "msa_dpad_%s.png" % name)
put("ANALOG/analog_base.png", "drawable", "pad_stick_base.png")
put("ANALOG/analog_knob.png", "drawable", "pad_thumb.png")

touch = main / "java/com/armsx2/ui/touch"
overlay = touch / "TouchControlsOverlay.kt"
text = overlay.read_text(encoding="utf-8")

text = sub(text, r"TouchButtonId\.CIRCLE, TouchButtonId\.SQUARE -> false",
           "TouchButtonId.CIRCLE, TouchButtonId.SQUARE, TouchButtonId.CROSS,\n    TouchButtonId.TRIANGLE, TouchButtonId.R1 -> false")
for button, name in (("CROSS", "jump"), ("CIRCLE", "bomb"), ("SQUARE", "fire"), ("TRIANGLE", "weapon"), ("R1", "alt_fire")):
    text = sub(text, r"^    TouchButtonId\.%s +-> [^\n]*R\.drawable[^\n]*$" % button,
               "    TouchButtonId.%s -> R.drawable.msa_%s" % (button, name))

arms = """        listOf(
            Triple("up", Alignment.TopCenter, R.drawable.msa_dpad_up),
            Triple("down", Alignment.BottomCenter, R.drawable.msa_dpad_down),
            Triple("left", Alignment.CenterStart, R.drawable.msa_dpad_left),
            Triple("right", Alignment.CenterEnd, R.drawable.msa_dpad_right),
        ).forEach { (key, place, res) ->
            val down = when (key) {
                "up" -> shown.up
                "down" -> shown.down
                "left" -> shown.left
                else -> shown.right
            }
            Image(
                painter = skinPainter(key) ?: painterResource(res),
                contentDescription = str("touch.dpad.$key.description"),
                contentScale = ContentScale.Fit,
                alpha = opacity,
                colorFilter = if (down) ColorFilter.tint(Color(0xFFB0B0B0), BlendMode.Modulate) else null,
                modifier = Modifier
                    .align(place)
                    .fillMaxSize((0.36f - TouchControls.dpadSpacing.floatValue * 0.3f).coerceIn(0.24f, 0.36f))
                    .scale(if (down) 0.85f else 1f),
            )
        }
"""
text = sub(text, r"^        // Custom-skin arm overrides.*?(?=^        if \(edit\) EditAdornment\(cfg\.id\))", lambda m: arms)

chip = """            ToolbarChip(if (TouchControls.groupFace.value) "Gabung Aksi: On" else "Gabung Aksi: Off") {
                TouchControls.toggleGroupFace()
            }
"""
text = sub(text, r"^(            ToolbarChip\(str\(\"touch\.editor\.profiles\"\)\))", lambda m: chip + m.group(1))
overlay.write_text(text, encoding="utf-8")

controls = touch / "TouchControls.kt"
text = controls.read_text(encoding="utf-8")

group = """    val groupFace = mutableStateOf(false)

    fun toggleGroupFace() {
        groupFace.value = !groupFace.value
        MainActivityRuntime.prefs.edit { putBoolean("touch.msaGroupFace", groupFace.value) }
    }

    fun updateButton(id: TouchButtonId, transform: (TouchButtonCfg) -> TouchButtonCfg) {
        val current = activeLayout.value
        val old = current.buttons.firstOrNull { it.id == id } ?: return
        val new = transform(old)
        val moved = new.xFrac != old.xFrac || new.yFrac != old.yFrac || new.sizeDp != old.sizeDp
        if (!groupFace.value || id.kind != TouchButtonId.Kind.FACE || !moved) {
            activeLayout.value = current.copy(buttons = current.buttons.map { if (it.id == id) new else it })
            return
        }
        val faces = current.buttons.filter { it.id.kind == TouchButtonId.Kind.FACE }
        val cx = faces.map { it.xFrac }.average().toFloat()
        val cy = faces.map { it.yFrac }.average().toFloat()
        val ratio = (new.sizeDp / old.sizeDp).coerceIn(
            28f / faces.minOf { it.sizeDp }.coerceAtLeast(28f),
            220f / faces.maxOf { it.sizeDp }.coerceAtMost(220f),
        )
        val xs = faces.map { cx + (it.xFrac - cx) * ratio }
        val ys = faces.map { cy + (it.yFrac - cy) * ratio }
        var dx = new.xFrac - old.xFrac
        var dy = new.yFrac - old.yFrac
        dx = maxOf(0.02f - xs.min(), minOf(dx, 0.98f - xs.max()))
        dy = maxOf(0.02f - ys.min(), minOf(dy, 0.98f - ys.max()))
        activeLayout.value = current.copy(
            buttons = current.buttons.map {
                if (it.id.kind != TouchButtonId.Kind.FACE) it
                else (if (it.id == id) new else it).copy(
                    xFrac = (cx + (it.xFrac - cx) * ratio + dx).coerceIn(0.02f, 0.98f),
                    yFrac = (cy + (it.yFrac - cy) * ratio + dy).coerceIn(0.02f, 0.98f),
                    sizeDp = (it.sizeDp * ratio).coerceIn(28f, 220f),
                )
            }
        )
    }

"""
text = sub(text, r"^    fun updateButton\(id: TouchButtonId.*?^    }\n\n", lambda m: group)
text = sub(text, r"^(        faceMultiTouch\.value = MainActivityRuntime\.prefs\.getBoolean\(KEY_FACE_MULTI, true\)\n)",
           lambda m: m.group(1) + '        groupFace.value = MainActivityRuntime.prefs.getBoolean("touch.msaGroupFace", false)\n')
text = sub(text, r"PAUSE_DEFAULT_X = 0\.83f", "PAUSE_DEFAULT_X = 0.63f")
text = sub(text, r"PAUSE_DEFAULT_Y = 0\.055f", "PAUSE_DEFAULT_Y = 0.92f")

head, tail = text.split("fun default(): TouchLayout = TouchLayout(", 1)

def place(block, name, x, y, size, extra=""):
    return sub(block, r"TouchButtonCfg\(TouchButtonId\.%s, +[0-9.]+f, [0-9.]+f, [0-9.]+f\)" % name,
               "TouchButtonCfg(TouchButtonId.%s, %sf, %sf, %sf%s)" % (name, x, y, size, extra))

for name, x, y, size in (("DPAD", "0.14", "0.64", "180"), ("TRIANGLE", "0.86", "0.50", "66"),
                         ("SQUARE", "0.80", "0.65", "66"), ("CIRCLE", "0.92", "0.65", "66"),
                         ("CROSS", "0.86", "0.80", "66"), ("SELECT", "0.43", "0.92", "48"),
                         ("START", "0.53", "0.92", "48")):
    tail = place(tail, name, x, y, size)
for name, x, y, size in (("L_STICK", "0.28", "0.80", "130"), ("R_STICK", "0.72", "0.80", "130"),
                         ("L3", "0.18", "0.93", "42"), ("R3", "0.82", "0.93", "42")):
    tail = place(tail, name, x, y, size, ", enabled = false")
for name, x, y, size in (("L_STICK", "0.19", "0.62", "150"), ("R_STICK", "0.72", "0.81", "150"),
                         ("L3", "0.10", "0.94", "44"), ("R3", "0.90", "0.94", "44")):
    head = place(head, name, x, y, size, ", enabled = false")
head = sub(head, r"(TouchButtonCfg\(TouchButtonId\.START, [^\n]*\n)",
           lambda m: m.group(1) + "                TouchButtonCfg(TouchButtonId.PAUSE, 0.73f, 0.94f, 48f),\n")
controls.write_text(head + "fun default(): TouchLayout = TouchLayout(" + tail, encoding="utf-8")
print("patch_controls selesai")
