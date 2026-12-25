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
    private static final String KEY_DAY = "last_day";
    private static final String KEY_FAB_X = "fab_x";
    private static final String KEY_FAB_Y = "fab_y";

    /** Set once per process: the PER_SESSION frequency must not survive a restart. */
    private static volatile boolean sessionShown;

    private Store() {
    }

    /** Local calendar day as year * 1000 + day-of-year, so a new day is always a new value. */
    static int today() {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        return calendar.get(java.util.Calendar.YEAR) * 1000 + calendar.get(java.util.Calendar.DAY_OF_YEAR);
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
        sessionShown = true;
        p.edit()
                .putInt(KEY_COUNT, next)
                .putInt(KEY_DAY, today())
                .putLong(KEY_VERSION, versionCode)
                .putLong(KEY_FIRST, p.getLong(KEY_FIRST, 0L) == 0L
                        ? System.currentTimeMillis() : p.getLong(KEY_FIRST, 0L))
                .apply();
    }

    static boolean shouldShow(Context context, Cfg.Dialog dialog, long versionCode) {
        SharedPreferences p = prefs(context);
        int attempts = p.getInt(KEY_ATTEMPT, 0) + 1;
        if (Schedule.EVERY_N.equals(dialog.frequency)) {
            p.edit().putInt(KEY_ATTEMPT, attempts).apply();
        }
        return decide(p, dialog, versionCode, attempts);
    }

    /**
     * The same answer as {@link #shouldShow} without touching the counter, for callers that ask
     * before deciding to act (the exit interceptor). Asking twice must not skip a scheduled show.
     */
    static boolean peekShouldShow(Context context, Cfg.Dialog dialog, long versionCode) {
        SharedPreferences p = prefs(context);
        return decide(p, dialog, versionCode, p.getInt(KEY_ATTEMPT, 0) + 1);
    }

    private static boolean decide(SharedPreferences p, Cfg.Dialog dialog, long versionCode,
                                  int attempts) {
        return Schedule.shouldShow(
                dialog.frequency,
                dialog.everyN,
                versionCode,
                p.getInt(KEY_COUNT, 0),
                attempts,
                p.getLong(KEY_VERSION, -1L),
                p.getInt(KEY_DAY, 0),
                today(),
                sessionShown,
                p.getBoolean(KEY_NEVER, false));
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
