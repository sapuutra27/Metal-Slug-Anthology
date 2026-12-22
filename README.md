<div align="center">

<img src="assets/logo.png" alt="Metal Slug Anthology" width="420">

<h1>Metal Slug Anthology</h1>

<h3>Native Android</h3>

A dedicated Android app for playing your own copy of **Metal Slug Anthology** (PlayStation 2). It opens straight into the game, with its own dark interface, PS2-style touch controls and graphics settings, and no emulator menus in the way.

![Platform](https://img.shields.io/badge/platform-Android%20arm64--v8a-3DDC84)
![Engine](https://img.shields.io/badge/engine-ARMSX2-E8761B)
![Status](https://img.shields.io/badge/status-work%20in%20progress-lightgrey)

</div>

---

> [!NOTE]
> This project does **not** include the game or a PS2 BIOS. You must provide the disc image and BIOS from your own legally acquired copy and console.

> [!WARNING]
> Work in progress. Features and behavior can change between versions. See [Status](#status).

## About

Metal Slug Anthology is a collection of the classic Metal Slug arcade games. This project packages it as a standalone Android app.

The app is built from the **ARMSX2** Android source with a small launcher in front of it. The launcher asks for your game image and BIOS once, then every launch goes straight into the game. Menus that a single-game app does not need are removed.

It is an emulation-based app, not a recompiled port. The PS2 game code itself is not modified.

## Features

- Opens straight into the game, with no emulator library or logo in between
- First-run setup in three steps: allow file access, pick your game image, pick your BIOS folder
- Touch controls, graphics settings (renderer, resolution, aspect ratio) and the FPS counter from ARMSX2
- Press and hold the app icon, then choose **Ganti ISO / BIOS** to change the image or BIOS later
- Data lives in one visible folder that survives uninstalling the app
- A crash and exit log helps track down bugs

## Installation

1. Install the APK (uninstall any 0.4.x version first).
2. Open **Metal Slug Anthology** and follow the setup steps:
   1. Allow **all files access** when asked.
   2. Pick your game image (`.iso`, `.chd`, `.bin`, `.cue` and similar).
   3. Pick the folder that contains your PS2 BIOS files.
3. Press **PLAY**.

The BIOS files are copied for you. After the first setup the app starts the game by itself.

## Data Locations

| Data | Location |
|------|----------|
| Core data, saves, memory cards, settings | `/storage/emulated/0/MetalSlugAnthology/data/` |
| Crash and exit log | `/storage/emulated/0/MetalSlugAnthology/msacrash.log` |
| Emulator logs | `Android/data/com.twsvn.msanthology/files/logs/` |

If something goes wrong, attach `msacrash.log` when reporting the problem.

## Building

The repository only contains the additions. ARMSX2 is fetched at a pinned commit at build time and patched by the script.

1. Optionally replace the icon at `branding/ic_launcher.png` (512x512 or larger).
2. On GitHub, open **Actions > Build APK > Run workflow**, or push to `main`.
3. Download the APK from the `msa-apk` artifact. The ARMSX2 commit used is saved in `BUILD_INFO.txt`.

### Repository layout

| Path | Purpose |
|------|---------|
| `launcher/armsx2/` | Java source of the boot launcher, crash logger and file picker |
| `scripts/apply_armsx2.sh` | Patches the ARMSX2 Android source (manifest, icon, menus) |
| `.github/workflows/build.yml` | CI build |
| `VERSION` | App version number |

## Status

Work in progress.

- The launcher is new and has not been verified on every device.
- Performance depends on your phone's GPU. If a game runs slowly, lower the resolution or try the other renderer.
- Settings come from ARMSX2 and may change between ARMSX2 versions.

## Credits

- **TwentySeven**: Android app, launcher, interface and maintenance
- **ARMSX2** ([ARMSX2/ARMSX2](https://github.com/ARMSX2/ARMSX2)) and the **PCSX2 team** ([PCSX2/pcsx2](https://github.com/PCSX2/pcsx2)): the PlayStation 2 emulator this app is built on
- **SNK**: original creators of Metal Slug

Community:

- Discord: https://discord.gg/3guzzRax
- YouTube: https://youtube.com/@saputraa_duatuju

## Disclaimer

This is an unofficial fan project. **Metal Slug** and **Metal Slug Anthology** are trademarks of their respective owners, and this project is not affiliated with or endorsed by them. No game files, BIOS files or copyrighted assets are distributed with this project.

## License

GPL-3.0, inherited from ARMSX2.
