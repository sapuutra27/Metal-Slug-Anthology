package com.retroarch.msa;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

final class MsaLayout {
    static final int DPAD = 0, STICK_L = 1, STICK_R = 2, CROSS = 3, CIRCLE = 4, SQUARE = 5, TRIANGLE = 6,
            L1 = 7, L2 = 8, R1 = 9, R2 = 10, START = 11, SELECT = 12, SAVE = 13, LOAD = 14, MENU = 15, COUNT = 16;

    static final String[] NAMES = {"D-Pad", "Analog L", "Analog R", "X", "O", "Kotak", "Segitiga",
            "L1", "L2", "R1", "R2", "Start", "Select", "Save", "Load", "Menu"};

    static final float[] DEF_X = {0.13f, 0.30f, 0.70f, 0.86f, 0.93f, 0.79f, 0.86f,
            0.08f, 0.08f, 0.92f, 0.92f, 0.58f, 0.42f, 0.18f, 0.26f, 0.50f};
    static final float[] DEF_Y = {0.68f, 0.80f, 0.80f, 0.84f, 0.69f, 0.69f, 0.54f,
            0.30f, 0.14f, 0.30f, 0.14f, 0.09f, 0.09f, 0.09f, 0.09f, 0.09f};
    static final float[] DEF_S = {0.34f, 0.24f, 0.24f, 0.15f, 0.15f, 0.15f, 0.15f,
            0.11f, 0.11f, 0.11f, 0.11f, 0.09f, 0.09f, 0.09f, 0.09f, 0.09f};
    static final boolean[] DEF_V = {true, false, false, true, true, true, true,
            true, true, true, true, true, true, true, true, true};

    final float[] x = new float[COUNT];
    final float[] y = new float[COUNT];
    final float[] s = new float[COUNT];
    final boolean[] v = new boolean[COUNT];

    MsaLayout() {
        reset();
    }

    void reset() {
        for (int i = 0; i < COUNT; i++) {
            x[i] = DEF_X[i];
            y[i] = DEF_Y[i];
            s[i] = DEF_S[i];
            v[i] = DEF_V[i];
        }
    }

    static MsaLayout load(Context c) {
        MsaLayout l = new MsaLayout();
        String raw = MsaPrefs.get(c).getString(MsaPrefs.LAYOUT, null);
        if (raw == null || raw.isEmpty()) return l;
        String[] items = raw.split(";");
        for (String it : items) {
            String[] p = it.split(",");
            if (p.length != 5) continue;
            try {
                int i = Integer.parseInt(p[0]);
                if (i < 0 || i >= COUNT) continue;
                l.x[i] = clamp(Float.parseFloat(p[1]), 0f, 1f);
                l.y[i] = clamp(Float.parseFloat(p[2]), 0f, 1f);
                l.s[i] = clamp(Float.parseFloat(p[3]), 0.04f, 0.6f);
                l.v[i] = "1".equals(p[4]);
            } catch (NumberFormatException ignored) {
            }
        }
        return l;
    }

    void save(Context c) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < COUNT; i++) {
            if (i > 0) sb.append(';');
            sb.append(String.format(Locale.US, "%d,%.4f,%.4f,%.4f,%d", i, x[i], y[i], s[i], v[i] ? 1 : 0));
        }
        SharedPreferences.Editor e = MsaPrefs.get(c).edit();
        e.putString(MsaPrefs.LAYOUT, sb.toString());
        e.apply();
    }

    static float clamp(float a, float lo, float hi) {
        return a < lo ? lo : (a > hi ? hi : a);
    }

    static void draw(Canvas cv, int i, float cx, float cy, float size, Paint fill, Paint line, Paint text) {
        float h = size / 2f;
        switch (i) {
            case DPAD: {
                float arm = size / 3f;
                Path p = new Path();
                p.moveTo(cx - arm / 2, cy - h);
                p.lineTo(cx + arm / 2, cy - h);
                p.lineTo(cx + arm / 2, cy - arm / 2);
                p.lineTo(cx + h, cy - arm / 2);
                p.lineTo(cx + h, cy + arm / 2);
                p.lineTo(cx + arm / 2, cy + arm / 2);
                p.lineTo(cx + arm / 2, cy + h);
                p.lineTo(cx - arm / 2, cy + h);
                p.lineTo(cx - arm / 2, cy + arm / 2);
                p.lineTo(cx - h, cy + arm / 2);
                p.lineTo(cx - h, cy - arm / 2);
                p.lineTo(cx - arm / 2, cy - arm / 2);
                p.close();
                cv.drawPath(p, fill);
                cv.drawPath(p, line);
                break;
            }
            case STICK_L:
            case STICK_R: {
                cv.drawCircle(cx, cy, h, fill);
                cv.drawCircle(cx, cy, h, line);
                cv.drawCircle(cx, cy, h * 0.42f, line);
                text.setTextSize(size * 0.16f);
                cv.drawText(i == STICK_L ? "L" : "R", cx, cy + size * 0.06f, text);
                break;
            }
            case CROSS:
            case CIRCLE:
            case SQUARE:
            case TRIANGLE: {
                cv.drawCircle(cx, cy, h, fill);
                cv.drawCircle(cx, cy, h, line);
                float g = h * 0.42f;
                Paint sym = new Paint(line);
                sym.setStrokeWidth(Math.max(3f, size * 0.07f));
                sym.setStyle(Paint.Style.STROKE);
                sym.setStrokeCap(Paint.Cap.ROUND);
                sym.setStrokeJoin(Paint.Join.ROUND);
                if (i == CROSS) {
                    cv.drawLine(cx - g, cy - g, cx + g, cy + g, sym);
                    cv.drawLine(cx - g, cy + g, cx + g, cy - g, sym);
                } else if (i == CIRCLE) {
                    cv.drawCircle(cx, cy, g, sym);
                } else if (i == SQUARE) {
                    cv.drawRect(cx - g, cy - g, cx + g, cy + g, sym);
                } else {
                    Path t = new Path();
                    t.moveTo(cx, cy - g * 1.1f);
                    t.lineTo(cx + g * 1.05f, cy + g * 0.8f);
                    t.lineTo(cx - g * 1.05f, cy + g * 0.8f);
                    t.close();
                    cv.drawPath(t, sym);
                }
                break;
            }
            default: {
                float w = size * (i >= START ? 1.5f : 1.3f);
                float hh = size * 0.5f;
                RectF r = new RectF(cx - w / 2, cy - hh / 2, cx + w / 2, cy + hh / 2);
                float rad = hh * 0.35f;
                cv.drawRoundRect(r, rad, rad, fill);
                cv.drawRoundRect(r, rad, rad, line);
                text.setTextSize(hh * 0.5f);
                cv.drawText(NAMES[i].toUpperCase(Locale.US), cx, cy + hh * 0.18f, text);
                break;
            }
        }
    }

    static Paint newFill(int alpha) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(alpha);
        return p;
    }

    static Paint newLine(float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(210);
        return p;
    }

    static Paint newText() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        return p;
    }

    private static String desc(int n, String input, float cx, float cy, String shape, float hx, float hy) {
        return String.format(Locale.US, "overlay0_desc%d = \"%s,%.5f,%.5f,%s,%.5f,%.5f\"\n", n, input, cx, cy, shape, hx, hy);
    }

    boolean writeOverlay(File dir, int screenW, int screenH) {
        int W = Math.max(screenW, screenH);
        int H = Math.min(screenW, screenH);
        if (W < 320 || H < 180) return false;
        if (!dir.exists() && !dir.mkdirs()) return false;
        Bitmap bmp = null;
        try {
            bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bmp);
            Paint fill = newFill(60);
            Paint line = newLine(Math.max(2f, H * 0.004f));
            Paint text = newText();
            StringBuilder d = new StringBuilder();
            int n = 0;
            for (int i = 0; i < COUNT; i++) {
                if (!v[i] && i != MENU) continue;
                float size = s[i] * H;
                float cx = x[i] * W;
                float cy = y[i] * H;
                draw(cv, i, cx, cy, size, fill, line, text);
                float nx = x[i];
                float ny = y[i];
                float hw = (size / 2f) / W;
                float hh = (size / 2f) / H;
                switch (i) {
                    case DPAD: {
                        float off = size / 3f;
                        float ox = off / W;
                        float oy = off / H;
                        float ah = (size / 6f);
                        d.append(desc(n++, "up", nx, ny - oy, "rect", ah * 1.1f / W, ah * 1.4f / H));
                        d.append(desc(n++, "down", nx, ny + oy, "rect", ah * 1.1f / W, ah * 1.4f / H));
                        d.append(desc(n++, "left", nx - ox, ny, "rect", ah * 1.4f / W, ah * 1.1f / H));
                        d.append(desc(n++, "right", nx + ox, ny, "rect", ah * 1.4f / W, ah * 1.1f / H));
                        break;
                    }
                    case STICK_L:
                        d.append(desc(n++, "analog_left", nx, ny, "radial", hw, hh));
                        break;
                    case STICK_R:
                        d.append(desc(n++, "analog_right", nx, ny, "radial", hw, hh));
                        break;
                    case CROSS:
                        d.append(desc(n++, "b", nx, ny, "radial", hw, hh));
                        break;
                    case CIRCLE:
                        d.append(desc(n++, "a", nx, ny, "radial", hw, hh));
                        break;
                    case SQUARE:
                        d.append(desc(n++, "y", nx, ny, "radial", hw, hh));
                        break;
                    case TRIANGLE:
                        d.append(desc(n++, "x", nx, ny, "radial", hw, hh));
                        break;
                    case MENU:
                        break;
                    default: {
                        float bw = size * (i >= START ? 1.5f : 1.3f) / 2f / W;
                        float bh = size * 0.25f / H;
                        String in = i == L1 ? "l" : i == L2 ? "l2" : i == R1 ? "r" : i == R2 ? "r2"
                                : i == START ? "start" : i == SELECT ? "select"
                                : i == SAVE ? "save_state" : "load_state";
                        d.append(desc(n++, in, nx, ny, "rect", bw, bh));
                        break;
                    }
                }
            }
            File png = new File(dir, "msa_ps2.png");
            FileOutputStream fo = new FileOutputStream(png);
            try {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
            } finally {
                fo.close();
            }
            StringBuilder cfg = new StringBuilder();
            cfg.append("overlays = 1\n");
            cfg.append("overlay0_overlay = msa_ps2.png\n");
            cfg.append("overlay0_full_screen = true\n");
            cfg.append("overlay0_normalized = true\n");
            cfg.append("overlay0_range_mod = 1.3\n");
            cfg.append("overlay0_alpha_mod = 2.0\n");
            cfg.append("overlay0_descs = ").append(n).append("\n");
            cfg.append(d);
            FileOutputStream fc = new FileOutputStream(new File(dir, "msa_ps2.cfg"));
            try {
                fc.write(cfg.toString().getBytes("UTF-8"));
            } finally {
                fc.close();
            }
            return true;
        } catch (IOException | RuntimeException | OutOfMemoryError e) {
            return false;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }
}
