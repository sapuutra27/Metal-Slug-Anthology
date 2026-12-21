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
    private static final String[] SHIFT_VALUES = {"-10", "-7", "-5", "-3", "0", "3", "5", "7", "10"};
    private static final String[] SHIFT_LABELS = {"-10%", "-7%", "-5%", "-3%", "0", "+3%", "+5%", "+7%", "+10%"};

    private int upscale;
    private int aspect;
    private int renderer;
    private int fps;
    private int crop;
    private int shift;
    private int opacity;
    private boolean live;
    private MsaAutoFit autoFit;
    private android.view.Surface surface;
    private View panel;
    private Process logcat;
    private View menuKey;

    @Override
    public void onCreate(Bundle b) {
        startLog();
        loadSettings();
        loadNative();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams a = getWindow().getAttributes();
            a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(a);
        }
        super.onCreate(b);
        push();
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) addMenuKey();
    }

    @Override
    public void onDestroy() {
        if (autoFit != null) autoFit.stop();
        closePanel();
        removeMenuKey();
        super.onDestroy();
        if (logcat != null) logcat.destroy();
        android.os.Process.killProcess(android.os.Process.myPid());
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
        if (menuKey != null) return;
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
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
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
        upscale = MsaPrefs.indexOf(MsaPrefs.UPSCALE_VALUES, s.getString(MsaPrefs.UPSCALE, "2x"), 1);
        aspect = MsaPrefs.indexOf(MsaPrefs.ASPECT_VALUES, s.getString(MsaPrefs.ASPECT, "Stretch"), 0);
        renderer = MsaPrefs.indexOf(MsaPrefs.RENDERER_VALUES, s.getString(MsaPrefs.RENDERER, "Vulkan"), 0);
        fps = MsaVideo.fpsPosition(s);
        crop = MsaPrefs.indexOf(CROP_VALUES, s.getString(MsaPrefs.CROP, "auto"), 0);
        shift = MsaPrefs.indexOf(SHIFT_VALUES, s.getString(MsaPrefs.SHIFT, "0"), 4);
        opacity = Math.max(0, Math.min(4, Math.round(s.getFloat(MsaPrefs.OPACITY, 0.8f) * 5f) - 1));
    }

    private void push() {
        if (!live) return;
        try {
            java.util.Map<String, String> m = MsaVideo.frontend(this, MsaPrefs.ASPECT_VALUES[aspect], fps,
                    Float.parseFloat(OPACITY_VALUES[opacity]),
                    MsaVideo.parse(CROP_VALUES[crop], 0), Integer.parseInt(SHIFT_VALUES[shift]));
            m.put("armsx2_upscale", MsaPrefs.UPSCALE_VALUES[upscale]);
            m.put("armsx2_aspect_ratio", MsaPrefs.ASPECT_VALUES[aspect]);
            for (java.util.Map.Entry<String, String> e : m.entrySet()) nativeSet(e.getKey(), e.getValue());
            updateAutoFit();
        } catch (UnsatisfiedLinkError e) {
            live = false;
            Log.w("MSA", "ubah langsung tidak tersedia: " + e.getMessage());
        }
    }

    private void updateAutoFit() {
        if (Build.VERSION.SDK_INT < 24) return;
        if (autoFit == null) autoFit = new MsaAutoFit(MsaVideo.screen(this)[1]);
        autoFit.setSurface(surface);
        if (live && CROP_VALUES[crop].equals("auto") && MsaPrefs.ASPECT_VALUES[aspect].equals("Stretch")) autoFit.start();
        else autoFit.stop();
    }

    @Override
    public void surfaceChanged(android.view.SurfaceHolder holder, int format, int width, int height) {
        super.surfaceChanged(holder, format, width, height);
        surface = holder.getSurface();
        if (autoFit != null) autoFit.setSurface(surface);
    }

    @Override
    public void surfaceDestroyed(android.view.SurfaceHolder holder) {
        surface = null;
        if (autoFit != null) autoFit.setSurface(null);
        super.surfaceDestroyed(holder);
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
        scroll.setBackgroundColor(0x99000000);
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
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        root.setSystemUiVisibility(decor.getSystemUiVisibility());
        getWindowManager().addView(root, p);
        panel = root;
    }

    private void closePanel() {
        if (panel == null) return;
        getWindowManager().removeViewImmediate(panel);
        panel = null;
    }

    private void fill(final LinearLayout list) {
        list.removeAllViews();
        list.addView(label("ANDROID OPTIONS", 17, 0xFFFFFFFF));
        list.addView(label("SAVE STATE", 12, 0xFFFFB300));
        java.io.File shot = newestShot(new java.io.File(android.os.Environment.getExternalStorageDirectory(), "MetalSlugAnthology/states"), null);
        if (shot != null) {
            android.widget.ImageView img = new android.widget.ImageView(this);
            img.setImageBitmap(android.graphics.BitmapFactory.decodeFile(shot.getPath()));
            list.addView(img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(90)));
        }
        state(list, "Simpan sekarang", "save");
        state(list, "Muat save", "load");
        list.addView(label("GRAFIS", 12, 0xFFFFB300));
        row(list, "Anti aliasing", fxaa ? "Aktif" : "Mati", new Step() {
            @Override
            public void move(int d) {
                fxaa = !fxaa;
                if (live) nativeSet("armsx2_fxaa", fxaa ? "enabled" : "disabled");
            }
        });
        row(list, "Resolusi", MsaPrefs.UPSCALE_VALUES[upscale], new Step() {
            @Override
            public void move(int d) {
                upscale = wrap(upscale + d, MsaPrefs.UPSCALE_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.UPSCALE, MsaPrefs.UPSCALE_VALUES[upscale]);
            }
        });
        row(list, "Tampilan", MsaPrefs.ASPECT_VALUES[aspect].startsWith("Auto") ? "Otomatis" : MsaPrefs.ASPECT_VALUES[aspect], new Step() {
            @Override
            public void move(int d) {
                aspect = wrap(aspect + d, MsaPrefs.ASPECT_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.ASPECT, MsaPrefs.ASPECT_VALUES[aspect]);
            }
        });
        row(list, "Potong tepi", CROP_LABELS[crop], new Step() {
            @Override
            public void move(int d) {
                crop = wrap(crop + d, CROP_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.CROP, CROP_VALUES[crop]);
            }
        });
        row(list, "Geser gambar", SHIFT_LABELS[shift], new Step() {
            @Override
            public void move(int d) {
                shift = wrap(shift + d, SHIFT_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.SHIFT, SHIFT_VALUES[shift]);
            }
        });
        row(list, "FPS", FPS_LABELS[fps], new Step() {
            @Override
            public void move(int d) {
                fps = wrap(fps + d, FPS_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.SHOW_FPS, String.valueOf(fps != 0));
                if (fps != 0) MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.FPS_POS, FPS_VALUES[fps]);
            }
        });
        row(list, "Renderer", MsaPrefs.RENDERER_VALUES[renderer], new Step() {
            @Override
            public void move(int d) {
                renderer = wrap(renderer + d, MsaPrefs.RENDERER_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.RENDERER, MsaPrefs.RENDERER_VALUES[renderer]);
            }
        });
        button(list, "Terapkan Renderer (mulai ulang)", "restart");
        list.addView(label("TOMBOL", 12, 0xFFFFB300));
        row(list, "Transparansi", OPACITY_LABELS[opacity], new Step() {
            @Override
            public void move(int d) {
                opacity = wrap(opacity + d, OPACITY_VALUES.length);
                MsaPrefs.saveFromGame(MsaGameActivity.this, MsaPrefs.OPACITY, OPACITY_VALUES[opacity]);
            }
        });
        button(list, "Atur posisi & ukuran", "controls");
        list.addView(label("GAME", 12, 0xFFFFB300));
        button(list, "Keluar game", "exit");
        TextView credits = label("Credits", 14, 0xFFFFFFFF);
        credits.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
                new AlertDialog.Builder(MsaGameActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                        .setTitle("Credits")
                        .setMessage("Android port: TwentySeven\nDiscord: https://discord.gg/3guzzRax\nChannel: https://youtube.com/@saputraa_duatuju\n\nRetroArch: tim libretro\nCore PS2: ARMSX2\nGame: SNK Playmore")
                        .setPositiveButton("Tutup", null)
                        .show();
            }
        });
        list.addView(credits);
        TextView close = label("Tutup", 16, 0xFFFFB300);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
            }
        });
        list.addView(close);
    }

    private boolean fxaa;

    private void state(final LinearLayout list, String name, final String action) {
        TextView t = label(name, 14, 0xFFFFFFFF);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (live) nativeSet("msa_state", action);
                closePanel();
            }
        });
        list.addView(t);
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
        r.addView(label(name, 14, 0xFFFFFFFF), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] texts = {"‹", value, "›"};
        for (int i = 0; i < texts.length; i++) {
            final int d = i == 0 ? -1 : 1;
            TextView t = label(texts[i], i == 1 ? 14 : 22, i == 1 ? 0xFFFFB300 : 0xFFFFFFFF);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    step.move(d);
                    push();
                    fill(list);
                }
            });
            r.addView(t, new LinearLayout.LayoutParams(dp(i == 1 ? 90 : 40), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        list.addView(r);
    }

    private void button(LinearLayout list, String name, final String action) {
        TextView t = label(name, 14, 0xFFFFFFFF);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closePanel();
                confirm(action);
            }
        });
        list.addView(t);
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
