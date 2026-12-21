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
            "L1", "L2", "R1", "R2", "Start", "Select", "Save", "Load", "Options"};

    static final float[] DEF_X = {0.17f, 0.30f, 0.70f, 0.86f, 0.93f, 0.79f, 0.86f,
            0.08f, 0.08f, 0.92f, 0.92f, 0.58f, 0.42f, 0.35f, 0.65f, 0.50f};
    static final float[] DEF_Y = {0.68f, 0.80f, 0.80f, 0.84f, 0.69f, 0.69f, 0.54f,
            0.30f, 0.14f, 0.30f, 0.14f, 0.93f, 0.93f, 0.93f, 0.93f, 0.93f};
    static final float[] DEF_S = {0.34f, 0.24f, 0.24f, 0.15f, 0.15f, 0.15f, 0.15f,
            0.11f, 0.11f, 0.11f, 0.11f, 0.09f, 0.09f, 0.09f, 0.09f, 0.09f};
    static final boolean[] DEF_V = {true, false, false, true, true, true, true,
            true, true, true, true, true, true, false, false, true};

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
        String raw = MsaPrefs.pending(c, MsaPrefs.LAYOUT);
        if (raw == null) raw = MsaPrefs.get(c).getString(MsaPrefs.LAYOUT, null);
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
        SharedPreferences.Editor e = MsaPrefs.get(c).edit();
        e.putString(MsaPrefs.LAYOUT, serialize());
        e.commit();
    }

    String serialize() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < COUNT; i++) {
            if (i > 0) sb.append(';');
            sb.append(String.format(Locale.US, "%d,%.4f,%.4f,%.4f,%d", i, x[i], y[i], s[i], v[i] ? 1 : 0));
        }
        return sb.toString();
    }

    static float clamp(float a, float lo, float hi) {
        return a < lo ? lo : (a > hi ? hi : a);
    }

    private static Paint solid(int color, int alpha, float fade) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAlpha(Math.round(alpha * fade));
        return p;
    }

    private static Paint stroke(int color, int alpha, float width, float fade) {
        Paint p = solid(color, alpha, fade);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    static void draw(Canvas cv, int i, float cx, float cy, float size, Paint fill, Paint line, Paint text) {
        float h = size / 2f;
        float fade = fill.getAlpha() < 40 ? 0.3f : 1f;
        boolean selected = fill.getAlpha() >= 120;
        Paint base = solid(selected ? 0xFFFFB300 : 0xFF000000, selected ? 140 : 90, fade);
        Paint ring = stroke(0xFFFFFFFF, 110, Math.max(2f, size * (i == DPAD ? 0.008f : 0.022f)), fade);
        switch (i) {
            case DPAD: {
                float arm = size * 0.32f;
                float gap = size * 0.035f;
                float rad = arm * 0.28f;
                Paint arrow = solid(0xFFFFFFFF, 190, fade);
                for (int d = 0; d < 4; d++) {
                    cv.save();
                    cv.rotate(d * 90f, cx, cy);
                    Path k = new Path();
                    k.moveTo(cx - arm / 2 + rad, cy - h);
                    k.lineTo(cx + arm / 2 - rad, cy - h);
                    k.quadTo(cx + arm / 2, cy - h, cx + arm / 2, cy - h + rad);
                    k.lineTo(cx + arm / 2, cy - arm * 0.62f);
                    k.lineTo(cx, cy - gap * 2);
                    k.lineTo(cx - arm / 2, cy - arm * 0.62f);
                    k.lineTo(cx - arm / 2, cy - h + rad);
                    k.quadTo(cx - arm / 2, cy - h, cx - arm / 2 + rad, cy - h);
                    k.close();
                    cv.drawPath(k, base);
                    cv.drawPath(k, ring);
                    float ty = cy - h + size * 0.07f;
                    Path a = new Path();
                    a.moveTo(cx, ty);
                    a.lineTo(cx + arm * 0.2f, ty + arm * 0.24f);
                    a.lineTo(cx - arm * 0.2f, ty + arm * 0.24f);
                    a.close();
                    cv.drawPath(a, arrow);
                    cv.restore();
                }
                break;
            }
            case STICK_L:
            case STICK_R: {
                cv.drawCircle(cx, cy, h, base);
                cv.drawCircle(cx, cy, h, ring);
                if (size > 0 && text != null) cv.drawCircle(cx, cy, h * 0.45f, solid(0xFFFFFFFF, 90, fade));
                break;
            }
            case CROSS:
            case CIRCLE:
            case SQUARE:
            case TRIANGLE: {
                cv.drawCircle(cx, cy, h, base);
                cv.drawCircle(cx, cy, h, ring);
                float g = h * 0.38f;
                int color = i == CROSS ? 0xFF7FA8FF : i == CIRCLE ? 0xFFFF6B6B
                        : i == SQUARE ? 0xFFF08CD8 : 0xFF4FE0B5;
                Paint sym = stroke(color, 235, Math.max(3f, size * 0.065f), fade);
                if (i == CROSS) {
                    cv.drawLine(cx - g, cy - g, cx + g, cy + g, sym);
                    cv.drawLine(cx - g, cy + g, cx + g, cy - g, sym);
                } else if (i == CIRCLE) {
                    cv.drawCircle(cx, cy, g * 1.1f, sym);
                } else if (i == SQUARE) {
                    cv.drawRect(cx - g, cy - g, cx + g, cy + g, sym);
                } else {
                    Path tri = new Path();
                    tri.moveTo(cx, cy - g * 1.2f);
                    tri.lineTo(cx + g * 1.15f, cy + g * 0.8f);
                    tri.lineTo(cx - g * 1.15f, cy + g * 0.8f);
                    tri.close();
                    cv.drawPath(tri, sym);
                }
                break;
            }
            default: {
                float w = size * (i >= START ? 1.5f : 1.3f);
                float hh = size * 0.5f;
                RectF r = new RectF(cx - w / 2, cy - hh / 2, cx + w / 2, cy + hh / 2);
                cv.drawRoundRect(r, hh / 2, hh / 2, base);
                cv.drawRoundRect(r, hh / 2, hh / 2, ring);
                if (i == MENU) {
                    Paint bar = stroke(0xFFFFFFFF, 220, hh * 0.09f, fade);
                    for (int k = -1; k <= 1; k++) cv.drawLine(cx - hh * 0.35f, cy + k * hh * 0.22f, cx + hh * 0.35f, cy + k * hh * 0.22f, bar);
                    break;
                }
                text.setTextSize(hh * 0.46f);
                text.setAlpha(Math.round(220 * fade));
                cv.drawText(NAMES[i].toUpperCase(Locale.US), cx, cy + hh * 0.17f, text);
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

    private static String extra(int n, String key, String value) {
        return "overlay0_desc" + n + "_" + key + " = " + value + "\n";
    }

    private static void writeButton(File dir, int i, float size, Paint fill, Paint line, Paint text) throws IOException {
        float w = i == DPAD || i <= TRIANGLE ? size : size * (i >= START ? 1.5f : 1.3f);
        float h = i == DPAD || i <= TRIANGLE ? size : size * 0.5f;
        int bw = Math.max(1, Math.round(w));
        int bh = Math.max(1, Math.round(h));
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        try {
            Canvas c = new Canvas(b);
            c.scale(0.95f, 0.95f, bw / 2f, bh / 2f);
            draw(c, i, bw / 2f, bh / 2f, size, fill, line, text);
            FileOutputStream o = new FileOutputStream(new File(dir, "btn_" + i + ".png"));
            try {
                b.compress(Bitmap.CompressFormat.PNG, 100, o);
            } finally {
                o.close();
            }
        } finally {
            b.recycle();
        }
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
                if (i == STICK_L || i == STICK_R || i == MENU) {
                    draw(cv, i, cx, cy, size, fill, line, i == MENU ? text : null);
                } else {
                    writeButton(dir, i, size, fill, line, text);
                    d.append(extra(n, "overlay", "btn_" + i + ".png"));
                }
                float nx = x[i];
                float ny = y[i];
                float hw = (size / 2f) / W;
                float hh = (size / 2f) / H;
                switch (i) {
                    case DPAD: {
                        d.append(extra(n, "range_mod", "20.0"));
                        d.append(desc(n++, "dpad_area", nx, ny, "rect", hw, hh));
                        break;
                    }
                    case STICK_L:
                        d.append(extra(n, "overlay", "knob.png"));
                        d.append(extra(n, "movable", "true"));
                        d.append(extra(n, "range_mod", "20.0"));
                        d.append(extra(n, "saturate_pct", "0.65"));
                        d.append(desc(n++, "analog_left", nx, ny, "radial", hw, hh));
                        break;
                    case STICK_R:
                        d.append(extra(n, "overlay", "knob.png"));
                        d.append(extra(n, "movable", "true"));
                        d.append(extra(n, "range_mod", "20.0"));
                        d.append(extra(n, "saturate_pct", "0.65"));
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
            Bitmap knob = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
            new Canvas(knob).drawCircle(128, 128, 58, solid(0xFFFFFFFF, 150, 1f));
            FileOutputStream fk = new FileOutputStream(new File(dir, "knob.png"));
            try {
                knob.compress(Bitmap.CompressFormat.PNG, 100, fk);
            } finally {
                fk.close();
                knob.recycle();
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
            cfg.append(String.format(Locale.US, "overlay0_aspect_ratio = %.5f\n", W / (float) H));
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
