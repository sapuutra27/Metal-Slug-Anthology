package com.retroarch.msa;

import android.content.Context;
import android.content.SharedPreferences;

final class MsaPrefs {
    static final String FILE = "msa_prefs";
    static final String ISO = "iso";
    static final String BIOS_DIR = "bios_dir";
    static final String UPSCALE = "upscale";
    static final String ASPECT = "aspect";
    static final String RENDERER = "renderer";
    static final String SHOW_FPS = "show_fps";
    static final String FAST_BOOT = "fast_boot";
    static final String OPACITY = "opacity";
    static final String LAYOUT = "layout";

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

    static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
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
