package com.retroarch.msa;

import android.app.ActivityManager;
import android.app.Application;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.util.Log;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class MsaCrash {
    private static final String TAG = "MSA";
    private static final long MAX_BYTES = 512L * 1024L;
    private static final int TRACE_CAP = 8000;
    private static final long TRACE_READ_CAP = 4L * 1024L * 1024L;
    private static boolean installed;
    private static Context app;

    private MsaCrash() {}

    static File file() {
        return new File(Environment.getExternalStorageDirectory(), "MetalSlugAnthology/msacrash.log");
    }

    static synchronized void install(Context c) {
        if (installed) return;
        installed = true;
        Context base = c.getApplicationContext();
        app = base != null ? base : c;
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    StringWriter sw = new StringWriter();
                    e.printStackTrace(new PrintWriter(sw));
                    append(header("CRASH JAVA") + "thread: " + t.getName() + "\n" + sw.toString());
                } catch (Throwable ignored) {
                }
                if (prev != null) prev.uncaughtException(t, e);
            }
        });
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                scanExitReasons();
            } catch (Throwable e) {
                Log.w(TAG, "baca riwayat proses gagal: " + e.getMessage());
            }
        }
    }

    static void note(String text) {
        try {
            String stamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
            append("[" + stamp + "] " + processName() + ": " + text);
        } catch (Throwable ignored) {
        }
    }

    private static String processName() {
        if (Build.VERSION.SDK_INT >= 28) return Application.getProcessName();
        return "?";
    }

    private static String header(String kind) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
        return "==== " + kind + " " + stamp + " ====\n"
                + "proses: " + processName() + "\n"
                + "perangkat: " + Build.MANUFACTURER + " " + Build.MODEL
                + ", Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")\n";
    }

    private static synchronized void append(String text) {
        if (writeTo(file(), text)) return;
        if (app == null) return;
        File d = app.getExternalFilesDir(null);
        if (d != null) writeTo(new File(d, "msacrash.log"), text);
    }

    private static boolean writeTo(File f, String text) {
        FileOutputStream out = null;
        try {
            File dir = f.getParentFile();
            if (dir != null) dir.mkdirs();
            if (f.length() > MAX_BYTES) {
                File old = new File(f.getPath() + ".old");
                old.delete();
                f.renameTo(old);
            }
            out = new FileOutputStream(f, true);
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.write('\n');
            return true;
        } catch (Throwable e) {
            return false;
        } finally {
            closeQuietly(out);
        }
    }

    private static void closeQuietly(Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (IOException ignored) {
        }
    }

    private static long readLong(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] b = new byte[32];
            int n = in.read(b);
            if (n <= 0) return 0L;
            return Long.parseLong(new String(b, 0, n, StandardCharsets.UTF_8).trim());
        } catch (Throwable e) {
            return 0L;
        } finally {
            closeQuietly(in);
        }
    }

    private static void writeLong(File f, long v) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f, false);
            out.write(Long.toString(v).getBytes(StandardCharsets.UTF_8));
        } catch (Throwable ignored) {
        } finally {
            closeQuietly(out);
        }
    }

    private static String reasonName(int reason) {
        switch (reason) {
            case ApplicationExitInfo.REASON_CRASH:
                return "CRASH JAVA";
            case ApplicationExitInfo.REASON_CRASH_NATIVE:
                return "CRASH NATIVE";
            case ApplicationExitInfo.REASON_ANR:
                return "ANR (tidak merespon)";
            case ApplicationExitInfo.REASON_SIGNALED:
                return "DIBUNUH SINYAL";
            case ApplicationExitInfo.REASON_LOW_MEMORY:
                return "DIBUNUH SISTEM (MEMORI HABIS)";
            case ApplicationExitInfo.REASON_INITIALIZATION_FAILURE:
                return "GAGAL INISIALISASI";
            case ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE:
                return "RESOURCE BERLEBIHAN";
            default:
                return null;
        }
    }

    @android.annotation.TargetApi(30)
    private static void scanExitReasons() {
        ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        List<ApplicationExitInfo> list = am.getHistoricalProcessExitReasons(app.getPackageName(), 0, 8);
        if (list == null || list.isEmpty()) return;
        File tsFile = new File(app.getFilesDir(), "msacrash.ts");
        long last = readLong(tsFile);
        long newest = last;
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        for (int i = list.size() - 1; i >= 0; i--) {
            ApplicationExitInfo info = list.get(i);
            long ts = info.getTimestamp();
            if (ts <= last) continue;
            if (ts > newest) newest = ts;
            int reason = info.getReason();
            String name = reasonName(reason);
            if (name == null) continue;
            StringBuilder sb = new StringBuilder(header("PROSES BERHENTI: " + name));
            sb.append("proses yang mati: ").append(info.getProcessName()).append('\n');
            sb.append("terjadi: ").append(fmt.format(new Date(ts))).append('\n');
            sb.append("status: ").append(info.getStatus()).append('\n');
            sb.append("keterangan: ").append(info.getDescription()).append('\n');
            sb.append("memori PSS (KB): ").append(info.getPss()).append('\n');
            if (reason == ApplicationExitInfo.REASON_CRASH_NATIVE || reason == ApplicationExitInfo.REASON_ANR) {
                sb.append("jejak:\n").append(readTrace(info)).append('\n');
            }
            append(sb.toString());
        }
        if (newest > last) writeLong(tsFile, newest);
    }

    @android.annotation.TargetApi(30)
    private static String readTrace(ApplicationExitInfo info) {
        InputStream in = null;
        try {
            in = info.getTraceInputStream();
            if (in == null) return "(tidak ada jejak dari sistem)";
            StringBuilder out = new StringBuilder();
            StringBuilder run = new StringBuilder();
            byte[] buf = new byte[8192];
            long total = 0L;
            int n;
            while (out.length() < TRACE_CAP && total < TRACE_READ_CAP && (n = in.read(buf)) > 0) {
                total += n;
                for (int i = 0; i < n; i++) {
                    int ch = buf[i] & 0xff;
                    if (ch >= 32 && ch < 127) {
                        run.append((char) ch);
                    } else {
                        flushRun(run, out);
                    }
                }
            }
            flushRun(run, out);
            return out.length() == 0 ? "(jejak kosong)" : out.toString();
        } catch (Throwable e) {
            return "(jejak gagal dibaca: " + e.getMessage() + ")";
        } finally {
            closeQuietly(in);
        }
    }

    private static void flushRun(StringBuilder run, StringBuilder out) {
        if (run.length() >= 5 && out.length() < TRACE_CAP) out.append(run).append('\n');
        run.setLength(0);
    }
}
