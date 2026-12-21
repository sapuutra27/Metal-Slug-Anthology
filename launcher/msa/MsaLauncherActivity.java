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
    private static final String RETRO_ACTIVITY = "__RETRO_ACTIVITY__";
    private static final int REQ_STORAGE = 4101;
    private static final int ORANGE = 0xFFE8761B;
    private static final int BG = 0xFF12160E;
    private static final int CARD = 0xFF1F2618;

    private SharedPreferences prefs;
    private TextView permBanner;
    private TextView isoValue;
    private TextView biosValue;
    private TextView resValue;
    private TextView aspValue;
    private TextView rndValue;
    private Button playBtn;
    private volatile boolean busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        prefs = MsaPrefs.get(this);
        buildUi();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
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

    private LinearLayout row(String title, TextView value, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setBackground(rounded(CARD, 12));
        r.setPadding(dp(16), dp(12), dp(16), dp(12));
        r.addView(text(title, 13, 0xFFB8C2A8, false));
        value.setTextSize(16);
        value.setTextColor(Color.WHITE);
        value.setTypeface(Typeface.DEFAULT_BOLD);
        r.addView(value);
        r.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        r.setLayoutParams(lp);
        return r;
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(36), dp(20), dp(28));
        sv.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = text("METAL SLUG", 34, ORANGE, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = text("ANTHOLOGY", 20, Color.WHITE, true);
        sub.setGravity(Gravity.CENTER);
        sub.setLetterSpacing(0.3f);
        root.addView(sub);

        permBanner = text("Izin akses semua file diperlukan. Ketuk di sini.", 14, 0xFF12160E, true);
        permBanner.setBackground(rounded(0xFFFFC857, 10));
        permBanner.setPadding(dp(14), dp(10), dp(14), dp(10));
        permBanner.setGravity(Gravity.CENTER);
        permBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askStorage();
            }
        });
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pl.topMargin = dp(20);
        root.addView(permBanner, pl);

        playBtn = new Button(this);
        playBtn.setText("MAIN");
        playBtn.setTextSize(22);
        playBtn.setTypeface(Typeface.DEFAULT_BOLD);
        playBtn.setTextColor(0xFF12160E);
        playBtn.setBackground(rounded(ORANGE, 16));
        playBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                play();
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        bl.topMargin = dp(20);
        root.addView(playBtn, bl);

        isoValue = new TextView(this);
        root.addView(row("File game (ISO)", isoValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickIso();
            }
        }));

        biosValue = new TextView(this);
        root.addView(row("Folder BIOS", biosValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickBios();
            }
        }));

        resValue = new TextView(this);
        root.addView(row("Resolusi", resValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose("Resolusi", MsaPrefs.UPSCALE, MsaPrefs.UPSCALE_VALUES, MsaPrefs.UPSCALE_LABELS, 1);
            }
        }));

        aspValue = new TextView(this);
        root.addView(row("Tampilan layar", aspValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose("Tampilan layar", MsaPrefs.ASPECT, MsaPrefs.ASPECT_VALUES, MsaPrefs.ASPECT_LABELS, 0);
            }
        }));

        rndValue = new TextView(this);
        root.addView(row("Renderer grafis", rndValue, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose("Renderer grafis", MsaPrefs.RENDERER, MsaPrefs.RENDERER_VALUES, MsaPrefs.RENDERER_LABELS, 0);
            }
        }));

        TextView ctl = new TextView(this);
        ctl.setText("Geser, ubah ukuran, sembunyikan tombol");
        root.addView(row("Atur tombol", ctl, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MsaLauncherActivity.this, MsaControlsActivity.class));
            }
        }));

        LinearLayout op = new LinearLayout(this);
        op.setOrientation(LinearLayout.VERTICAL);
        op.setBackground(rounded(CARD, 12));
        op.setPadding(dp(16), dp(12), dp(16), dp(12));
        op.addView(text("Transparansi tombol", 13, 0xFFB8C2A8, false));
        SeekBar sb = new SeekBar(this);
        sb.setMax(90);
        sb.setProgress(Math.round(prefs.getFloat(MsaPrefs.OPACITY, 0.8f) * 100f) - 10);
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
        op.addView(sb);
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ol.topMargin = dp(10);
        root.addView(op, ol);

        root.addView(toggle("Tampilkan FPS", MsaPrefs.SHOW_FPS, false));
        root.addView(toggle("Lewati logo PS2 (fast boot)", MsaPrefs.FAST_BOOT, true));

        TextView foot = text("ISO dan BIOS tidak disertakan di aplikasi ini.", 12, 0xFF7C876C, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fl.topMargin = dp(22);
        root.addView(foot, fl);

        setContentView(sv);
    }

    private View toggle(String label, final String key, boolean def) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(rounded(CARD, 12));
        r.setPadding(dp(16), dp(8), dp(16), dp(8));
        TextView t = text(label, 16, Color.WHITE, true);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton c, boolean on) {
                prefs.edit().putBoolean(key, on).apply();
            }
        });
        r.addView(sw);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        r.setLayoutParams(lp);
        return r;
    }

    private void choose(String title, final String key, final String[] values, final String[] labels, int def) {
        int cur = MsaPrefs.indexOf(values, prefs.getString(key, values[def]), def);
        new AlertDialog.Builder(this)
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
    }

    private File extDir() {
        File d = getExternalFilesDir(null);
        return d != null ? d : getFilesDir();
    }

    private void refresh() {
        permBanner.setVisibility(hasStorage() ? View.GONE : View.VISIBLE);
        String iso = prefs.getString(MsaPrefs.ISO, "");
        if (iso.isEmpty()) {
            isoValue.setText("Belum dipilih");
        } else {
            File f = new File(iso);
            isoValue.setText(f.exists() ? f.getName() : "Tidak ditemukan: " + f.getName());
        }
        String bios = prefs.getString(MsaPrefs.BIOS_DIR, "");
        int have = countFiles(new File(extDir(), "system/pcsx2/bios"));
        if (have > 0) {
            biosValue.setText("Terpasang (" + have + " file)");
        } else if (!bios.isEmpty()) {
            biosValue.setText("Akan disalin dari " + new File(bios).getName());
        } else {
            biosValue.setText("Belum dipilih");
        }
        resValue.setText(MsaPrefs.UPSCALE_LABELS[MsaPrefs.indexOf(MsaPrefs.UPSCALE_VALUES, prefs.getString(MsaPrefs.UPSCALE, "2x"), 1)]);
        aspValue.setText(MsaPrefs.ASPECT_LABELS[MsaPrefs.indexOf(MsaPrefs.ASPECT_VALUES, prefs.getString(MsaPrefs.ASPECT, "Stretch"), 0)]);
        rndValue.setText(MsaPrefs.RENDERER_LABELS[MsaPrefs.indexOf(MsaPrefs.RENDERER_VALUES, prefs.getString(MsaPrefs.RENDERER, "Vulkan"), 0)]);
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
                Toast.makeText(MsaLauncherActivity.this, "BIOS akan disalin saat tombol MAIN ditekan", Toast.LENGTH_SHORT).show();
            }
        }).show(prefs.getString(MsaPrefs.BIOS_DIR, ""));
    }

    private void play() {
        if (busy) return;
        if (!hasStorage()) {
            askStorage();
            return;
        }
        final String iso = prefs.getString(MsaPrefs.ISO, "");
        if (iso.isEmpty() || !new File(iso).isFile()) {
            Toast.makeText(this, "Pilih file ISO dulu", Toast.LENGTH_LONG).show();
            pickIso();
            return;
        }
        busy = true;
        playBtn.setEnabled(false);
        playBtn.setText("MENYIAPKAN...");
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String err = prepare(app, iso);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        playBtn.setEnabled(true);
                        playBtn.setText("MAIN");
                        refresh();
                        if (err != null) {
                            new AlertDialog.Builder(MsaLauncherActivity.this)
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
        try {
            String[] l = getAssets().list("cores");
            if (l != null) {
                for (String n : l) {
                    if (n.endsWith(".so")) return n;
                }
            }
        } catch (java.io.IOException ignored) {
        }
        return null;
    }

    private String prepare(Context c, String iso) {
        String core = coreName();
        if (core == null) return "Core PS2 tidak ditemukan di dalam aplikasi.";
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
        if (countFiles(biosDst) == 0) {
            return "BIOS belum ada. Pilih folder BIOS lalu tekan MAIN lagi.\nTujuan: " + biosDst;
        }

        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        MsaLayout layout = MsaLayout.load(c);
        File ovDir = new File(ext, "overlay");
        if (!layout.writeOverlay(ovDir, dm.widthPixels, dm.heightPixels)) return "Gagal membuat overlay tombol.";

        new File(ext, "saves").mkdirs();
        new File(ext, "states").mkdirs();

        String opt = String.format(Locale.US,
                "armsx2_upscale = \"%s\"\narmsx2_aspect_ratio = \"%s\"\narmsx2_renderer = \"%s\"\narmsx2_show_fps = \"%s\"\narmsx2_fast_boot = \"%s\"\n",
                prefs.getString(MsaPrefs.UPSCALE, "2x"),
                prefs.getString(MsaPrefs.ASPECT, "Stretch"),
                prefs.getString(MsaPrefs.RENDERER, "Vulkan"),
                prefs.getBoolean(MsaPrefs.SHOW_FPS, false) ? "enabled" : "disabled",
                prefs.getBoolean(MsaPrefs.FAST_BOOT, true) ? "enabled" : "disabled");
        if (!writeText(new File(ext, "msa-core-options.cfg"), opt)) return "Gagal menulis opsi core.";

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
                        + "video_aspect_ratio_auto = \"true\"\n"
                        + "video_scale_integer = \"false\"\n"
                        + "video_allow_rotate = \"true\"\n"
                        + "config_save_on_exit = \"false\"\n"
                        + "pause_nonactive = \"true\"\n"
                        + "menu_show_load_core = \"false\"\n"
                        + "menu_show_load_content = \"false\"\n",
                new File(ext, "system").getAbsolutePath(),
                new File(ext, "saves").getAbsolutePath(),
                new File(ext, "states").getAbsolutePath(),
                new File(ext, "msa-core-options.cfg").getAbsolutePath(),
                new File(ovDir, "msa_ps2.cfg").getAbsolutePath(),
                prefs.getFloat(MsaPrefs.OPACITY, 0.8f));
        if (!writeText(new File(ext, "msa_retroarch.cfg"), cfg)) return "Gagal menulis konfigurasi.";
        return null;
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
        i.setComponent(new ComponentName(getPackageName(), RETRO_ACTIVITY));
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
        } catch (RuntimeException e) {
            Toast.makeText(this, "Gagal membuka game: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
