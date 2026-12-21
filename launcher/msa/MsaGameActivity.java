package com.retroarch.msa;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;

public class MsaGameActivity extends __RETRO_ACTIVITY__ {
    private static final String[] OPACITY_VALUES = {"0.2", "0.4", "0.6", "0.8", "1.0"};
    private static final String[] OPACITY_LABELS = {"20%", "40%", "60%", "80%", "100%"};
    private static final String[] FPS_VALUES = {"0", "1", "2", "3", "4"};
    private static final String[] FPS_LABELS = {"Mati", "Kiri atas", "Kanan atas", "Kiri bawah", "Kanan bawah"};
    private static final String[] CROP_VALUES = {"auto", "0", "5", "10", "15", "20", "25"};
    private static final String[] CROP_LABELS = {"Otomatis", "Mati", "5%", "10%", "15%", "20%", "25%"};

    private int upscale;
    private boolean ps2;
    private int aspect;
    private int renderer;
    private int fps;
    private int crop;
    private float cropOffset = 0f;
    private float cropSpan = 1f;
    private String shaderPath = "";
    private final Runnable reapply = new Runnable() {
        @Override
        public void run() {
            shaderPath = "";
            push();
        }
    };
    private int opacity;
    private boolean live;
    private boolean vibrate;
    private MsaAutoFit autoFit;
    private android.view.Surface surface;
    private View panel;
    private Process logcat;
    private View menuKey;
    private View editor;

    @Override
    public void onCreate(Bundle b) {
        startLog();
        loadSettings();
        startRenderer = renderer;
        loadNative();
        applyCutout();
        super.onCreate(b);
        sharp = Math.max(0, Math.min(3, MsaVideo.parse(MsaPrefs.get(this).getString("sharp", "0"), 0)));
        push();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            applyCutout();
            addMenuKey();
        }
    }

    @Override
    public void onDestroy() {
        if (autoFit != null) autoFit.stop();
        getWindow().getDecorView().removeCallbacks(reapply);
        closePanel();
        closeEditor(null);
        removeMenuKey();
        super.onDestroy();
        if (logcat != null) logcat.destroy();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    private void applyCutout() {
        if (Build.VERSION.SDK_INT < 28) return;
        WindowManager.LayoutParams a = getWindow().getAttributes();
        int before = a.layoutInDisplayCutoutMode;
        MsaVideo.cutout(a);
        if (a.layoutInDisplayCutoutMode != before) getWindow().setAttributes(a);
    }

    private void startLog() {
        try {
            File f = MsaPrefs.logFile();
            File dir = f.getParentFile();
            if (dir != null && (dir.isDirectory() || dir.mkdirs())) {
                logcat = Runtime.getRuntime().exec(new String[]{"logcat", "-v", "time", "-T", "1", "-f", f.getAbsolutePath()});
            }
        } catch (java.io.IOException e) {
            Log.w("MSA", "logcat gagal: " + e.getMessage());
        }
    }

    private void addMenuKey() {
        if (menuKey != null || editor != null) return;
        View decor = getWindow().getDecorView();
        if (decor.getWindowToken() == null) return;
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int w = Math.max(dm.widthPixels, dm.heightPixels);
        int h = Math.min(dm.widthPixels, dm.heightPixels);
        MsaLayout l = MsaLayout.load(this);
        float size = l.s[MsaLayout.MENU] * h;

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                Math.round(size * 1.5f), Math.round(size * 0.7f),
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = Math.round(l.x[MsaLayout.MENU] * w - p.width / 2f);
        p.y = Math.round(l.y[MsaLayout.MENU] * h - p.height / 2f);
        p.token = decor.getWindowToken();
        MsaVideo.cutout(p);
        View key = new View(this);
        key.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        });
        getWindowManager().addView(key, p);
        menuKey = key;
    }

    private void removeMenuKey() {
        if (menuKey == null) return;
        getWindowManager().removeViewImmediate(menuKey);
        menuKey = null;
    }

    static native void nativeSet(String key, String value);

    private void loadNative() {
        try {
            android.content.pm.ActivityInfo info = getPackageManager().getActivityInfo(
                    getComponentName(), android.content.pm.PackageManager.GET_META_DATA);
            String name = info.metaData == null ? null : info.metaData.getString("android.app.lib_name");
            System.loadLibrary(name == null ? "retroarch-activity" : name);
            live = true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            Log.w("MSA", "info activity tidak ada: " + e.getMessage());
        } catch (UnsatisfiedLinkError e) {
            Log.w("MSA", "native tidak bisa dimuat: " + e.getMessage());
        }
    }

    private void loadSettings() {
        SharedPreferences s = MsaPrefs.get(this);
        ps2 = MsaPrefs.ENGINE_PS2.equals(s.getString(MsaPrefs.ENGINE, ""));
        upscale = MsaPrefs.indexOf(MsaPrefs.UPSCALE_VALUES, s.getString(MsaPrefs.UPSCALE, "2x"), 1);
        aspect = MsaPrefs.indexOf(MsaPrefs.ASPECT_VALUES, s.getString(MsaPrefs.ASPECT, "Stretch"), 0);
        renderer = MsaPrefs.indexOf(MsaPrefs.RENDERER_VALUES, s.getString(MsaPrefs.RENDERER, "Vulkan"), 0);
        fps = MsaVideo.fpsPosition(s);
        crop = MsaPrefs.indexOf(CROP_VALUES, s.getString(MsaPrefs.CROP, "auto"), 0);
        vibrate = s.getBoolean(MsaPrefs.VIBRATE, true);
        opacity = Math.max(0, Math.min(4, Math.round(s.getFloat(MsaPrefs.OPACITY, 0.8f) * 5f) - 1));
    }

    private void push() {
        if (!live) return;
        try {
            java.util.Map<String, String> m = MsaVideo.frontend(this, MsaPrefs.ASPECT_VALUES[aspect], fps,
                    Float.parseFloat(OPACITY_VALUES[opacity]));
            m.put("vibrate_on_keypress", String.valueOf(vibrate));
            if (ps2) {
                m.put("armsx2_upscale", MsaPrefs.UPSCALE_VALUES[upscale]);
                m.put("armsx2_aspect_ratio", MsaPrefs.ASPECT_VALUES[aspect]);
            }
            for (java.util.Map.Entry<String, String> e : m.entrySet()) nativeSet(e.getKey(), e.getValue());
            updateAutoFit();
        } catch (UnsatisfiedLinkError e) {
            live = false;
            Log.w("MSA", "ubah langsung tidak tersedia: " + e.getMessage());
        }
    }

    private void updateAutoFit() {
        boolean stretch = MsaPrefs.ASPECT_VALUES[aspect].equals("Stretch");
        int percent = MsaVideo.parse(CROP_VALUES[crop], 0);
        cropSpan = stretch && percent > 0 ? 100f / (100f + percent) : 1f;
        cropOffset = (1f - cropSpan) * 0.5f;
        applyShader();
        if (Build.VERSION.SDK_INT < 24) return;
        if (autoFit == null) {
            autoFit = new MsaAutoFit(startRenderer == 0, new MsaAutoFit.Target() {
                @Override
                public void crop(float offset, float span) {
                    cropOffset = offset;
                    cropSpan = span;
                    applyShader();
                }
            });
        }
        autoFit.setSurface(surface);
        if (live && stretch && CROP_VALUES[crop].equals("auto")) autoFit.start();
        else autoFit.stop();
    }

    @Override
    public void surfaceChanged(android.view.SurfaceHolder holder, int format, int width, int height) {
        super.surfaceChanged(holder, format, width, height);
        surface = holder.getSurface();
        if (autoFit != null) autoFit.setSurface(surface);
        getWindow().getDecorView().removeCallbacks(reapply);
        getWindow().getDecorView().postDelayed(reapply, 1000);
    }

    @Override
    public void surfaceDestroyed(android.view.SurfaceHolder holder) {
        surface = null;
        if (autoFit != null) autoFit.setSurface(null);
        super.surfaceDestroyed(holder);
    }

    private void openEditor() {
        if (isFinishing() || editor != null) return;
        View decor = getWindow().getDecorView();
        if (decor.getWindowToken() == null) return;
        final MsaLayout layout = MsaLayout.load(this);
        MsaEditor view = new MsaEditor(this, layout, new MsaEditor.Done() {
            @Override
            public void close(boolean save) {
                closeEditor(save ? layout : null);
            }
        });
        view.setBackgroundColor(0x33000000);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.token = decor.getWindowToken();
        MsaVideo.cutout(p);
        view.setSystemUiVisibility(decor.getSystemUiVisibility());
        removeMenuKey();
        if (live) nativeSet("input_overlay_opacity", "0");
        getWindowManager().addView(view, p);
        editor = view;
    }

    private void closeEditor(MsaLayout saved) {
        if (editor == null) return;
        getWindowManager().removeViewImmediate(editor);
        editor = null;
        if (saved != null) {
            keep(MsaPrefs.LAYOUT, saved.serialize());
            int[] wh = MsaVideo.screen(this);
            File dir = new File(android.os.Environment.getExternalStorageDirectory(), "MetalSlugAnthology/overlay");
            if (saved.writeOverlay(dir, wh[0], wh[1]) && live) nativeSet("msa_overlay", "1");
        }
        if (live) nativeSet("input_overlay_opacity", OPACITY_VALUES[opacity]);
        addMenuKey();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        return t;
    }

    private void showMenu() {
        if (isFinishing() || panel != null) return;
        View decor = getWindow().getDecorView();
        if (decor.getWindowToken() == null) return;

        FrameLayout root = new FrameLayout(this);
        root.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
            }
        });
        ScrollView scroll = new ScrollView(this);
        android.graphics.drawable.GradientDrawable skin = box(0xCC0E1014, 0);
        float round = dp(22);
        skin.setCornerRadii(new float[]{round, round, 0, 0, 0, 0, round, round});
        skin.setStroke(dp(1), 0x55FFB300);
        scroll.setBackground(skin);
        scroll.setClickable(true);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(12), dp(8), dp(12), dp(8));
        scroll.addView(list);
        fill(list);
        root.addView(scroll, new FrameLayout.LayoutParams(MsaVideo.screen(this)[0] * 2 / 5,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.RIGHT));

        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.token = decor.getWindowToken();
        MsaVideo.cutout(p);
        root.setSystemUiVisibility(decor.getSystemUiVisibility());
        getWindowManager().addView(root, p);
        panel = root;
    }

    private void closePanel() {
        if (panel == null) return;
        getWindowManager().removeViewImmediate(panel);
        panel = null;
    }

    private static final String[] TABS = {"Grafis", "Tombol", "Save", "Lainnya"};
    private static final String[] SHARP = {"Mati", "Rendah", "Sedang", "Tinggi"};
    private int tab;
    private int sharp;
    private int startRenderer;
    private boolean fxaa;

    private android.graphics.drawable.GradientDrawable box(int color, int radius) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private LinearLayout.LayoutParams gap() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(6);
        return p;
    }

    private void applyShader() {
        if (!live) return;
        String path = "";
        boolean needed = sharp > 0 || cropSpan < 0.999f;
        String name = "msa_" + sharp + "_" + Math.round(cropOffset * 10000f) + "_" + Math.round(cropSpan * 10000f);
        if (needed && startRenderer == 0) {
            String slang = "#version 450\nlayout(std140, set = 0, binding = 0) uniform UBO { mat4 MVP; } global;\n"
                    + "layout(push_constant) uniform Push { vec4 SourceSize; } params;\n"
                    + "#pragma stage vertex\nlayout(location = 0) in vec4 Position;\nlayout(location = 1) in vec2 TexCoord;\nlayout(location = 0) out vec2 uv;\n"
                    + "void main() {\n gl_Position = global.MVP * Position;\n uv = vec2(TexCoord.x, " + cropOffset + " + TexCoord.y * " + cropSpan + ");\n}\n"
                    + "#pragma stage fragment\nlayout(location = 0) in vec2 uv;\nlayout(location = 0) out vec4 color;\nlayout(set = 0, binding = 2) uniform sampler2D Source;\n"
                    + "void main() {\n vec2 d = params.SourceSize.zw;\n vec3 c = texture(Source, uv).rgb;\n"
                    + " vec3 n = texture(Source, uv + vec2(d.x, 0.0)).rgb + texture(Source, uv - vec2(d.x, 0.0)).rgb"
                    + " + texture(Source, uv + vec2(0.0, d.y)).rgb + texture(Source, uv - vec2(0.0, d.y)).rgb;\n"
                    + " color = vec4(clamp(c + (4.0 * c - n) * " + (sharp * 0.2f) + ", 0.0, 1.0), 1.0);\n}\n";
            java.io.File file = new java.io.File(getFilesDir(), name + ".slang");
            java.io.File preset = new java.io.File(getFilesDir(), name + ".slangp");
            if (!write(file, slang) || !write(preset, "shaders = \"1\"\nshader0 = \"" + file.getName() + "\"\nfilter_linear0 = \"true\"\n")) return;
            path = preset.getAbsolutePath();
        } else if (needed) {
            String src = "#if defined(VERTEX)\nattribute vec4 VertexCoord;\nattribute vec4 TexCoord;\nuniform mat4 MVPMatrix;\nuniform mediump vec2 TextureSize;\nuniform mediump vec2 InputSize;\nvarying vec2 uv;\n"
                    + "void main() {\n gl_Position = MVPMatrix * VertexCoord;\n float s = InputSize.y / TextureSize.y;\n uv = vec2(TexCoord.x, (" + cropOffset + " + TexCoord.y / s * " + cropSpan + ") * s);\n}\n#elif defined(FRAGMENT)\nprecision mediump float;\n"
                    + "uniform sampler2D Texture;\nuniform vec2 TextureSize;\nvarying vec2 uv;\n"
                    + "void main() {\n vec2 d = 1.0 / TextureSize;\n vec3 c = texture2D(Texture, uv).rgb;\n"
                    + " vec3 n = texture2D(Texture, uv + vec2(d.x, 0.0)).rgb + texture2D(Texture, uv - vec2(d.x, 0.0)).rgb"
                    + " + texture2D(Texture, uv + vec2(0.0, d.y)).rgb + texture2D(Texture, uv - vec2(0.0, d.y)).rgb;\n"
                    + " gl_FragColor = vec4(clamp(c + (4.0 * c - n) * " + (sharp * 0.2f) + ", 0.0, 1.0), 1.0);\n}\n#endif\n";
            java.io.File glsl = new java.io.File(getFilesDir(), name + ".glsl");
            java.io.File preset = new java.io.File(getFilesDir(), name + ".glslp");
            if (!write(glsl, src) || !write(preset, "shaders = \"1\"\nshader0 = \"" + glsl.getName() + "\"\nfilter_linear0 = \"true\"\n")) return;
            path = preset.getAbsolutePath();
        }
        if (path.equals(shaderPath)) return;
        shaderPath = path;
        nativeSet("msa_shader", path);
    }

    private static boolean write(java.io.File f, String s) {
        try {
            java.io.FileOutputStream o = new java.io.FileOutputStream(f);
            try {
                o.write(s.getBytes("UTF-8"));
            } finally {
                o.close();
            }
            return true;
        } catch (java.io.IOException e) {
            Log.w("MSA", "shader gagal ditulis: " + e.getMessage());
            return false;
        }
    }

    private void fill(final LinearLayout list) {
        list.removeAllViews();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(label("Android Options", 18, 0xFFFFFFFF), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView x = label("✕", 20, 0xFFFFB300);
        x.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
            }
        });
        head.addView(x);
        list.addView(head);
        LinearLayout bar = new LinearLayout(this);
        for (int i = 0; i < TABS.length; i++) {
            final int index = i;
            TextView c = label(TABS[i], 12, i == tab ? 0xFF111111 : 0xFFDDDDDD);
            c.setGravity(Gravity.CENTER);
            c.setBackground(box(i == tab ? 0xFFFFB300 : 0x22FFFFFF, 20));
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tab = index;
                    fill(list);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.setMargins(dp(2), 0, dp(2), dp(4));
            bar.addView(c, p);
        }
        list.addView(bar);
        if (tab == 0) {
            if (ps2) row(list, "Resolusi", MsaPrefs.UPSCALE_VALUES[upscale], new Step() {
                @Override
                public void move(int d) {
                    upscale = wrap(upscale + d, MsaPrefs.UPSCALE_VALUES.length);
                    keep(MsaPrefs.UPSCALE, MsaPrefs.UPSCALE_VALUES[upscale]);
                }
            });
            row(list, "Sharpness", SHARP[sharp], new Step() {
                @Override
                public void move(int d) {
                    sharp = wrap(sharp + d, SHARP.length);
                    keep("sharp", String.valueOf(sharp));
                    applyShader();
                }
            });
            if (ps2) row(list, "Anti aliasing", fxaa ? "Aktif" : "Mati", new Step() {
                @Override
                public void move(int d) {
                    fxaa = !fxaa;
                    if (live) nativeSet("armsx2_fxaa", fxaa ? "enabled" : "disabled");
                }
            });
            row(list, "Tampilan", MsaPrefs.ASPECT_VALUES[aspect].startsWith("Auto") ? "Otomatis" : MsaPrefs.ASPECT_VALUES[aspect], new Step() {
                @Override
                public void move(int d) {
                    aspect = wrap(aspect + d, MsaPrefs.ASPECT_VALUES.length);
                    keep(MsaPrefs.ASPECT, MsaPrefs.ASPECT_VALUES[aspect]);
                }
            });
            row(list, "Potong tepi", CROP_LABELS[crop], new Step() {
                @Override
                public void move(int d) {
                    crop = wrap(crop + d, CROP_VALUES.length);
                    keep(MsaPrefs.CROP, CROP_VALUES[crop]);
                }
            });
            row(list, "FPS", FPS_LABELS[fps], new Step() {
                @Override
                public void move(int d) {
                    fps = wrap(fps + d, FPS_VALUES.length);
                    keep(MsaPrefs.SHOW_FPS, String.valueOf(fps != 0));
                    if (fps != 0) keep(MsaPrefs.FPS_POS, FPS_VALUES[fps]);
                }
            });
            row(list, "Renderer", MsaPrefs.RENDERER_VALUES[renderer], new Step() {
                @Override
                public void move(int d) {
                    renderer = wrap(renderer + d, MsaPrefs.RENDERER_VALUES.length);
                    keep(MsaPrefs.RENDERER, MsaPrefs.RENDERER_VALUES[renderer]);
                }
            });
            button(list, "Mulai ulang untuk Renderer", "restart");
        } else if (tab == 1) {
            row(list, "Transparansi", OPACITY_LABELS[opacity], new Step() {
                @Override
                public void move(int d) {
                    opacity = wrap(opacity + d, OPACITY_VALUES.length);
                    keep(MsaPrefs.OPACITY, OPACITY_VALUES[opacity]);
                }
            });
            row(list, "Getar tombol", vibrate ? "Aktif" : "Mati", new Step() {
                @Override
                public void move(int d) {
                    vibrate = !vibrate;
                    keep(MsaPrefs.VIBRATE, String.valueOf(vibrate));
                }
            });
            button(list, "Atur posisi & ukuran", "controls");
        } else if (tab == 2) {
            java.io.File shot = newestShot(new java.io.File(android.os.Environment.getExternalStorageDirectory(), "MetalSlugAnthology/states"), null);
            if (shot != null) {
                android.widget.ImageView img = new android.widget.ImageView(this);
                img.setImageBitmap(android.graphics.BitmapFactory.decodeFile(shot.getPath()));
                list.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(130)));
            }
            state(list, "Simpan sekarang", "save");
            state(list, "Muat save", "load");
        } else {
            list.addView(label("Android port: TwentySeven\nDiscord: discord.gg/3guzzRax\nYouTube: @saputraa_duatuju\n\nRetroArch: tim libretro\nCore: " + (ps2 ? "ARMSX2 (PS2)" : "FinalBurn Neo") + "\nGame: SNK Playmore", 13, 0xFFDDDDDD), gap());
            button(list, "Menu utama", "home");
            button(list, "Keluar game", "exit");
        }
    }

    private void keep(String key, String value) {
        MsaPrefs.saveFromGame(this, key, value);
    }

    private TextView card(LinearLayout list, String name) {
        TextView c = label(name, 14, 0xFFFFFFFF);
        c.setGravity(Gravity.CENTER);
        c.setBackground(box(0x22FFFFFF, 12));
        list.addView(c, gap());
        return c;
    }

    private void state(LinearLayout list, String name, final String action) {
        card(list, name).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (live) nativeSet("msa_state", action);
                closePanel();
            }
        });
    }

    private static java.io.File newestShot(java.io.File dir, java.io.File best) {
        java.io.File[] files = dir.listFiles();
        if (files == null) return best;
        for (java.io.File f : files) {
            if (f.isDirectory()) best = newestShot(f, best);
            else if (f.getName().endsWith(".png") && (best == null || f.lastModified() > best.lastModified())) best = f;
        }
        return best;
    }

    private interface Step {
        void move(int d);
    }

    private static int wrap(int i, int n) {
        return ((i % n) + n) % n;
    }

    private void row(final LinearLayout list, String name, String value, final Step step) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(box(0x18FFFFFF, 12));
        r.setPadding(dp(4), 0, dp(4), 0);
        r.addView(label(name, 13, 0xFFDDDDDD), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] texts = {"‹", value, "›"};
        for (int i = 0; i < texts.length; i++) {
            final int d = i == 0 ? -1 : 1;
            TextView t = label(texts[i], i == 1 ? 13 : 22, i == 1 ? 0xFFFFB300 : 0xFFFFFFFF);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    step.move(d);
                    push();
                    fill(list);
                }
            });
            r.addView(t, new LinearLayout.LayoutParams(dp(i == 1 ? 82 : 36), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        list.addView(r, gap());
    }

    private void button(LinearLayout list, String name, final String action) {
        card(list, name).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
                if (action.equals("controls")) {
                    openEditor();
                } else {
                    confirm(action);
                }
            }
        });
    }

    private void confirm(final String action) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Lanjut?")
                .setMessage("Progres yang belum disimpan akan hilang. Tekan SAVE dulu kalau perlu.")
                .setPositiveButton("Lanjut", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Intent i = new Intent(MsaGameActivity.this, MsaLauncherActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        i.putExtra(MsaLauncherActivity.EXTRA_ACTION, action);
                        removeMenuKey();
                        startActivity(i);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
