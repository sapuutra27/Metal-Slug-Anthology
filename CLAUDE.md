# Metal Slug Anthology (Android)

Launcher for one PS2 game: RetroArch `v1.22.2` + ARMSX2 core. Owner: TwentySeven. Talk in Indonesian.

## Layout
- `launcher/msa/` Java sources, injected into RetroArch at build time
  - `MsaLauncherActivity` setup, settings, writes RetroArch config, auto-starts the game
  - `MsaGameActivity` game screen (process `:game`), right-side options panel, live settings via `nativeSet`
  - `MsaLayout` draws the touch overlay PNG and cfg; `MsaControlsActivity` edits it
  - `MsaAutoFit` crops black bars (`custom_viewport_y` counts from the BOTTOM)
  - `MsaVideo`, `MsaPrefs`, `MsaFileBrowser`
- `scripts/apply.sh`, `scripts/inject_launcher.py` patch RetroArch (manifest, C code in `runloop.c`)
- `.github/workflows/build.yml` builds on every push to `main`; APK name follows `VERSION`

## Rules
- No comments in code. Java without lambdas or try-with-resources (old Gradle, Java 11).
- Revisions: send only changed files, whole, in a zip with repo-relative paths.
- Give a one-line English commit message (single `-m`, no Co-Authored-By); it becomes the build name.
- Say what was not compiled or tested.

## Facts
- Game runs on Android, user pushes from Termux (`~/msa`).
- Log: `/sdcard/MetalSlugAnthology/logs/MetalSlugAnthology.log`
- Renderer Vulkan fixes the blue tearing seen with OpenGL; it needs `.slang` shaders.
