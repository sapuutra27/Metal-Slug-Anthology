# msa-android

Repo build APK frontend RetroArch dengan nama Metal Slug Anthology.

Isi repo hanya file tambahan. Source RetroArch (GPLv3) diambil dari https://github.com/libretro/RetroArch saat build, dan commit yang dipakai dicatat di BUILD_INFO.txt pada artifact.

## Yang harus kamu sediakan
- core/NAMA_libretro_android.so : core PS2 arm64-v8a (opsional core/NAMA_libretro.info)
- branding/ic_launcher.png : ikon (opsional, minimal 512x512)

ISO dan BIOS tidak boleh masuk repo. Pilih lewat menu aplikasi.

## Build
Tab Actions > Build APK > Run workflow. Hasilnya di Artifacts: msa-apk.

## Overlay
tools/make_overlay.py membuat overlay/msa_landscape.png dan overlay/msa.cfg:
python3 tools/make_overlay.py overlay /path/font.ttf
