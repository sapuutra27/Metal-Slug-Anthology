package com.retroarch.msa;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

final class MsaFileBrowser {
    interface Callback {
        void onPicked(File f);
    }

    private final Context ctx;
    private final boolean pickFolder;
    private final String[] exts;
    private final Callback cb;
    private final List<File> entries = new ArrayList<File>();
    private final List<String> labels = new ArrayList<String>();
    private ArrayAdapter<String> adapter;
    private AlertDialog dialog;
    private File current;
    private File parent;

    MsaFileBrowser(Context ctx, boolean pickFolder, String[] exts, Callback cb) {
        this.ctx = ctx;
        this.pickFolder = pickFolder;
        this.exts = exts;
        this.cb = cb;
    }

    void show(String startPath) {
        File start = null;
        if (startPath != null && !startPath.isEmpty()) {
            File f = new File(startPath);
            if (f.isFile()) f = f.getParentFile();
            if (f != null && f.isDirectory()) start = f;
        }
        ListView lv = new ListView(ctx);
        adapter = new ArrayAdapter<String>(ctx, android.R.layout.simple_list_item_1, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup p) {
                TextView t = (TextView) super.getView(position, convertView, p);
                t.setTextSize(15f);
                t.setSingleLine(true);
                return t;
            }
        };
        lv.setAdapter(adapter);
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> a, View v, int pos, long id) {
                if (pos < 0 || pos >= entries.size()) return;
                File f = entries.get(pos);
                if (f == null) {
                    if (parent != null) open(parent);
                    else openRoots();
                } else if (f.isDirectory()) {
                    open(f);
                } else {
                    if (dialog != null) dialog.dismiss();
                    cb.onPicked(f);
                }
            }
        });

        AlertDialog.Builder b = new AlertDialog.Builder(ctx, android.R.style.Theme_Material_Dialog_Alert);
        b.setTitle(pickFolder ? "Pilih folder" : "Pilih file");
        b.setView(lv);
        b.setNegativeButton("Batal", null);
        if (pickFolder) {
            b.setPositiveButton("Pilih folder ini", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    if (current != null) cb.onPicked(current);
                }
            });
        }
        dialog = b.create();
        dialog.show();
        if (start != null) open(start);
        else if (!sdRoots().isEmpty()) openRoots();
        else open(Environment.getExternalStorageDirectory());
    }

    private void addPath(LinkedHashSet<String> set, String path) {
        File internal = Environment.getExternalStorageDirectory();
        if (internal != null && internal.getAbsolutePath().equals(path)) return;
        if (new File(path).isDirectory()) set.add(path);
    }

    private LinkedHashSet<String> sdRoots() {
        LinkedHashSet<String> set = new LinkedHashSet<String>();
        if (Build.VERSION.SDK_INT >= 19) {
            File[] dirs = ctx.getExternalFilesDirs(null);
            if (dirs != null) {
                for (File d : dirs) {
                    if (d == null) continue;
                    String p = d.getAbsolutePath();
                    int cut = p.indexOf("/Android/");
                    if (cut > 0) addPath(set, p.substring(0, cut));
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 24) {
            StorageManager sm = (StorageManager) ctx.getSystemService(Context.STORAGE_SERVICE);
            if (sm != null) {
                for (StorageVolume v : sm.getStorageVolumes()) {
                    String uuid = v.getUuid();
                    if (!v.isPrimary() && uuid != null) addPath(set, "/storage/" + uuid);
                }
            }
        }
        File[] vols = new File("/storage").listFiles();
        if (vols != null) {
            for (File v : vols) {
                String n = v.getName();
                if (!n.equals("emulated") && !n.equals("self") && v.canRead()) addPath(set, v.getAbsolutePath());
            }
        }
        return set;
    }

    private boolean isRoot(File dir) {
        File internal = Environment.getExternalStorageDirectory();
        String p = dir.getAbsolutePath();
        return (internal != null && internal.getAbsolutePath().equals(p)) || sdRoots().contains(p);
    }

    private boolean extOk(String name) {
        if (exts == null) return true;
        String n = name.toLowerCase(Locale.ROOT);
        for (String e : exts) {
            if (n.endsWith(e)) return true;
        }
        return false;
    }

    private void openRoots() {
        current = null;
        parent = null;
        entries.clear();
        labels.clear();
        File ext = Environment.getExternalStorageDirectory();
        if (ext != null) {
            entries.add(ext);
            labels.add("Penyimpanan internal");
        }
        for (String path : sdRoots()) {
            File v = new File(path);
            entries.add(v);
            labels.add("Kartu SD: " + v.getName());
        }
        refreshTitle("Pilih penyimpanan");
    }

    private void open(File dir) {
        File[] list = dir.listFiles();
        entries.clear();
        labels.clear();
        current = dir;
        parent = isRoot(dir) ? null : dir.getParentFile();
        entries.add(null);
        labels.add("\u2B06  ..");
        if (list != null) {
            Arrays.sort(list, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    if (a.isDirectory() != b.isDirectory()) return a.isDirectory() ? -1 : 1;
                    return a.getName().compareToIgnoreCase(b.getName());
                }
            });
            for (File f : list) {
                if (f.isDirectory()) {
                    entries.add(f);
                    labels.add("\uD83D\uDCC1  " + f.getName());
                } else if (!pickFolder && extOk(f.getName())) {
                    entries.add(f);
                    labels.add("\uD83D\uDCC4  " + f.getName());
                }
            }
        } else {
            entries.add(null);
            labels.add("(folder tidak bisa dibaca, cek izin penyimpanan)");
        }
        refreshTitle(dir.getAbsolutePath());
    }

    private void refreshTitle(String t) {
        if (dialog != null) dialog.setTitle(t);
        adapter.notifyDataSetChanged();
    }
}
