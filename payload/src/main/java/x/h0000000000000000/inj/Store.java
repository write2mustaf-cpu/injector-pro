package x.h0000000000000000.inj;

import android.content.Context;
import android.content.SharedPreferences;

/** Persistence for show counters and the floating button position. */
final class Store {

    private static final String FILE = "haqin_inj_state";
    private static final String KEY_COUNT = "show_count";
    private static final String KEY_ATTEMPT = "attempt_count";
    private static final String KEY_FIRST = "first_shown_at";
    private static final String KEY_VERSION = "last_version";
    private static final String KEY_NEVER = "never_again";
    private static final String KEY_FAB_X = "fab_x";
    private static final String KEY_FAB_Y = "fab_y";

    private Store() {
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static boolean neverAgain(Context context) {
        return prefs(context).getBoolean(KEY_NEVER, false);
    }

    static void setNeverAgain(Context context) {
        prefs(context).edit().putBoolean(KEY_NEVER, true).apply();
    }

    static int showCount(Context context) {
        return prefs(context).getInt(KEY_COUNT, 0);
    }

    static void markShown(Context context, long versionCode) {
        SharedPreferences p = prefs(context);
        int next = p.getInt(KEY_COUNT, 0) + 1;
        p.edit()
                .putInt(KEY_COUNT, next)
                .putLong(KEY_VERSION, versionCode)
                .putLong(KEY_FIRST, p.getLong(KEY_FIRST, 0L) == 0L
                        ? System.currentTimeMillis() : p.getLong(KEY_FIRST, 0L))
                .apply();
    }

    static boolean shouldShow(Context context, Cfg.Dialog dialog, long versionCode) {
        if (neverAgain(context)) {
            return false;
        }
        SharedPreferences p = prefs(context);
        int count = p.getInt(KEY_COUNT, 0);
        String frequency = dialog.frequency == null ? "EVERY" : dialog.frequency;
        if ("FIRST".equals(frequency)) {
            return count == 0;
        }
        if ("EVERY_N".equals(frequency)) {
            // Counted on every attempt, not on every show: counting shows would freeze the
            // counter as soon as one attempt is suppressed, turning "every N" into "once".
            int n = Math.max(1, dialog.everyN);
            int attempts = p.getInt(KEY_ATTEMPT, 0) + 1;
            p.edit().putInt(KEY_ATTEMPT, attempts).apply();
            return (attempts - 1) % n == 0;
        }
        if ("PER_VERSION".equals(frequency)) {
            return p.getLong(KEY_VERSION, -1L) != versionCode;
        }
        return true;
    }

    static float fabX(Context context, float fallback) {
        return prefs(context).getFloat(KEY_FAB_X, fallback);
    }

    static float fabY(Context context, float fallback) {
        return prefs(context).getFloat(KEY_FAB_Y, fallback);
    }

    static void saveFab(Context context, float x, float y) {
        prefs(context).edit().putFloat(KEY_FAB_X, x).putFloat(KEY_FAB_Y, y).apply();
    }

    /** Generic key/value used by the SAVE event and the CONDITION check. */
    static void put(Context context, String key, String value) {
        if (key == null || key.isEmpty()) {
            return;
        }
        prefs(context).edit().putString(key, value == null ? "" : value).apply();
    }

    static int getInt(Context context, String key, int fallback) {
        try {
            return prefs(context).getInt(key, fallback);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static void putInt(Context context, String key, int value) {
        prefs(context).edit().putInt(key, value).apply();
    }
}
