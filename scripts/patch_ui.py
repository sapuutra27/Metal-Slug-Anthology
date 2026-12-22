import pathlib, re, shutil, sys

main = pathlib.Path(sys.argv[1]) / "platforms/android/app/src/main"
repo = pathlib.Path(sys.argv[2])
java = main / "java/com/armsx2"

def sub(path, pattern, repl):
    text = path.read_text(encoding="utf-8")
    text, n = re.subn(pattern, lambda m: repl, text, flags=re.S)
    if n != 1:
        sys.exit("ERROR: anchor tampilan tidak cocok di %s (%d): %s" % (path.name, n, pattern))
    path.write_text(text, encoding="utf-8")

(java / "msa").mkdir(parents=True, exist_ok=True)
shutil.copy(repo / "launcher/menu/MsaPauseMenu.kt", java / "msa")

sub(java / "ui/WindowImpl.kt",
    r"if \(com\.armsx2\.ui\.ps2\.Ps2Mode\.active\.value\) com\.armsx2\.ui\.ps2\.Ps2InGameMenu\(\)\s*else com\.armsx2\.ui\.emulation\.EmulationMenuScreen\(\)",
    "com.armsx2.msa.MsaPauseMenu()")
sub(java / "runtime/MainActivityRuntime.kt",
    r"val requested = when \(orientation\) \{.*?else -> ActivityInfo\.SCREEN_ORIENTATION_UNSPECIFIED\s*\}",
    "val requested = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE")
print("patch_ui selesai")
