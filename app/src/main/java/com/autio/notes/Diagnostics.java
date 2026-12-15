package com.autio.notes;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Date;

final class Diagnostics {
    static final String FILE = "diagnostics.log";
    static boolean enabled(Context ctx) {
        return ctx.getSharedPreferences("diagnostics", 0).getBoolean("enabled", false);
    }

    static synchronized void log(Context ctx, String message) {
        if (!enabled(ctx)) return;
        File file = new File(ctx.getFilesDir(), FILE);
        try (FileOutputStream out = new FileOutputStream(file, file.length() < 128 * 1024)) {
            out.write((new Date() + " " + message + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            android.util.Log.w("AutioDiagnostics", "Could not write diagnostics", e);
        }
    }

    static void error(Context ctx, String operation, Throwable error) {
        log(ctx, operation + ": " + error.getClass().getSimpleName() + ": " + error.getMessage());
    }
}
