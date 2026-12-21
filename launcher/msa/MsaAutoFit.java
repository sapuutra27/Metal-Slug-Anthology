package com.retroarch.msa;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.PixelCopy;
import android.view.Surface;

@TargetApi(24)
final class MsaAutoFit {
    private static final int W = 240;
    private static final int H = 108;
    private static final float MAX_BAR = 0.2f;
    private static final float STEP = 0.015f;
    private static final float[][] COLUMNS = {{0.005f, 0.03f}, {0.63f, 0.69f}, {0.97f, 0.995f}};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Bitmap frame = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final int[] pixels = new int[W * H];
    private final int screenHeight;
    private final int screenWidth;

    private Surface surface;
    private boolean running;
    private boolean topOrigin;
    private boolean verify;
    private int attempts;
    private int generation;
    private float top = 0f;
    private float bottom = 1f;
    private float seenTop = -1f;
    private float seenBottom = -1f;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            capture();
        }
    };

    MsaAutoFit(int screenWidth, int screenHeight, boolean topOrigin) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.topOrigin = topOrigin;
    }

    void setSurface(Surface s) {
        surface = s;
    }

    void start() {
        stop();
        running = true;
        handler.postDelayed(tick, 1500);
    }

    void stop() {
        running = false;
        generation++;
        handler.removeCallbacks(tick);
        top = 0f;
        bottom = 1f;
        seenTop = -1f;
        seenBottom = -1f;
        verify = false;
        attempts = 0;
    }

    private void capture() {
        if (!running) return;
        if (surface == null || !surface.isValid()) {
            handler.postDelayed(tick, 500);
            return;
        }
        final int current = generation;
        try {
            PixelCopy.request(surface, frame, new PixelCopy.OnPixelCopyFinishedListener() {
                @Override
                public void onPixelCopyFinished(int result) {
                    if (current != generation) return;
                    if (result == PixelCopy.SUCCESS) analyze();
                    handler.postDelayed(tick, 500);
                }
            }, handler);
        } catch (IllegalArgumentException e) {
            Log.w("MSA", "autofit: " + e.getMessage());
            handler.postDelayed(tick, 1000);
        }
    }

    private boolean dark(int y) {
        int total = 0;
        int black = 0;
        for (float[] c : COLUMNS) {
            for (int x = (int) (c[0] * W); x < (int) (c[1] * W); x++) {
                int p = pixels[y * W + x];
                total++;
                if (((p >> 16) & 255) < 14 && ((p >> 8) & 255) < 14 && (p & 255) < 14) black++;
            }
        }
        return black * 100 >= total * 95;
    }

    private void analyze() {
        frame.getPixels(pixels, 0, W, 0, 0, W, H);
        boolean cropped = top != 0f || bottom != 1f;
        int first = 0;
        while (first < H && dark(first)) first++;
        if (first == H) {
            if (cropped) apply(0f, 1f);
            verify = false;
            return;
        }
        int last = H;
        while (last > first && dark(last - 1)) last--;
        float barTop = first / (float) H;
        float barBottom = (H - last) / (float) H;

        if (cropped && verify) {
            verify = false;
            boolean bad = barTop > MAX_BAR || barBottom > MAX_BAR
                    || (top > 0f && barTop > STEP * 2f) || (bottom < 1f && barBottom > STEP * 2f);
            if (bad) {
                attempts++;
                if (attempts > 2) {
                    Log.w("MSA", "autofit menyerah, kembali ke layar penuh");
                    running = false;
                    apply(0f, 1f);
                    verify = false;
                    return;
                }
                topOrigin = !topOrigin;
                Log.w("MSA", "autofit hasil meleset, balik sumbu y asal=" + (topOrigin ? "atas" : "bawah"));
                apply(top, bottom);
                return;
            }
        }
        if (barTop > MAX_BAR || barBottom > MAX_BAR) return;

        if (Math.abs(barTop - seenTop) > STEP || Math.abs(barBottom - seenBottom) > STEP) {
            seenTop = barTop;
            seenBottom = barBottom;
            return;
        }
        float height = 1f / (bottom - top);
        float origin = -top * height;
        float newTop = barTop < STEP ? top : Math.max(0f, Math.min(MAX_BAR, (barTop - origin) / height));
        float newBottom = barBottom < STEP ? bottom : Math.max(1f - MAX_BAR, Math.min(1f, (1f - barBottom - origin) / height));
        if (newTop == top && newBottom == bottom) {
            seenTop = -1f;
            seenBottom = -1f;
            return;
        }
        apply(newTop, newBottom);
    }

    private void apply(float newTop, float newBottom) {
        top = newTop;
        bottom = newBottom;
        seenTop = -1f;
        seenBottom = -1f;
        verify = top != 0f || bottom != 1f;
        float height = 1f / (bottom - top);
        float origin = -top * height;
        float offset = topOrigin ? origin : 1f - height - origin;
        MsaGameActivity.nativeSet("custom_viewport_x", "0");
        MsaGameActivity.nativeSet("custom_viewport_width", String.valueOf(screenWidth));
        MsaGameActivity.nativeSet("custom_viewport_height", String.valueOf(Math.round(height * screenHeight)));
        MsaGameActivity.nativeSet("custom_viewport_y", String.valueOf(Math.round(offset * screenHeight)));
        MsaGameActivity.nativeSet("video_force_aspect", "true");
        MsaGameActivity.nativeSet("video_aspect_ratio_auto", "false");
        MsaGameActivity.nativeSet("aspect_ratio_index", "23");
        Log.i("MSA", "autofit atas=" + top + " bawah=" + bottom + " asalAtas=" + topOrigin);
    }
}
