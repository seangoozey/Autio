package com.autio.notes;

import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.widget.*;
import java.io.File;
import java.nio.file.Files;

public class DiagnosticsActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = Ui.column(this);
        int padding = Ui.dp(this, 24);
        root.setPadding(padding, padding, padding, padding);
        Button back = Ui.button(this, "Settings", "back", Ui.MINT, Ui.BG, 0);
        root.addView(back);
        back.setOnClickListener(v -> finish());
        root.addView(Ui.text(this, "Diagnostics", 28, Ui.TEXT));
        Switch enabled = new Switch(this);
        enabled.setText("Log diagnostics");
        enabled.setChecked(Diagnostics.enabled(this));
        root.addView(enabled);
        root.addView(Ui.text(this, "Keeps recent recording, routing and delivery events on this phone. Logs contain no audio.", 15, Ui.MUTED));
        enabled.setOnCheckedChangeListener((button, on) -> {
            getSharedPreferences("diagnostics", 0).edit().putBoolean("enabled", on).apply();
            if (on) Diagnostics.log(this, "Diagnostics enabled; Android SDK " + android.os.Build.VERSION.SDK_INT);
        });
        TextView report = Ui.text(this, "", 14, Ui.TEXT);
        report.setTextIsSelectable(true);
        Button refresh = Ui.button(this, "Refresh log", null, Ui.MINT, Ui.SURFACE, Ui.LINE);
        root.addView(refresh);
        refresh.setOnClickListener(v -> refresh(report));
        root.addView(report);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        Ui.install(this, scroll);
        refresh(report);
    }

    private void refresh(TextView report) {
        try {
            File file = new File(getFilesDir(), Diagnostics.FILE);
            report.setText(file.exists() ? new String(Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8) : "No diagnostic events yet.");
        } catch (java.io.IOException e) {
            report.setText("Could not read the diagnostic log.");
        }
    }
}
