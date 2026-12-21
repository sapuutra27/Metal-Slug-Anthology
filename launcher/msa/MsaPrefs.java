package com.retroarch.msa;

import android.content.Context;
import android.content.SharedPreferences;

final class MsaPrefs {
    static final String FILE = "msa_prefs";
    static final String ISO = "iso";
    static final String ROM = "rom";
    static final String ENGINE = "engine";
    static final String ENGINE_FB = "fbneo";
    static final String ENGINE_PS2 = "ps2";
    static final String BIOS_DIR = "bios_dir";
    static final String UPSCALE = "upscale";
    static final String ASPECT = "aspect";
    static final String RENDERER = "renderer";
    static final String SHOW_FPS = "show_fps";
    static final String FAST_BOOT = "fast_boot";
    static final String OPACITY = "opacity";
    static final String LAYOUT = "layout2";
    static final String FPS_POS = "fps_pos";
    static final String CROP = "crop";
    static final String VIBRATE = "vibrate";

    static final String[] UPSCALE_VALUES = {"1x", "2x", "3x", "4x"};
    static final String[] UPSCALE_LABELS = {"1x (Native 480p)", "2x (HD 720p)", "3x (Full HD 1080p)", "4x (1440p)"};
    static final String[] ASPECT_VALUES = {"Stretch", "4:3", "16:9", "Auto 4:3/3:2"};
    static final String[] ASPECT_LABELS = {"Layar penuh (Stretch)", "4:3 (asli)", "16:9", "Otomatis"};
    static final String[] RENDERER_VALUES = {"Vulkan", "OpenGL"};
    static final String[] RENDERER_LABELS = {"Vulkan", "OpenGL"};

    private MsaPrefs() {}

    static java.io.File logFile() {
        return new java.io.File(android.os.Environment.getExternalStorageDirectory(),
                "MetalSlugAnthology/logs/MetalSlugAnthology.log");
    }

    private static java.io.File gameFile(Context c) {
        return new java.io.File(c.getFilesDir(), "msa_game.properties");
    }

    private static java.util.Properties read(java.io.File f) {
        java.util.Properties p = new java.util.Properties();
        if (!f.isFile()) return p;
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try {
                p.load(in);
            } finally {
                in.close();
            }
        } catch (java.io.IOException e) {
            android.util.Log.w("MSA", "baca pengaturan gagal: " + e.getMessage());
        }
        return p;
    }

    static void saveFromGame(Context c, String key, String value) {
        java.io.File f = gameFile(c);
        java.util.Properties p = read(f);
        p.setProperty(key, value);
        try {
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            try {
                p.store(out, null);
            } finally {
                out.close();
            }
        } catch (java.io.IOException e) {
            android.util.Log.w("MSA", "simpan pengaturan gagal: " + e.getMessage());
        }
    }

    static String pending(Context c, String key) {
        return read(gameFile(c)).getProperty(key);
    }

    static void mergeFromGame(Context c) {
        java.io.File f = gameFile(c);
        if (!f.isFile()) return;
        java.util.Properties p = read(f);
        SharedPreferences.Editor e = get(c).edit();
        for (String key : p.stringPropertyNames()) {
            String v = p.getProperty(key);
            if (key.equals(SHOW_FPS) || key.equals(VIBRATE)) e.putBoolean(key, Boolean.parseBoolean(v));
            else if (key.equals(OPACITY)) e.putFloat(key, Float.parseFloat(v));
            else e.putString(key, v);
        }
        e.commit();
        f.delete();
    }

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_MULTI_PROCESS);
    }

    static int indexOf(String[] values, String v, int fallback) {
        if (v != null) {
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(v)) return i;
            }
        }
        return fallback;
    }
}
