# msa-android

APK Metal Slug Anthology (PS2) dengan launcher native sendiri. Mesin emulasi tetap core ARMSX2 lewat RetroArch, tetapi pengguna tidak melihat menu RetroArch.

Isi repo hanya file tambahan. Source RetroArch (GPLv3) diambil dari https://github.com/libretro/RetroArch saat build, dan commit yang dipakai dicatat di BUILD_INFO.txt pada artifact.

## Yang harus kamu sediakan
- core/NAMA_libretro_android.so : core PS2 arm64-v8a
- branding/ic_launcher.png : ikon (opsional, minimal 512x512)

ISO dan BIOS tidak boleh masuk repo. Keduanya dipilih lewat launcher.

## Fitur launcher
- Tampilan gelap dengan tab Grafis, Kontrol, Sistem.
- Folder `/storage/emulated/0/MetalSlugAnthology/` (data dan logs) dibuat otomatis.
- Alur pertama kali: izin file, pilih ISO, pilih folder BIOS.
- Tombol MAIN langsung membuka game, tanpa Load Core atau Load Content.
- Pilih ISO dan folder BIOS lewat penjelajah file sendiri. BIOS disalin otomatis ke `<files>/system/pcsx2/bios`.
- Resolusi 1x sampai 4x, tampilan layar (Stretch, 4:3, 16:9, Otomatis), renderer Vulkan atau OpenGL, FPS, fast boot.
- Tombol layar gaya PS2: D-Pad, analog L/R, X, O, Kotak, Segitiga, L1, L2, R1, R2, Start, Select, Save, Load, Menu.
- Editor tombol: geser, ubah ukuran, sembunyikan atau tampilkan tiap tombol.
- Game dikunci landscape. Launcher dikunci portrait.

## Struktur
- launcher/msa/*.java : kode launcher, disalin ke source RetroArch saat build
- scripts/apply.sh : mengganti nama dan id paket, memasang core dan ikon, lalu memanggil inject_launcher.py
- scripts/inject_launcher.py : menyalin Java launcher, mengubah manifest (launcher baru, landscape, izin penyimpanan)
- overlay/ : overlay lama, tidak dipakai lagi oleh launcher (overlay dibuat ulang tiap kali MAIN ditekan)

## Build
Tab Actions > Build APK > Run workflow. Hasilnya di Artifacts: msa-apk.
