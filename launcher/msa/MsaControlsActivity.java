package com.retroarch.msa;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

public class MsaControlsActivity extends Activity {
    private MsaLayout layout;
    private EditorView editor;
    private TextView label;
    private SeekBar sizeBar;
    private Button visBtn;
    private int sel = MsaLayout.CROSS;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams cut = getWindow().getAttributes();
            MsaVideo.cutout(cut);
            getWindow().setAttributes(cut);
        }
        layout = MsaLayout.load(this);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF101410);
        editor = new EditorView(this);
        root.addView(editor, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0xCC000000);
        bar.setPadding(16, 8, 16, 8);

        label = new TextView(this);
        label.setTextColor(0xFFFFB347);
        label.setTextSize(14f);
        label.setMinWidth(180);
        bar.addView(label);

        TextView sz = new TextView(this);
        sz.setText("Ukuran");
        sz.setTextColor(Color.WHITE);
        sz.setPadding(16, 0, 8, 0);
        bar.addView(sz);

        sizeBar = new SeekBar(this);
        sizeBar.setMax(56);
        sizeBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) {
                    resize((p + 4) / 100f);
                    editor.invalidate();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        bar.addView(sizeBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        bar.addView(buttons);

        visBtn = new Button(this);
        visBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                layout.v[sel] = !layout.v[sel];
                sync();
            }
        });
        buttons.addView(visBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button reset = new Button(this);
        reset.setText("Reset");
        reset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                layout.reset();
                sync();
            }
        });
        buttons.addView(reset, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button save = new Button(this);
        save.setText("Simpan");
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                layout.save(MsaControlsActivity.this);
                Toast.makeText(MsaControlsActivity.this, "Posisi tombol disimpan", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
        buttons.addView(save, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(360 * getResources().getDisplayMetrics().density), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        final float[] grab = new float[2];
        bar.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    grab[0] = v.getTranslationX() - e.getRawX();
                    grab[1] = v.getTranslationY() - e.getRawY();
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    v.setTranslationX(grab[0] + e.getRawX());
                    v.setTranslationY(grab[1] + e.getRawY());
                }
                return true;
            }
        });
        final Button group = new Button(this);
        group.setText("XO: Gabung");
        group.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                grouped = !grouped;
                group.setText(grouped ? "XO: Gabung" : "XO: Pisah");
            }
        });
        buttons.addView(group, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar, lp);
        setContentView(root);
        sync();
    }

    private boolean grouped = true;

    private void resize(float size) {
        if (!grouped || sel < MsaLayout.CROSS || sel > MsaLayout.TRIANGLE) {
            layout.s[sel] = size;
            return;
        }
        float ratio = size / layout.s[sel];
        float cx = 0f;
        float cy = 0f;
        for (int i = MsaLayout.CROSS; i <= MsaLayout.TRIANGLE; i++) {
            cx += layout.x[i] / 4f;
            cy += layout.y[i] / 4f;
        }
        for (int i = MsaLayout.CROSS; i <= MsaLayout.TRIANGLE; i++) {
            layout.s[i] = MsaLayout.clamp(layout.s[i] * ratio, 0.04f, 0.6f);
            layout.x[i] = MsaLayout.clamp(cx + (layout.x[i] - cx) * ratio, 0.02f, 0.98f);
            layout.y[i] = MsaLayout.clamp(cy + (layout.y[i] - cy) * ratio, 0.02f, 0.98f);
        }
    }

    private void sync() {
        label.setText("Dipilih: " + MsaLayout.NAMES[sel]);
        sizeBar.setProgress(Math.max(0, Math.min(56, Math.round(layout.s[sel] * 100f) - 4)));
        visBtn.setText(layout.v[sel] ? "Sembunyikan" : "Tampilkan");
        editor.invalidate();
    }

    private final class EditorView extends View {
        private final Paint fill = MsaLayout.newFill(70);
        private final Paint fillSel = MsaLayout.newFill(140);
        private final Paint line = MsaLayout.newLine(3f);
        private final Paint text = MsaLayout.newText();
        private final Paint ghost = MsaLayout.newFill(20);
        private float dx, dy;
        private boolean dragging;

        EditorView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas cv) {
            int W = getWidth();
            int H = getHeight();
            for (int k = 0; k < MsaLayout.COUNT; k++) {
                int i = k == 0 ? MsaLayout.ZONE : k - 1;
                float size = layout.s[i] * H;
                boolean on = layout.v[i];
                MsaLayout.draw(cv, i, layout.x[i] * W, layout.y[i] * H, size, on ? (i == sel ? fillSel : fill) : ghost, line, text);
            }
        }

        private int hit(float px, float py) {
            int W = getWidth();
            int H = getHeight();
            int best = -1;
            float bestD = Float.MAX_VALUE;
            for (int i = 0; i < MsaLayout.ZONE; i++) {
                float size = layout.s[i] * H;
                float r = Math.max(size * 0.8f, 40f);
                float ddx = px - layout.x[i] * W;
                float ddy = py - layout.y[i] * H;
                float d = ddx * ddx + ddy * ddy;
                if (d <= r * r && d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            float zone = layout.s[MsaLayout.ZONE] * H;
            if (best < 0 && Math.abs(px - layout.x[MsaLayout.ZONE] * W) <= zone * 0.6f
                    && Math.abs(py - layout.y[MsaLayout.ZONE] * H) <= zone * 0.5f) {
                best = MsaLayout.ZONE;
            }
            return best;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int W = getWidth();
            int H = getHeight();
            if (W <= 0 || H <= 0) return false;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    int h = hit(e.getX(), e.getY());
                    if (h >= 0) {
                        sel = h;
                        dx = layout.x[h] * W - e.getX();
                        dy = layout.y[h] * H - e.getY();
                        dragging = true;
                        sync();
                    } else {
                        dragging = false;
                    }
                    return true;
                }
                case MotionEvent.ACTION_MOVE:
                    if (dragging) {
                        float mx = (e.getX() + dx) / W - layout.x[sel];
                        float my = (e.getY() + dy) / H - layout.y[sel];
                        boolean face = grouped && sel >= MsaLayout.CROSS && sel <= MsaLayout.TRIANGLE;
                        for (int i = 0; i < MsaLayout.COUNT; i++) {
                            if (i != sel && !(face && i >= MsaLayout.CROSS && i <= MsaLayout.TRIANGLE)) continue;
                            layout.x[i] = MsaLayout.clamp(layout.x[i] + mx, 0.02f, 0.98f);
                            layout.y[i] = MsaLayout.clamp(layout.y[i] + my, 0.02f, 0.98f);
                        }
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
                default:
                    return true;
            }
        }
    }
}
