package com.retroarch.msa;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

public class MsaLauncherActivity extends Activity {
    static final String EXTRA_ACTION = "msa_action";
    static final String EXTRA_SETTINGS = "msa_settings";
    private static final int REQ_CONTROLS = 4102;
    private static final int REQ_STORAGE = 4101;
    private static final int BG = 0xFF0B0B0C;
    private static final int CARD = 0xFF17181A;
    private static final int CHIP = 0xFF222427;
    private static final int TXT = 0xFFF2F2F3;
    private static final int SUB = 0xFF8D9096;
    private static final int OK = 0xFF7BD88F;
    private static final int ORANGE = 0xFFE8761B;

    private SharedPreferences prefs;
    private ImageView logo;
    private LinearLayout setupBox;
    private TextView[] setupLines;
    private Button stepBtn;
    private LinearLayout tabBar;
    private TextView[] tabs;
    private ScrollView scroll;
    private LinearLayout content;
    private Button mainBtn;
    private int tab;
    private volatile boolean busy;
    private View menuRoot;
    private View splash;
    private int shown;
    private boolean menuWanted;
    private boolean launched;
    private boolean inSetup;
    private boolean acted;
    private boolean migrated;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (!isTaskRoot() && Intent.ACTION_MAIN.equals(getIntent().getAction())) {
            finish();
            return;
        }
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        prefs = MsaPrefs.get(this);
        if (b != null) {
            launched = b.getBoolean("launched");
            menuWanted = b.getBoolean("menu");
        }
        inSetup = !setupDone();
        if (inSetup || menuWanted) showMenu();
        else showSplash();
        String action = getIntent().getStringExtra(EXTRA_ACTION);
        if (action != null && b == null) {
            getIntent().removeExtra(EXTRA_ACTION);
            acted = true;
            handleAction(action);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("launched", launched);
        out.putBoolean("menu", menuWanted);
    }

    @Override
    protected void onPostCreate(Bundle b) {
        super.onPostCreate(b);
        if (isFinishing() || prefs == null || acted) return;
        if (!inSetup && !menuWanted && !launched && !busy) playLater();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String action = intent.getStringExtra(EXTRA_ACTION);
        if (action == null) return;
        intent.removeExtra(EXTRA_ACTION);
        handleAction(action);
    }

    private void handleAction(String action) {
        MsaPrefs.mergeFromGame(this);
        launched = false;
        if (action.equals("exit")) {
            finishAffinity();
        } else if (action.equals("restart")) {
            showSplash();
            playLater();
        } else if (action.equals("controls")) {
            showSplash();
            startActivityForResult(new Intent(this, MsaControlsActivity.class), REQ_CONTROLS);
        } else if (action.equals("home")) {
            menuWanted = true;
            showMenu();
        }
    }

    private void showSplash() {
        if (splash == null) {
            View f = new View(this);
            f.setBackgroundColor(0xFF000000);
            splash = f;
        }
        if (shown != 1) {
            setContentView(splash);
            shown = 1;
        }
    }

    private void showMenu() {
        if (menuRoot == null) buildUi();
        if (shown != 2) {
            setContentView(menuRoot);
            shown = 2;
        }
        refresh();
    }

    private void maybeStart() {
        if (inSetup && !busy && prefs != null && setupDone()) {
            inSetup = false;
            play();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_CONTROLS) playLater();
    }

    private void playLater() {
        android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
        java.util.List<android.app.ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
        boolean killed = false;
        if (list != null) {
            for (android.app.ActivityManager.RunningAppProcessInfo p : list) {
                if (p.processName.endsWith(":game")) {
                    android.os.Process.killProcess(p.pid);
                    killed = true;
                }
            }
        }
        getWindow().getDecorView().postDelayed(new Runnable() {
            @Override
            public void run() {
                play();
            }
        }, killed ? 1200 : 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs == null) return;
        MsaPrefs.mergeFromGame(this);
        if (launched && !menuWanted) {
            finishAffinity();
            return;
        }
        refresh();
        maybeStart();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = top;
        return p;
    }

    private Button bigButton(String label, int fill, int fg) {
        Button bt = new Button(this);
        bt.setText(label);
        bt.setAllCaps(false);
        bt.setTextSize(17);
        bt.setTypeface(Typeface.DEFAULT_BOLD);
        bt.setTextColor(fg);
        bt.setBackground(rounded(fill, 14));
        bt.setStateListAnimator(null);
        return bt;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(18), dp(14), dp(18), dp(16));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 2f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 3f);
        rp.leftMargin = dp(18);
        root.addView(right, rp);

        Bitmap art = loadLogo();
        if (art != null) {
            logo = new ImageView(this);
            logo.setImageBitmap(art);
            logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logo.setContentDescription("Metal Slug Anthology");
            left.addView(logo, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170)));
        } else {
            TextView title = text("Metal Slug Anthology", 20, TXT, true);
            title.setGravity(Gravity.CENTER);
            left.addView(title, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0));
        }
        TextView sub = text("Neo Geo  |  PlayStation 2", 13, SUB, false);
        sub.setGravity(Gravity.CENTER);
        left.addView(sub, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, dp(4)));

        setupBox = new LinearLayout(this);
        setupBox.setOrientation(LinearLayout.VERTICAL);
        setupBox.setBackground(rounded(CARD, 16));
        setupBox.setPadding(dp(18), dp(16), dp(18), dp(16));
        setupBox.addView(text("Persiapan awal", 18, TXT, true));
        setupLines = new TextView[4];
        for (int k = 0; k < 4; k++) {
            setupLines[k] = text("", 15, SUB, false);
            setupLines[k].setPadding(0, dp(12), 0, 0);
            setupBox.addView(setupLines[k]);
        }
        stepBtn = bigButton("", TXT, BG);
        stepBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runSetupStep();
            }
        });
        setupBox.addView(stepBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(54), dp(20)));
        right.addView(setupBox, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0));

        tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabs = new TextView[3];
        String[] tn = {"Grafis", "Kontrol", "Sistem"};
        for (int k = 0; k < 3; k++) {
            final int idx = k;
            TextView t = text(tn[k], 14, SUB, false);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, dp(10), 0, dp(10));
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tab = idx;
                    refresh();
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (k > 0) p.leftMargin = dp(6);
            tabBar.addView(t, p);
            tabs[k] = t;
        }
        right.addView(tabBar, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0));

        scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        scroll.setFillViewport(true);
        scroll.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.topMargin = dp(14);
        right.addView(scroll, sp);

        mainBtn = bigButton("MAIN", ORANGE, BG);
        mainBtn.setTextSize(20);
        mainBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                play();
            }
        });
        left.addView(mainBtn, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(60), dp(16)));

        menuRoot = root;
    }

    private Bitmap loadLogo() {
        try {
            InputStream in = getAssets().open("msa/logo.png");
            try {
                return BitmapFactory.decodeStream(in);
            } finally {
                in.close();
            }
        } catch (java.io.IOException e) {
            log("Logo gagal dimuat: " + e.getMessage());
            return null;
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(rounded(CARD, 12));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        content.addView(c, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, dp(8)));
        return c;
    }

    private void valueRow(String label, String value, View.OnClickListener l) {
        LinearLayout c = card();
        TextView a = text(label, 15, TXT, true);
        c.addView(a, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(value, 13, SUB, false);
        v.setGravity(Gravity.END);
        v.setMaxLines(1);
        v.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        c.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        if (l != null) {
            c.addView(text("  \u203A", 18, SUB, false));
            c.setOnClickListener(l);
        }
    }

    private void toggleRow(String label, final String key, boolean def) {
        LinearLayout c = card();
        c.addView(text(label, 15, TXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton cb, boolean on) {
                prefs.edit().putBoolean(key, on).apply();
            }
        });
        c.addView(sw);
    }

    private void chooseRow(final String label, final String key, final String[] values, final String[] labels, final int def) {
        int cur = MsaPrefs.indexOf(values, prefs.getString(key, values[def]), def);
        valueRow(label, labels[cur], new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(label, key, values, labels, def);
            }
        });
    }

    private void choose(String title, final String key, final String[] values, final String[] labels, int def) {
        int cur = MsaPrefs.indexOf(values, prefs.getString(key, values[def]), def);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setSingleChoiceItems(labels, cur, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        prefs.edit().putString(key, values[which]).apply();
                        d.dismiss();
                        refresh();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void renderTab() {
        content.removeAllViews();
        for (int k = 0; k < 3; k++) {
            boolean on = k == tab;
            tabs[k].setBackground(rounded(on ? TXT : CHIP, 10));
            tabs[k].setTextColor(on ? BG : SUB);
            tabs[k].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (tab == 0) {
            if (isPs2()) chooseRow("Resolusi", MsaPrefs.UPSCALE, MsaPrefs.UPSCALE_VALUES, MsaPrefs.UPSCALE_LABELS, 1);
            chooseRow("Tampilan", MsaPrefs.ASPECT, MsaPrefs.ASPECT_VALUES, MsaPrefs.ASPECT_LABELS, 0);
            chooseRow("Renderer", MsaPrefs.RENDERER, MsaPrefs.RENDERER_VALUES, MsaPrefs.RENDERER_LABELS, 0);
            toggleRow("Tampilkan FPS", MsaPrefs.SHOW_FPS, false);
            if (isPs2()) toggleRow("Lewati logo PS2", MsaPrefs.FAST_BOOT, true);
        } else if (tab == 1) {
            valueRow("Atur tombol", "Geser dan ubah ukuran", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MsaLauncherActivity.this, MsaControlsActivity.class));
                }
            });
            LinearLayout op = new LinearLayout(this);
            op.setOrientation(LinearLayout.VERTICAL);
            op.setBackground(rounded(CARD, 12));
            op.setPadding(dp(16), dp(14), dp(16), dp(10));
            op.addView(text("Transparansi tombol", 15, TXT, true));
            SeekBar sb = new SeekBar(this);
            sb.setMax(90);
            sb.setProgress(Math.max(0, Math.min(90, Math.round(prefs.getFloat(MsaPrefs.OPACITY, 0.8f) * 100f) - 10)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    if (fromUser) prefs.edit().putFloat(MsaPrefs.OPACITY, (p + 10) / 100f).apply();
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                }
            });
            op.addView(sb, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, dp(8)));
            content.addView(op, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, dp(8)));
            toggleRow("Getar saat sentuh tombol", MsaPrefs.VIBRATE, true);
            valueRow("Reset posisi tombol", "Kembali ke bawaan", new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.edit().remove(MsaPrefs.LAYOUT).apply();
                    Toast.makeText(MsaLauncherActivity.this, "Posisi tombol dikembalikan", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            valueRow("Mesin", engineLabel(), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pickEngine();
                }
            });
            if (isPs2()) {
                String iso = prefs.getString(MsaPrefs.ISO, "");
                valueRow("File game (ISO)", iso.isEmpty() ? "Belum dipilih" : new File(iso).getName(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickIso();
                    }
                });
                int have = countFiles(new File(extDir(), "system/pcsx2/bios"));
                valueRow("Folder BIOS", have > 0 ? "Terpasang (" + have + " file)" : "Belum ada", new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickBios();
                    }
                });
            } else {
                String rom = rom();
                valueRow("File game (ROM)", rom.isEmpty() ? "Belum dipilih" : new File(rom).getName(), new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        pickRom();
                    }
                });
                valueRow("BIOS neogeo.zip", hasNeoBios(rom) ? "Ada" : "Belum ada", null);
            }
            valueRow("Lokasi data", baseDir().getAbsolutePath(), null);
            valueRow("Lokasi log", new File(baseDir(), "logs").getAbsolutePath(), null);
            String ver = "";
            try {
                ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
            valueRow("Versi", ver, null);
        }
    }

    private void refresh() {
        if (menuRoot == null || shown != 2) return;
        ensureFolders();
        int st = setupStep();
        int total = setupTotal();
        boolean ready = st >= total;
        if (logo != null) {
            ViewGroup.LayoutParams size = logo.getLayoutParams();
            size.height = dp(ready ? 150 : 170);
            logo.setLayoutParams(size);
        }
        setupBox.setVisibility(ready ? View.GONE : View.VISIBLE);
        tabBar.setVisibility(ready ? View.VISIBLE : View.GONE);
        scroll.setVisibility(ready ? View.VISIBLE : View.GONE);
        mainBtn.setVisibility(ready ? View.VISIBLE : View.GONE);
        if (!ready) {
            String[] names = setupNames();
            for (int k = 0; k < setupLines.length; k++) {
                if (k >= total) {
                    setupLines[k].setVisibility(View.GONE);
                    continue;
                }
                setupLines[k].setVisibility(View.VISIBLE);
                String mark = k < st ? "\u2713  " : (k == st ? "\u25B6  " : "\u25CB  ");
                setupLines[k].setText(mark + (k + 1) + ". " + names[k]);
                setupLines[k].setTextColor(k < st ? OK : (k == st ? TXT : SUB));
            }
            String[] btn = {"Pilih mesin", "Beri izin", isPs2() ? "Pilih ISO" : "Pilih ROM", "Pilih folder BIOS"};
            stepBtn.setText(btn[Math.min(st, 3)]);
        } else {
            renderTab();
        }
    }

    private boolean hasStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Environment.isExternalStorageManager();
        }
        if (Build.VERSION.SDK_INT < 23) {
            return true;
        }
        return checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void askStorage() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (RuntimeException e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        refresh();
        maybeStart();
    }

    private File baseDir() {
        return new File(Environment.getExternalStorageDirectory(), "MetalSlugAnthology");
    }

    private File extDir() {
        if (hasStorage()) {
            migrateData();
            return baseDir();
        }
        File d = getExternalFilesDir(null);
        return d != null ? d : getFilesDir();
    }

    private void migrateData() {
        if (migrated) return;
        migrated = true;
        File base = baseDir();
        File old = new File(base, "data");
        File[] kids = old.listFiles();
        if (kids == null) return;
        for (File k : kids) {
            File dst = new File(base, k.getName());
            if (dst.exists()) continue;
            if (!k.renameTo(dst)) log("Gagal memindahkan " + k.getName());
        }
        String[] rest = old.list();
        if (rest != null && rest.length == 0 && !old.delete()) log("Folder data lama tidak bisa dihapus");
        log("Isi folder data dipindah ke " + base);
    }

    private File logDir() {
        if (hasStorage()) return new File(baseDir(), "logs");
        File d = getExternalFilesDir(null);
        return new File(d != null ? d : getFilesDir(), "logs");
    }

    private void ensureFolders() {
        if (!hasStorage()) return;
        migrateData();
        baseDir().mkdirs();
        logDir().mkdirs();
    }

    private void log(String msg) {
        try {
            File dir = logDir();
            if (!dir.exists() && !dir.mkdirs()) return;
            java.io.FileWriter w = new java.io.FileWriter(MsaPrefs.logFile(), true);
            try {
                w.write(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date()) + "  " + msg + "\n");
            } finally {
                w.close();
            }
        } catch (java.io.IOException ignored) {
        } catch (RuntimeException ignored) {
        }
    }

    private String engine() {
        return prefs.getString(MsaPrefs.ENGINE, "");
    }

    private boolean hasEngine() {
        String e = engine();
        return MsaPrefs.ENGINE_FB.equals(e) || MsaPrefs.ENGINE_PS2.equals(e);
    }

    private boolean isPs2() {
        return MsaPrefs.ENGINE_PS2.equals(engine());
    }

    private String engineLabel() {
        if (isPs2()) return "ARMSX2 (PlayStation 2)";
        if (hasEngine()) return "FinalBurn Neo (Neo Geo)";
        return "Belum dipilih";
    }

    private int setupTotal() {
        return isPs2() ? 4 : 3;
    }

    private boolean setupDone() {
        return setupStep() >= setupTotal();
    }

    private String[] setupNames() {
        if (isPs2()) return new String[]{"Pilih mesin", "Izinkan akses file", "Pilih file game (ISO)", "Pilih folder BIOS"};
        if (hasEngine()) return new String[]{"Pilih mesin", "Izinkan akses file", "Pilih mslug.zip (neogeo.zip satu folder)", ""};
        return new String[]{"Pilih mesin", "Izinkan akses file", "Pilih file game", ""};
    }

    private String rom() {
        String r = prefs.getString(MsaPrefs.ROM, "");
        if (r.isEmpty()) {
            String old = prefs.getString(MsaPrefs.ISO, "");
            if (old.toLowerCase(Locale.US).endsWith(".zip")) return old;
        }
        return r;
    }

    private static boolean hasNeoBios(String rom) {
        if (rom.isEmpty()) return false;
        File dir = new File(rom).getParentFile();
        return dir != null && new File(dir, "neogeo.zip").isFile();
    }

    private static boolean validRom(String rom) {
        return rom.toLowerCase(Locale.US).endsWith(".zip") && new File(rom).isFile() && hasNeoBios(rom);
    }

    private int setupStep() {
        if (!hasEngine()) return 0;
        if (!hasStorage()) return 1;
        if (isPs2()) {
            String iso = prefs.getString(MsaPrefs.ISO, "");
            if (iso.isEmpty() || !new File(iso).isFile()) return 2;
            boolean haveBios = countFiles(new File(extDir(), "system/pcsx2/bios")) > 0;
            String bios = prefs.getString(MsaPrefs.BIOS_DIR, "");
            if (!haveBios && (bios.isEmpty() || !new File(bios).isDirectory())) return 3;
            return 4;
        }
        return validRom(rom()) ? 3 : 2;
    }

    private void runSetupStep() {
        int st = setupStep();
        if (st == 0) pickEngine();
        else if (st == 1) askStorage();
        else if (st == 2) {
            if (isPs2()) pickIso();
            else pickRom();
        } else if (st == 3) pickBios();
    }

    private void pickEngine() {
        final String[] values = {MsaPrefs.ENGINE_FB, MsaPrefs.ENGINE_PS2};
        String[] labels = {"FinalBurn Neo (Neo Geo, ringan, butuh mslug.zip dan neogeo.zip)", "ARMSX2 (PlayStation 2, butuh ISO dan BIOS PS2, berat)"};
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Pilih mesin game")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        boolean changed = !values[which].equals(engine());
                        prefs.edit().putString(MsaPrefs.ENGINE, values[which]).commit();
                        log("Mesin dipilih: " + values[which]);
                        if (changed) {
                            inSetup = !setupDone();
                            menuWanted = true;
                        }
                        showMenu();
                        refresh();
                        maybeStart();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private static int countFiles(File d) {
        File[] l = d.listFiles();
        if (l == null) return 0;
        int n = 0;
        for (File f : l) {
            if (f.isFile()) n++;
        }
        return n;
    }

    private void pickRom() {
        if (!hasStorage()) {
            askStorage();
            return;
        }
        new MsaFileBrowser(this, false, new String[]{".zip"}, new MsaFileBrowser.Callback() {
            @Override
            public void onPicked(File f) {
                prefs.edit().putString(MsaPrefs.ROM, f.getAbsolutePath()).apply();
                if (!hasNeoBios(f.getAbsolutePath())) {
                    Toast.makeText(MsaLauncherActivity.this, "neogeo.zip harus satu folder dengan ROM", Toast.LENGTH_LONG).show();
                }
                refresh();
                maybeStart();
            }
        }).show(rom());
    }

    private void pickIso() {
        if (!hasStorage()) {
            askStorage();
            return;
        }
        new MsaFileBrowser(this, false, new String[]{".iso", ".chd", ".bin", ".cue", ".img", ".mdf", ".cso", ".zso"}, new MsaFileBrowser.Callback() {
            @Override
            public void onPicked(File f) {
                prefs.edit().putString(MsaPrefs.ISO, f.getAbsolutePath()).apply();
                refresh();
                maybeStart();
            }
        }).show(prefs.getString(MsaPrefs.ISO, ""));
    }

    private void pickBios() {
        if (!hasStorage()) {
            askStorage();
            return;
        }
        new MsaFileBrowser(this, true, null, new MsaFileBrowser.Callback() {
            @Override
            public void onPicked(File f) {
                prefs.edit().putString(MsaPrefs.BIOS_DIR, f.getAbsolutePath()).apply();
                refresh();
                maybeStart();
            }
        }).show(prefs.getString(MsaPrefs.BIOS_DIR, ""));
    }

    private void play() {
        if (busy) return;
        if (!hasEngine()) {
            menuWanted = true;
            showMenu();
            pickEngine();
            return;
        }
        if (!hasStorage()) {
            menuWanted = true;
            showMenu();
            askStorage();
            return;
        }
        final boolean ps2 = isPs2();
        final String iso = ps2 ? prefs.getString(MsaPrefs.ISO, "") : rom();
        if (MsaPrefs.logFile().length() > 2L * 1024 * 1024) MsaPrefs.logFile().delete();
        log("MAIN ditekan. Mesin=" + engine() + " File=" + iso);
        boolean valid = ps2 ? (!iso.isEmpty() && new File(iso).isFile()) : validRom(iso);
        if (!valid) {
            menuWanted = true;
            showMenu();
            if (ps2) {
                Toast.makeText(this, "Pilih file ISO dulu", Toast.LENGTH_LONG).show();
                pickIso();
            } else {
                Toast.makeText(this, "Pilih mslug.zip dan pastikan neogeo.zip satu folder", Toast.LENGTH_LONG).show();
                pickRom();
            }
            return;
        }
        busy = true;
        if (mainBtn != null) {
            mainBtn.setEnabled(false);
            mainBtn.setText("Menyiapkan...");
        }
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String err = prepare(app, iso);
                log(err == null ? "Persiapan selesai" : "Persiapan GAGAL: " + err);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        if (mainBtn != null) {
                            mainBtn.setEnabled(true);
                            mainBtn.setText("MAIN");
                        }
                        if (err != null) {
                            menuWanted = true;
                            showMenu();
                            new AlertDialog.Builder(MsaLauncherActivity.this, android.R.style.Theme_Material_Dialog_Alert)
                                    .setTitle("Gagal menyiapkan game")
                                    .setMessage(err)
                                    .setPositiveButton("OK", null)
                                    .show();
                        } else {
                            launch(iso);
                        }
                    }
                });
            }
        }).start();
    }

    private String coreName() {
        String prefix = isPs2() ? "armsx2" : "fbneo";
        try {
            String[] l = getAssets().list("cores");
            if (l != null) {
                for (String n : l) {
                    if (n.startsWith(prefix) && n.endsWith(".so")) return n;
                }
            }
        } catch (java.io.IOException ignored) {
        }
        return null;
    }

    private String prepare(Context c, String iso) {
        String core = coreName();
        final boolean ps2 = isPs2();
        if (core == null) return ps2 ? "Core PS2 (ARMSX2) tidak ditemukan di dalam aplikasi." : "Core FinalBurn Neo tidak ditemukan di dalam aplikasi.";
        log("Core: " + core);
        File coreDir = new File(getApplicationInfo().dataDir, "cores");
        File coreFile = new File(coreDir, core);
        if (!coreFile.isFile() || coreFile.length() < 1024) {
            if (!coreDir.exists() && !coreDir.mkdirs()) return "Tidak bisa membuat folder core.";
            try {
                InputStream in = getAssets().open("cores/" + core);
                copy(in, coreFile);
                coreFile.setExecutable(true, false);
                coreFile.setReadable(true, false);
            } catch (java.io.IOException e) {
                return "Gagal menyalin core: " + e.getMessage();
            }
        }

        File ext = extDir();
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        MsaLayout layout = MsaLayout.load(c);
        File ovDir = new File(ext, "overlay");
        if (!layout.writeOverlay(ovDir, dm.widthPixels, dm.heightPixels)) return "Gagal membuat overlay tombol.";

        new File(ext, "system").mkdirs();
        new File(ext, "saves").mkdirs();
        new File(ext, "states").mkdirs();

        if (ps2) {
            String biosSrc = prefs.getString(MsaPrefs.BIOS_DIR, "");
            File biosDst = new File(ext, "system/pcsx2/bios");
            if (!biosDst.exists() && !biosDst.mkdirs()) return "Tidak bisa membuat folder BIOS: " + biosDst;
            if (!biosSrc.isEmpty()) {
                File[] files = new File(biosSrc).listFiles();
                if (files != null) {
                    for (File f : files) {
                        if (!f.isFile()) continue;
                        File dst = new File(biosDst, f.getName());
                        if (dst.isFile() && dst.length() == f.length()) continue;
                        try {
                            copy(new FileInputStream(f), dst);
                        } catch (java.io.IOException e) {
                            return "Gagal menyalin BIOS " + f.getName() + ": " + e.getMessage();
                        }
                    }
                }
            }
            log("BIOS tujuan: " + biosDst + " (" + countFiles(biosDst) + " file)");
            if (countFiles(biosDst) == 0) {
                return "BIOS belum ada. Pilih folder BIOS lalu tekan MAIN lagi.\nTujuan: " + biosDst;
            }

            File res = new File(ext, "system/pcsx2/resources");
            File patches = new File(res, "patches.zip");
            if ((res.isDirectory() || res.mkdirs()) && !patches.exists()) {
                try {
                    OutputStream o = new FileOutputStream(patches);
                    try {
                        o.write(new byte[]{'P', 'K', 5, 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0});
                    } finally {
                        o.close();
                    }
                } catch (java.io.IOException e) {
                    log("patches.zip gagal dibuat: " + e.getMessage());
                }
            }

            String opt = String.format(Locale.US,
                    "armsx2_upscale = \"%s\"\narmsx2_aspect_ratio = \"%s\"\narmsx2_renderer = \"%s\"\narmsx2_show_fps = \"%s\"\narmsx2_fast_boot = \"%s\"\n",
                    prefs.getString(MsaPrefs.UPSCALE, "2x"),
                    prefs.getString(MsaPrefs.ASPECT, "Stretch"),
                    prefs.getString(MsaPrefs.RENDERER, "Vulkan"),
                    "disabled",
                    prefs.getBoolean(MsaPrefs.FAST_BOOT, true) ? "enabled" : "disabled");
            if (!writeText(new File(ext, "msa-core-options.cfg"), opt)) return "Gagal menulis opsi core.";
        }

        String cfg = String.format(Locale.US,
                "system_directory = \"%s\"\n"
                        + "savefile_directory = \"%s\"\n"
                        + "savestate_directory = \"%s\"\n"
                        + "core_options_path = \"%s\"\n"
                        + "input_overlay = \"%s\"\n"
                        + "input_overlay_enable = \"true\"\n"
                        + "input_overlay_opacity = \"%.2f\"\n"
                        + "input_overlay_hide_in_menu = \"true\"\n"
                        + "input_overlay_show_physical_inputs = \"false\"\n"
                        + "video_fullscreen = \"true\"\n"
                        + "video_allow_rotate = \"true\"\n"
                        + "config_save_on_exit = \"false\"\n"
                        + "log_verbosity = \"true\"\n"
                        + "log_to_file = \"false\"\n"
                        + "pause_nonactive = \"true\"\n"
                        + "menu_show_load_core = \"false\"\n"
                        + "menu_show_load_content = \"false\"\n",
                new File(ext, "system").getAbsolutePath(),
                new File(ext, "saves").getAbsolutePath(),
                new File(ext, "states").getAbsolutePath(),
                new File(ext, "msa-core-options.cfg").getAbsolutePath(),
                new File(ovDir, "msa_ps2.cfg").getAbsolutePath(),
                prefs.getFloat(MsaPrefs.OPACITY, 0.8f));
        cfg += frontendOptions(ext);
        if (!writeText(new File(ext, "msa_retroarch.cfg"), cfg)) return "Gagal menulis konfigurasi.";
        return null;
    }

    private static String line(String key, String value) {
        return key + " = \"" + value + "\"\n";
    }

    private String frontendOptions(File ext) {
        StringBuilder s = new StringBuilder();
        if (!isPs2()) s.append(line("video_driver", prefs.getString(MsaPrefs.RENDERER, "Vulkan").equals("Vulkan") ? "vulkan" : "gl"));
        java.util.Map<String, String> video = MsaVideo.frontend(this,
                prefs.getString(MsaPrefs.ASPECT, "Stretch"),
                MsaVideo.fpsPosition(prefs),
                prefs.getFloat(MsaPrefs.OPACITY, 0.8f));
        for (java.util.Map.Entry<String, String> e : video.entrySet()) {
            if (e.getKey().equals("input_overlay_opacity")) continue;
            s.append(line(e.getKey(), e.getKey().equals("video_font_enable") ? "true" : e.getValue()));
        }
        s.append(line("video_font_size", "24"));
        s.append(line("vibrate_on_keypress", String.valueOf(prefs.getBoolean(MsaPrefs.VIBRATE, true))));
        s.append(line("savestate_thumbnail_enable", "true"));
        String[] off = {"menu_enable_widgets", "menu_show_start_screen",
                "bundle_assets_extract_enable", "history_list_enable", "content_runtime_log",
                "savestate_thread_enable"};
        for (String k : off) s.append(line(k, "false"));
        s.append(line("video_notch_write_over_enable", "true"));
        s.append(line("menu_driver", "null"));
        s.append(line("input_menu_toggle", "nul"));
        s.append(line("input_menu_toggle_gamepad_combo", "0"));
        String base = new File(ext, "frontend").getAbsolutePath();
        String[] dirs = {"playlist_directory", "thumbnails_directory", "screenshot_directory",
                "cache_directory", "rgui_config_directory", "input_remapping_directory",
                "content_database_path", "cheat_database_path", "core_assets_directory",
                "recording_output_directory", "recording_config_directory", "assets_directory"};
        for (String k : dirs) s.append(line(k, base + "/" + k));
        return s.toString();
    }

    private static boolean writeText(File f, String s) {
        try {
            OutputStream o = new FileOutputStream(f);
            try {
                o.write(s.getBytes("UTF-8"));
            } finally {
                o.close();
            }
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private static void copy(InputStream in, File dst) throws java.io.IOException {
        File tmp = new File(dst.getParentFile(), dst.getName() + ".part");
        OutputStream out = new FileOutputStream(tmp);
        try {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try {
                in.close();
            } catch (java.io.IOException ignored) {
            }
            out.close();
        }
        if (dst.exists() && !dst.delete()) throw new java.io.IOException("tidak bisa menimpa " + dst.getName());
        if (!tmp.renameTo(dst)) throw new java.io.IOException("gagal rename " + dst.getName());
    }

    private void launch(String iso) {
        String core = coreName();
        if (core == null) return;
        File ext = extDir();
        Intent i = new Intent();
        i.setComponent(new ComponentName(this, MsaGameActivity.class));
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        String ime = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        String sd = Environment.getExternalStorageDirectory().getAbsolutePath();
        i.putExtra("ROM", iso);
        i.putExtra("LIBRETRO", new File(new File(getApplicationInfo().dataDir, "cores"), core).getAbsolutePath());
        i.putExtra("CONFIGFILE", new File(ext, "msa_retroarch.cfg").getAbsolutePath());
        i.putExtra("IME", ime == null ? "" : ime);
        i.putExtra("DATADIR", getApplicationInfo().dataDir);
        i.putExtra("APK", getApplicationInfo().sourceDir);
        i.putExtra("SDCARD", sd);
        i.putExtra("DOWNLOADS", sd + "/Download");
        i.putExtra("SCREENSHOTS", sd + "/Pictures");
        i.putExtra("BUGREPORT", sd);
        i.putExtra("EXTERNAL", ext.getAbsolutePath());
        try {
            startActivity(i);
            launched = true;
            menuWanted = false;
            inSetup = false;
        } catch (RuntimeException e) {
            menuWanted = true;
            showMenu();
            Toast.makeText(this, "Gagal membuka game: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
