package x.h0000000000000000.inj;

import android.util.Log;

/**
 * The payload must never crash the host application, so every entry point swallows failures.
 * Recording them here keeps the failure visible in logcat instead of vanishing.
 */
final class Logs {

    private static final String TAG = "HaqinPro";

    private Logs() {
    }

    static void swallow(String where, Throwable error) {
        try {
            Log.w(TAG, "injection step failed: " + where, error);
        } catch (Throwable ignored) {
            // Logging itself is best effort; nothing else may propagate into the host app.
        }
    }
}
