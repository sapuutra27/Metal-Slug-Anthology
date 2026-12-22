package com.armsx2.msa;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class MsaBootActivity extends Activity {
    private static final String PREFS = "msa_boot";
    private static final long BIOS_MAX = 16L * 1024L * 1024L;

    private SharedPreferences prefs;
    private TextView status;
    private Button permButton;
    private Button isoButton;
    private Button biosButton;
    private Button playButton;
    private boolean launching;

    public static void hook(Application application) {
        MsaCrash.install(application);
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity a, Bundle b) {
                MsaCrash.note(a.getClass().getSimpleName() + " onCreate");
            }

            @Override
            public void onActivityStarted(Activity a) {
            }

            @Override
            public void onActivityResumed(Activity a) {
                MsaCrash.note(a.getClass().getSimpleName() + " onResume");
            }

            @Override
            public void onActivityPaused(Activity a) {
                MsaCrash.note(a.getClass().getSimpleName() + " onPause");
            }

            @Override
            public void onActivityStopped(Activity a) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity a, Bundle b) {
            }

            @Override
            public void onActivityDestroyed(Activity a) {
                MsaCrash.note(a.getClass().getSimpleName() + " onDestroy");
            }
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean setup = getIntent().hasExtra("setup");
        if (!setup && !isTaskRoot()) {
            finish();
            return;
        }
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!setup && ready()) {
            launch();
            return;
        }
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (status != null) refresh();
    }

    private boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private File iso() {
        return new File(prefs.getString("iso", ""));
    }

    private File biosDir() {
        File base = getExternalFilesDir(null);
        return new File(base != null ? base : getDataDir(), "bios");
    }

    private boolean hasBios() {
        File[] list = biosDir().listFiles();
        if (list == null) return false;
        for (File f : list) {
            if (f.isFile() && f.length() >= 1024L * 1024L) return true;
        }
        return false;
    }

    private boolean ready() {
        return hasStorage() && iso().isFile() && hasBios();
    }

    private void launch() {
        if (launching) return;
        launching = true;
        MsaCrash.note("mulai game: " + iso().getAbsolutePath());
        pinDataRoot();
        Intent i = new Intent();
        i.setClassName(getPackageName(), "com.armsx2.Main");
        i.setAction(Intent.ACTION_VIEW);
        i.putExtra("path", Uri.fromFile(iso()).toString());
        startActivity(i);
        finish();
        overridePendingTransition(0, 0);
    }

    private void pinDataRoot() {
        SharedPreferences core = getSharedPreferences("ARMSX2", MODE_PRIVATE);
        if (core.getString("systemDir", null) != null) return;
        File root = new File(Environment.getExternalStorageDirectory(), "MetalSlugAnthology/data");
        if (!root.isDirectory() && !root.mkdirs()) {
            MsaCrash.note("folder data gagal dibuat: " + root.getAbsolutePath());
            return;
        }
        core.edit().putString("systemDir", root.getAbsolutePath()).commit();
        MsaCrash.note("folder data: " + root.getAbsolutePath());
    }

    private Button button(LinearLayout root, String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(listener);
        int width = Math.round(320f * getResources().getDisplayMetrics().density);
        root.addView(b, new LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT));
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(24, 0, 24, 24);
        root.addView(status);
        permButton = button(root, "Izinkan akses file", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askStorage();
            }
        });
        isoButton = button(root, "Pilih ISO game", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIso();
            }
        });
        biosButton = button(root, "Pilih folder BIOS", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickBios();
            }
        });
        playButton = button(root, "MAIN", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (ready()) launch();
            }
        });
        setContentView(root);
        refresh();
    }

    private void refresh() {
        boolean storage = hasStorage();
        boolean isoOk = storage && iso().isFile();
        boolean biosOk = hasBios();
        permButton.setVisibility(storage ? View.GONE : View.VISIBLE);
        isoButton.setEnabled(storage);
        biosButton.setEnabled(storage);
        playButton.setEnabled(isoOk && biosOk);
        status.setText("Metal Slug Anthology\n\nISO: " + (isoOk ? iso().getName() : "belum dipilih")
                + "\nBIOS: " + (biosOk ? "siap" : "belum dipilih"));
    }

    private void askStorage() {
        if (Build.VERSION.SDK_INT < 30) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (status != null) refresh();
    }

    private void pickIso() {
        new MsaFileBrowser(this, false, new String[]{".iso", ".chd", ".bin", ".cue", ".img", ".mdf", ".cso", ".zso"},
                new MsaFileBrowser.Callback() {
                    @Override
                    public void onPicked(File f) {
                        prefs.edit().putString("iso", f.getAbsolutePath()).apply();
                        refresh();
                    }
                }).show(prefs.getString("iso", ""));
    }

    private void pickBios() {
        new MsaFileBrowser(this, true, null, new MsaFileBrowser.Callback() {
            @Override
            public void onPicked(final File folder) {
                biosButton.setEnabled(false);
                status.setText("Menyalin BIOS...");
                final File target = biosDir();
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        copyBios(folder, target);
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                refresh();
                            }
                        });
                    }
                }).start();
            }
        }).show(prefs.getString("iso", ""));
    }

    private static void copyBios(File folder, File target) {
        File[] list = folder.listFiles();
        if (list == null || (!target.isDirectory() && !target.mkdirs())) {
            MsaCrash.note("salin BIOS gagal: folder tidak bisa dibuka");
            return;
        }
        for (File f : list) {
            if (!f.isFile() || f.length() > BIOS_MAX) continue;
            File out = new File(target, f.getName());
            if (out.equals(f)) continue;
            try {
                copy(f, out);
            } catch (IOException e) {
                out.delete();
                MsaCrash.note("salin BIOS gagal: " + f.getName() + " " + e.getMessage());
            }
        }
    }

    private static void copy(File from, File to) throws IOException {
        InputStream in = new FileInputStream(from);
        try {
            OutputStream out = new FileOutputStream(to);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }
}
