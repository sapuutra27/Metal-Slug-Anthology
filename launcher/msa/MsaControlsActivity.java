package com.retroarch.msa;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Toast;

public class MsaControlsActivity extends Activity {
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
        final MsaLayout layout = MsaLayout.load(this);
        MsaEditor editor = new MsaEditor(this, layout, new MsaEditor.Done() {
            @Override
            public void close(boolean save) {
                if (save) {
                    layout.save(MsaControlsActivity.this);
                    Toast.makeText(MsaControlsActivity.this, "Posisi tombol disimpan", Toast.LENGTH_SHORT).show();
                }
                finish();
            }
        });
        editor.setBackgroundColor(0xFF101410);
        setContentView(editor);
    }
}
