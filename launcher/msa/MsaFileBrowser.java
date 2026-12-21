package com.retroarch.msa;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Environment;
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
        if (start == null) start = Environment.getExternalStorageDirectory();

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
        open(start);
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
        File[] vols = new File("/storage").listFiles();
        if (vols != null) {
            for (File v : vols) {
                if (v.isDirectory() && !v.getName().equals("emulated") && !v.getName().equals("self") && v.canRead()) {
                    entries.add(v);
                    labels.add("Kartu SD: " + v.getName());
                }
            }
        }
        refreshTitle("/");
    }

    private void open(File dir) {
        File[] list = dir.listFiles();
        entries.clear();
        labels.clear();
        current = dir;
        parent = dir.getParentFile();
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
