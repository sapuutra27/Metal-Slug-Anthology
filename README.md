<div align="center">

<img src="assets/logo.png" alt="Metal Slug Anthology" width="420">

<h1>Metal Slug Anthology</h1>

<h3>Native Android</h3>

A dedicated Android app for playing your own copy of **Metal Slug Anthology** (PlayStation 2). It opens straight into the game, with its own dark interface, PS2-style touch controls and graphics settings, and no emulator menus in the way.

![Platform](https://img.shields.io/badge/platform-Android%20arm64--v8a-3DDC84)
![Engine](https://img.shields.io/badge/engine-RetroArch%20%2B%20ARMSX2-E8761B)
![Status](https://img.shields.io/badge/status-work%20in%20progress-lightgrey)

</div>

---

> [!NOTE]
> This project does **not** include the game or a PS2 BIOS. You must provide the disc image and BIOS from your own legally acquired copy and console.

> [!WARNING]
> Work in progress. Features and behavior can change between versions. See [Status](#status).

## About

Metal Slug Anthology is a collection of the classic Metal Slug arcade games. This project packages it as a standalone Android app.

The app is a custom launcher built on top of **RetroArch**, running the **ARMSX2** PS2 core. The launcher takes care of everything RetroArch normally asks you to do by hand: it installs the core, copies the BIOS, builds the touch overlay, writes the configuration and starts the game. You never see the RetroArch menu.

It is an emulation-based app, not a recompiled port. The PS2 game code itself is not modified.

## Features

### Launcher

- Dark, simple interface with three tabs: **Graphics**, **Controls** and **System**
- First-run setup in three steps: allow file access, pick your game image, pick your BIOS folder
- One **PLAY** button starts the game directly, with no *Load Core* or *Load Content* steps
- Built-in file browser for choosing the game image and the BIOS folder
- Locked to landscape while playing

### Graphics

- **Resolution:** 1x (native), 2x (HD 720p), 3x (Full HD 1080p) or 4x
- **Display:** Stretch (full screen), 4:3, 16:9 or Auto
- **Renderer:** Vulkan or OpenGL
- **FPS counter** and **Skip PS2 logo** (fast boot) toggles

### Controls

- PS2-style on-screen buttons: **Cross, Circle, Square, Triangle, L1, L2, R1, R2**, D-Pad, **left and right analog sticks**, Start, Select
- Quick **Save**, **Load** and **Menu** buttons
- Visual **button editor**: drag every button, resize it, show or hide it
- Adjustable button transparency and one-tap reset to the default layout
- Overlay is generated for your exact screen size, so round buttons stay round on any aspect ratio

### Data and logs

- Everything lives in one visible folder that survives uninstalling the app
- Core and RetroArch messages are written to log files, plus a launcher log, to help track down bugs

## Installation

1. Install the APK.
2. Open **Metal Slug Anthology** and follow the setup steps:
   1. Allow **all files access** when asked.
   2. Pick your game image (`.iso`, `.chd`, `.bin`, `.cue` and similar).
   3. Pick the folder that contains your PS2 BIOS files.
3. Press **PLAY**.

The BIOS files are copied for you the first time you press PLAY. After that you only need to press PLAY.

## Data Locations

| Data | Location |
|------|----------|
| App data root | `/storage/emulated/0/MetalSlugAnthology/` |
| BIOS (`system/`), saves, save states, overlay, configuration | directly inside `/storage/emulated/0/MetalSlugAnthology/` |
| Logs | `/storage/emulated/0/MetalSlugAnthology/logs/` |

If something goes wrong, attach the files from the `logs` folder when reporting the problem.

## Controls

| On-screen button | PS2 button |
|------------------|------------|
| Cross | Cross |
| Circle | Circle |
| Square | Square |
| Triangle | Triangle |
| L1 / L2 / R1 / R2 | L1 / L2 / R1 / R2 |
| Analog L / Analog R | Left / right stick (hidden by default) |
| Start / Select | Start / Select |
| Save / Load | Quick save state / load state |
| Menu | Pause menu |

Open **Controls > Edit buttons** to rearrange the layout.

## Building

The repository only contains the additions. RetroArch is fetched at build time and patched by the scripts.

1. Put an arm64-v8a ARMSX2 core in `core/`.
2. Optionally put an icon (512x512 or larger) at `branding/ic_launcher.png`.
3. On GitHub, open **Actions > Build APK > Run workflow**.
4. Download the APK from the `msa-apk` artifact. The RetroArch commit used is saved in `BUILD_INFO.txt`.

### Repository layout

| Path | Purpose |
|------|---------|
| `launcher/msa/` | Java source of the launcher, controls editor and overlay generator |
| `scripts/apply.sh` | Renames the app, installs the core and icon, then injects the launcher |
| `scripts/inject_launcher.py` | Copies the launcher sources and patches the Android manifest |
| `core/` | PS2 core for arm64-v8a |
| `overlay/` | Legacy overlay files, no longer used by the launcher |
| `VERSION` | App version number |

## Status

Work in progress.

- The launcher is new and has not been verified on every device.
- Performance depends on your phone's GPU. If a game runs slowly, lower the resolution or try the other renderer.
- Core options come from the ARMSX2 core, and their behavior may differ between core versions.

## Credits

- **TwentySeven**: Android app, launcher, interface and maintenance
- **RetroArch / libretro team**: the frontend this app is built on ([libretro/RetroArch](https://github.com/libretro/RetroArch))
- **ARMSX2** and the **PCSX2 team**: the PlayStation 2 emulation core ([PCSX2/pcsx2](https://github.com/PCSX2/pcsx2))
- **SNK**: original creators of Metal Slug

Community:

- Discord: https://discord.gg/3guzzRax
- YouTube: https://youtube.com/@saputraa_duatuju

## Disclaimer

This is an unofficial fan project. **Metal Slug** and **Metal Slug Anthology** are trademarks of their respective owners, and this project is not affiliated with or endorsed by them. No game files, BIOS files or copyrighted assets are distributed with this project.

## License

GPL-3.0, inherited from RetroArch.
