# Metal Slug Anthology (Android)

Launcher for Metal Slug Anthology (PS2): the ARMSX2 Android app (built from source at a pinned commit) with a minimal boot launcher; ISO and PS2 BIOS come from the user. Owner: TwentySeven. Talk in Indonesian.

## Layout
- `launcher/armsx2/` Java sources copied into the ARMSX2 Android app at build time (package `com.armsx2.msa`)
  - `MsaBootActivity` launcher: storage permission, ISO and BIOS pick, pins the data folder, starts `com.armsx2.Main`; also hooks `MsaCrash` and lifecycle notes into the Application
  - `MsaCrash` writes `/sdcard/MetalSlugAnthology/msacrash.log` (Java crashes, plus native crash / ANR / killed-by-system from `ApplicationExitInfo` on Android 11+, and lifecycle notes)
  - `MsaFileBrowser` simple file and folder picker
- `scripts/apply_armsx2.sh` patches the ARMSX2 source (manifest, icon, application hook, menu trimming); every patch fails the build if its anchor is missing
- `.github/workflows/build.yml` clones ARMSX2 at a pinned commit and builds on every push to `main`; APK name follows `VERSION`

## Rules
- No comments in code. Java without lambdas or try-with-resources (old Gradle, Java 11).
- Revisions: send only changed files, whole, in a zip with repo-relative paths.
- Give a one-line English commit message (single `-m`, no Co-Authored-By); it becomes the build name.
- Say what was not compiled or tested.
- After every update, give the Termux commands in one block, ready to paste, with the real zip name, changed files and commit message:
  ```
  cd ~/msa
  unzip -o /sdcard/Download/<zip name>.zip
  git add <changed files>
  git commit -m "<message>"
  git push
  ```

## Facts
- Game runs on Android, user pushes from Termux (`~/msa`).
- Emulator logs: app external files dir `logs/` (ARMSX2 `session.log`); crash log: `/sdcard/MetalSlugAnthology/msacrash.log` (falls back to the app's external files dir if /sdcard is not writable; rotates to `.old` at 512 KB)
- Data folder is pinned to `/sdcard/MetalSlugAnthology/data`; the ARMSX2 core settings live there.

## Working agreement
- Do the tasks one at a time (save quota), then wait for the user to test.
- After every change or bug fix, update this file (task status and changelog) and ship it in the zip.

## Tasks (requested 2026-12-21, in this order)
1. [fixed, untested] Force close after floating window then reopening. Game must resume.
2. [done, untested] Remove the big movement box (`ZONE`, "Area Gerak") from overlay and editor. Set `DEF_V[ZONE]` false and also ignore saved `layout2` values, or remove `ZONE`.
3. [done, untested] Option to turn off vibration when touching buttons (RetroArch `vibrate_on_keypress`, `input_overlay_vibrate_on_keypress` / haptic keys; verify names in 1.22.2). Live toggle in the options panel, tab Tombol.
4. [done, untested] Press animation on touch buttons: pressed button brightens (`alpha_mod`, per-button `btn_N.png`) and shrinks to 86% (patch in `input_overlay_post_poll`). Sticks keep their moving knob; Options has no animation.
5. [done, untested] Edit button layout in game, over the running game: `MsaEditor` view (shared with `MsaControlsActivity`) shown as a panel window; the RetroArch overlay is hidden with opacity 0 while editing. The game process saves the layout with `saveFromGame`.
6. [done, untested] No opening logo from the app: the splash is a plain black view and the 1.2 s delay only applies when an old `:game` process was killed. `FAST_BOOT` stays on. The game's own intro stays; the Android 12+ system icon splash is not removed.
7. [done, untested] First launch already in landscape. `onCreate` and the manifest block use `sensorLandscape`; the menu is two columns (left: logo and MAIN, right: setup or tabs).
8. [done, untested] Remove the "Geser gambar" (shift) feature.
9. [done, untested] "Potong tepi" must fill the whole screen: stretch the picture top and bottom so the intro screens (SNK Playmore etc.) have no black bars. Auto mode fails: log shows `autofit atas=0.046 bawah=0.861` measured, then `meleset` for both y origins and `menyerah`. Bars are uneven (about 50 px top, 150 px bottom on 2400x1080), so a symmetric percent crop cannot work. Idea: viewport height 1325, top edge at -61 (mind that `custom_viewport_y` counts from the bottom).

## Plan B: switch the base from RetroArch to the ARMSX2 Android app (requested 2026-12-21, batch 2)
Goal: the app manages and launches Metal Slug Anthology, it is not an emulator front end; must run smoothly on other phones too. Do one stage at a time and wait for the user to test.

Findings (ARMSX2 source, `platforms/android`):
- The native engine is built from source by Gradle/NDK (`app/src/main/cpp`, JNI class `kr.co.iefriends.pcsx2.NativeApp`); there is no prebuilt core in the repo, so CI must clone ARMSX2 at a pinned commit and patch it (same idea as `apply.sh` does for RetroArch). Expect a long first build; keep `timeout-minutes` high and cache ccache/Gradle.
- Already in ARMSX2: pause overlay in `MainActivityRuntime.onPause` (this is the pause menu in the user's second screenshot, so leaving to the floating window and coming back lands on Pause with Resume), touch controls with saved profiles (`TouchControls.kt`, `TouchControlsOverlay.kt`), pressed sprites plus scale on press, analog sticks, renderer and upscale tabs (`RendererTab.kt`).
- So the three overlay bugs (analog not visible, layout not saved, press animation not resetting) belong to the RetroArch overlay patch in `inject_launcher.py` and are expected to disappear with the swap; do not spend effort patching them in the old code. "Potong tepi" (`MsaAutoFit`) goes away with it.
- Suspect for the old force close: `MsaGameActivity.onDestroy` calls `Process.killProcess`, so any activity destroy (for example a resize into a floating window) kills the `:game` process. `msacrash.log` breadcrumbs will confirm.

Stages:
1. [done, untested] `MsaCrash` and `msacrash.log` (works on the old base and is portable to the new one).
2. [done, untested] `scripts/apply_armsx2.sh` + new `build.yml`: clone ARMSX2 at a pinned commit, set applicationId `com.twsvn.msanthology`, name, icon, version from `VERSION`; boot straight into the saved ISO with the pause-on-return behaviour; ISO/BIOS setup screen reduced to the minimum; hook `MsaCrash` into the new Application.
3. [done, untested] Trim settings to the essentials: renderer (Vulkan/OpenGL/Software), upscale, aspect ratio, FPS counter, fast boot, touch controls editor, vibration toggle. Drop remote play, achievements, USB/EyeToy, arcade, Discord, patches UI.
4. [done, untested] Delete the RetroArch parts: `launcher/msa/*` (except `MsaCrash`), `scripts/inject_launcher.py`, `scripts/apply.sh`, `overlay/`, `tools/make_overlay.py`, `core/armsx2_libretro_android.so`.

## Touch controls (requested 2026-12-22)
`scripts/patch_controls.py` (run by `apply_armsx2.sh`). Square = fire, Circle = bomb, Cross = jump, Triangle = weapon switch, R1 = alt fire.
1. [done, untested] Art from `controls/` for the face buttons, R1, D-pad arms and sticks. `dpad_base` is unused.
2. [done, untested] Default layout: L1 L2 R1 R2, D-pad, Select, Start, Pause, four face buttons. L3, R3 and both sticks hidden. Pause in line with Select and Start. Saved layouts keep the old positions until Reset then Save in the editor.
3. [done, untested] Editor chip "Gabung Aksi": move and resize the four face buttons together.

## Menu and orientation (requested 2026-12-22)
`scripts/patch_ui.py`: `launcher/menu/MsaPauseMenu.kt` replaces the ARMSX2 pause menu; emulation orientation forced to sensor landscape. The Settings screen is still ARMSX2's. [done, untested]

## Changelog
- 2026-12-22: 0.11.0 own settings page inside the pause menu (renderer, resolution, screen, button opacity, vibration, FPS); "Lanjutan" still opens the ARMSX2 screen. Not compiled or tested.
- 2026-12-22: 0.10.0 own pause menu and forced landscape. Patch run against the pinned source; Gradle build not run.
- 2026-12-22: 0.9.0 touch controls (tasks above). Patch script run against the pinned ARMSX2 source; Gradle build not run.
- 2026-12-22: added `controls/` PNGs (256 px, `dpad_base` 768 px). Not wired into the app yet.
- 2026-12-22: stage 3b (0.8.0). `apply_armsx2.sh` trims inside the kept tabs with `drop_stmt`, which removes a call and its trailing lambda and fails the build if the call is missing or the removed block is unbalanced. Removed: Renderer display effects, overlay art, blending advanced; Performance advanced speedhacks; Advanced display fixes, software fixes, GameDB section, recompiler, memory, PINE; Audio microphone; Controls macros, arcade, gyro, USB devices, gesture, pad profiles; in-game menu texture packs, patches, skins, hotkeys, controller preview, recompiler card. Kept: Renderer display/resolution and textures/filtering, speedhacks, upscaling and hardware fixes, GameDB fixes (fast boot), analog sticks, button mapping, rumble, on-screen controls. Per-button Hide/Show already exists in ARMSX2 (touch editor, select a button, chip Hide). Patch script run against the ARMSX2 source with a brace balance check; Gradle build not run.
- 2026-12-22: plan B stage 4 (0.7.0). Removed the RetroArch launcher (`launcher/msa/*`), `scripts/apply.sh`, `scripts/inject_launcher.py`, `overlay/`, `tools/make_overlay.py` and `core/armsx2_libretro_android.so`. `MsaCrash` and `MsaFileBrowser` moved to `launcher/armsx2/` with package `com.armsx2.msa`; `apply_armsx2.sh` copies every file there. README rewritten for the ARMSX2 base. Tasks 1 to 9 above belonged to the RetroArch overlay and are closed by the swap. Patch script run against the ARMSX2 source only; Gradle build not run.
- 2026-12-22: plan B stage 3 (0.6.0). `apply_armsx2.sh` now also: removes drawer rows (achievements, boot BIOS, launch file, setup, BIOS manager, patches, textures, arcade, news, friends, remote play, underclocking, about, links, bug report) and the whole about section; settings tabs kept are Performance, Graphics, Audio, Controls, On-Screen, Advanced (default tab Graphics); hides the in-game Achievements tab and the Friends/remote-play header button (code stays, only unreachable from UI). `MsaBootActivity` sets pref `systemDir` to `/sdcard/MetalSlugAnthology/data` before the first launch (saves survive uninstall) and a long-press app shortcut "Ganti ISO / BIOS" reopens its setup screen. Not trimmed inside the kept tabs. Patch script run against the ARMSX2 source only; Gradle build not run.
- 2026-12-21: plan B stage 2 (0.5.0). `build.yml` now builds ARMSX2 pinned at `cfc31261f047a79147de508d16b574cca1b7b891` (`assembleGithubRelease`). New `launcher/armsx2/MsaBootActivity.java` (ISO + BIOS setup, then starts `com.armsx2.Main` with extra `path`; ARMSX2 `adoptPreparedSetup` skips its wizard) and `scripts/apply_armsx2.sh`, which reuses `launcher/msa/MsaCrash.java` and `MsaFileBrowser.java` (stage 4 must keep or move both). Signing key is kept in the Actions cache (`msa-debug-keystore-v1`), lost if unused for 7 days. Old 0.4.x must be uninstalled first. Saves live in app-private storage. No way to change the ISO once set, except clearing app data. The script was run against the ARMSX2 source; Gradle build not run.
- 2026-12-21: plan B stage 1. New `launcher/msa/MsaCrash.java` and hooks in `MsaGameActivity` (`onCreate`, focus change, `onDestroy`) and `MsaLauncherActivity.onCreate`. Native crashes show as printable strings pulled from the system trace (library and function names), not a full tombstone. `javac` was not available here: only brace and paren balance was checked. Not compiled or tested.
- 2026-12-21: removed FinalBurn Neo and the first-start engine choice (0.4.2). Back to PS2 only: setup steps are storage, ISO, BIOS folder; Sistem tab has no Mesin row; CI no longer downloads the FBNeo core and fails if the ARMSX2 core is missing. Prefs `engine` and `rom` are no longer read (old values ignored). Not compiled or tested.
- 2026-12-21: task 1. Cause: after the surface is recreated, RetroArch reused the cached Vulkan context and skipped `context_reset`, so the core kept stale pointers (SIGBUS/SIGSEGV in `armsx2_libretro_android.so`). Fix: `msa_apply` in `scripts/inject_launcher.py` forces `hw_render.cache_context = false`. Not compiled or tested.
- 2026-12-21: task 2. Removed `ZONE` from `MsaLayout` and `MsaControlsActivity` (`COUNT` is now 16; an old saved `layout2` entry 16 is ignored on load). Not compiled or tested.
- 2026-12-21: task 3. Pref `vibrate` (default on) writes `vibrate_on_keypress`; toggle in launcher tab Kontrol and in-game tab Tombol, applied live through `msa_apply_one`. Log confirms the vibration is RetroArch haptic feedback. Not compiled or tested; if the build fails in `runloop.c`, check the field name `settings->bools.vibrate_on_keypress`.
- 2026-12-21: task 4. `MsaLayout.writeOverlay` writes one PNG per button; `inject_launcher.py` patches the pressed geometry and stops the build with an ERROR if the anchor is not found. RetroArch source was not available, so field names (`touch_mask`, `image.width`, `mod_x`) are unverified. Not compiled or tested.
- 2026-12-21: task 5. New `launcher/msa/MsaEditor.java` with Simpan and Batal; no separate activity from the game, so no return to the first menu. Not compiled or tested.
- 2026-12-21: task 6. Changed `MsaLauncherActivity.showSplash` and `playLater`. Not compiled or tested.
- 2026-12-21: task 7. Launcher locked to `sensorLandscape` and `buildUi` rearranged into two columns. Not compiled or tested.
- 2026-12-21: task 8. Removed `SHIFT` from `MsaPrefs`, `MsaVideo.frontend`, `MsaLauncherActivity` and `MsaGameActivity`; an old saved `shift` pref is ignored. Not compiled or tested.
- 2026-12-21: task 9. Likely cause: negative custom viewport fails on Vulkan. Crop now remaps texture Y in the generated shader (`applyShader`, shared with sharpness); viewport stays full screen. `MsaAutoFit` reports offset and span. The shader is reapplied after the surface is recreated. GLSL y direction is unverified (auto mode flips it if wrong). Not compiled or tested.
- 2026-12-21: dual engine (0.4.1). Both cores are bundled in the APK; first start asks which engine to use. Setup steps: engine, storage, then ROM (fbneo) or ISO and BIOS folder (ps2). Prefs: `engine`, `rom` (old `.zip` in `iso` is still read as ROM). PS2-only rows (Resolusi, Lewati logo PS2, Anti aliasing) and `armsx2_*` live options only show for `ps2`; `video_driver` is only written for `fbneo`. CI keeps `armsx2_libretro_android.so` and only replaces the FBNeo core. Not compiled or tested.
- 2026-12-21: FBNeo step 1. Core switched to FinalBurn Neo, setup now asks for a Neo Geo ROM zip with `neogeo.zip` beside it, `video_driver` follows the Renderer setting, PS2-only options removed, version 0.4.0. Not compiled or tested.
