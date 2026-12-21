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
import android.view.WindowManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MsaGameActivity extends __RETRO_ACTIVITY__ {
    private static final String[] OPACITY_LABELS = {"20%", "40%", "60%", "80%", "100%"};
    private static final float[] OPACITY_VALUES = {0.2f, 0.4f, 0.6f, 0.8f, 1.0f};

    private final Bundle pending = new Bundle();
    private Process logcat;
    private View menuKey;
    private AlertDialog menu;

    @Override
    public void onCreate(Bundle b) {
        startLog();
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams a = getWindow().getAttributes();
            a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(a);
        }
        super.onCreate(b);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) addMenuKey();
    }

    @Override
    public void onDestroy() {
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

    private AlertDialog.Builder builder(String title) {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(title);
    }

    private String value(String key, String def) {
        return pending.containsKey(key) ? pending.getString(key) : MsaPrefs.get(this).getString(key, def);
    }

    private boolean fps() {
        return pending.containsKey(MsaPrefs.SHOW_FPS) ? pending.getBoolean(MsaPrefs.SHOW_FPS)
                : MsaPrefs.get(this).getBoolean(MsaPrefs.SHOW_FPS, false);
    }

    private float opacity() {
        SharedPreferences s = MsaPrefs.get(this);
        return pending.containsKey(MsaPrefs.OPACITY) ? pending.getFloat(MsaPrefs.OPACITY) : s.getFloat(MsaPrefs.OPACITY, 0.8f);
    }

    private void showMenu() {
        if (isFinishing() || (menu != null && menu.isShowing())) return;
        final List<String> items = new ArrayList<String>();
        final List<Runnable> actions = new ArrayList<Runnable>();
        items.add("Lanjutkan");
        actions.add(new Runnable() {
            @Override
            public void run() {
            }
        });
        addChoice(items, actions, "Resolusi", MsaPrefs.UPSCALE, MsaPrefs.UPSCALE_VALUES, MsaPrefs.UPSCALE_LABELS, 1);
        addChoice(items, actions, "Tampilan", MsaPrefs.ASPECT, MsaPrefs.ASPECT_VALUES, MsaPrefs.ASPECT_LABELS, 0);
        addChoice(items, actions, "Renderer", MsaPrefs.RENDERER, MsaPrefs.RENDERER_VALUES, MsaPrefs.RENDERER_LABELS, 0);
        items.add("Tampilkan FPS: " + (fps() ? "Ya" : "Tidak"));
        actions.add(new Runnable() {
            @Override
            public void run() {
                pending.putBoolean(MsaPrefs.SHOW_FPS, !fps());
                showMenu();
            }
        });
        items.add("Transparansi tombol: " + Math.round(opacity() * 100f) + "%");
        actions.add(new Runnable() {
            @Override
            public void run() {
                builder("Transparansi tombol").setItems(OPACITY_LABELS, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        pending.putFloat(MsaPrefs.OPACITY, OPACITY_VALUES[which]);
                        d.dismiss();
                        showMenu();
                    }
                }).show();
            }
        });
        items.add("Atur tombol (game dimulai ulang)");
        actions.add(new Runnable() {
            @Override
            public void run() {
                confirm("controls");
            }
        });
        if (!pending.isEmpty()) {
            items.add("Terapkan dan mulai ulang game");
            actions.add(new Runnable() {
                @Override
                public void run() {
                    confirm("restart");
                }
            });
        }
        items.add("Keluar game");
        actions.add(new Runnable() {
            @Override
            public void run() {
                confirm("exit");
            }
        });
        menu = builder("Metal Slug Anthology").setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface d, int which) {
                d.dismiss();
                actions.get(which).run();
            }
        }).show();
    }

    private void addChoice(List<String> items, List<Runnable> actions, final String title, final String key,
                           final String[] values, final String[] labels, int def) {
        final int cur = MsaPrefs.indexOf(values, value(key, values[def]), def);
        items.add(title + ": " + labels[cur]);
        actions.add(new Runnable() {
            @Override
            public void run() {
                builder(title).setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        pending.putString(key, values[which]);
                        d.dismiss();
                        showMenu();
                    }
                }).show();
            }
        });
    }

    private void confirm(final String action) {
        builder("Lanjut?")
                .setMessage("Progres yang belum disimpan akan hilang. Tekan SAVE dulu kalau perlu.")
                .setPositiveButton("Lanjut", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        Intent i = new Intent(MsaGameActivity.this, MsaLauncherActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        i.putExtra(MsaLauncherActivity.EXTRA_ACTION, action);
                        i.putExtra(MsaLauncherActivity.EXTRA_SETTINGS, pending);
                        removeMenuKey();
                        startActivity(i);
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
