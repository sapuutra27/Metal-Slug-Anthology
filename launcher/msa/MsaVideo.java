package com.retroarch.msa;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class MsaVideo {
    private MsaVideo() {}

    static void cutout(android.view.WindowManager.LayoutParams p) {
        if (android.os.Build.VERSION.SDK_INT >= 30) p.layoutInDisplayCutoutMode = 3;
        else if (android.os.Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = 1;
    }

    static int parse(String v, int fallback) {
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static int[] screen(Context c) {
        DisplayMetrics dm = new DisplayMetrics();
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        return new int[]{Math.max(dm.widthPixels, dm.heightPixels), Math.min(dm.widthPixels, dm.heightPixels)};
    }

    static int fpsPosition(SharedPreferences s) {
        if (!s.getBoolean(MsaPrefs.SHOW_FPS, false)) return 0;
        return Math.max(1, Math.min(4, parse(s.getString(MsaPrefs.FPS_POS, "2"), 2)));
    }

    static Map<String, String> frontend(Context c, String aspect, int fps, float opacity, int crop, int shift) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        int[] wh = screen(c);
        boolean stretch = aspect.equals("Stretch");
        boolean custom = stretch && (crop != 0 || shift != 0);
        String index = custom ? "23" : stretch ? "24" : aspect.equals("4:3") ? "0" : aspect.equals("16:9") ? "1" : "22";
        int height = wh[1] + wh[1] * crop / 100;
        m.put("custom_viewport_x", "0");
        m.put("custom_viewport_y", String.valueOf(-(wh[1] * crop / 200) + wh[1] * shift / 100));
        m.put("custom_viewport_width", String.valueOf(wh[0]));
        m.put("custom_viewport_height", String.valueOf(height));
        m.put("video_force_aspect", String.valueOf(custom || !stretch));
        m.put("video_aspect_ratio_auto", String.valueOf(index.equals("22")));
        m.put("aspect_ratio_index", index);
        m.put("video_font_enable", String.valueOf(fps != 0));
        m.put("fps_show", String.valueOf(fps != 0));
        m.put("video_message_pos_x", fps == 2 || fps == 4 ? "0.86" : "0.02");
        m.put("video_message_pos_y", fps == 3 || fps == 4 ? "0.03" : "0.95");
        m.put("input_overlay_opacity", String.format(Locale.US, "%.2f", opacity));
        return m;
    }
}
