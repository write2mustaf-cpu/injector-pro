package x.h0000000000000000.inj;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.List;

/**
 * Runs a button action chain in order. Every step is isolated: a failing step is skipped
 * and the rest of the chain still runs, so a broken link can never block "close dialog".
 */
final class Events {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Events() {
    }

    /** Runs [chain] from [index] onwards, invoking [close] when a CLOSE step is reached. */
    static void run(final Activity activity, final Cfg cfg, final List<Cfg.Event> chain,
                    final int index, final int dialogIndex, final Runnable close) {
        if (activity == null || chain == null || index >= chain.size()) {
            return;
        }
        final Cfg.Event event = chain.get(index);
        Runnable next = new Runnable() {
            @Override
            public void run() {
                Events.run(activity, cfg, chain, index + 1, dialogIndex, close);
            }
        };
        try {
            if (event == null) {
                next.run();
                return;
            }
            String type = event.type == null ? "CLOSE" : event.type.toUpperCase();
            if ("CLOSE".equals(type)) {
                safeClose(close);
                next.run();
                return;
            }
            if ("DELAY".equals(type)) {
                long millis = parseLong(event.value, 300L);
                MAIN.postDelayed(next, Math.max(0L, Math.min(millis, 60000L)));
                return;
            }
            if ("URL".equals(type)) {
                Actions.openUrl(activity, Actions.normalizeUrl(event.value));
            } else if ("PACKAGE".equals(type)) {
                openPackage(activity, event.value, event.value2);
            } else if ("CALL".equals(type)) {
                dial(activity, event.value);
            } else if ("COPY".equals(type)) {
                copy(activity, event.value);
            } else if ("SHARE".equals(type)) {
                share(activity, event.value);
            } else if ("RATE".equals(type)) {
                rate(activity);
            } else if ("ACTIVITY".equals(type)) {
                Actions.openActivity(activity, event.value);
            } else if ("BROADCAST".equals(type)) {
                broadcast(activity, event.value);
            } else if ("SAVE".equals(type)) {
                Store.put(activity, event.key, event.value);
            } else if ("DIALOG".equals(type)) {
                safeClose(close);
                DialogController.show(activity, cfg, (int) parseLong(event.value, 0L), false);
            } else if ("CONDITION".equals(type)) {
                boolean matched = condition(activity, event);
                Events.run(activity, cfg, matched ? event.then : event.otherwise, 0, dialogIndex, close);
            } else if ("TOAST".equals(type)) {
                Actions.toast(activity, event.value);
            } else if ("EXIT".equals(type)) {
                safeClose(close);
                activity.finishAffinity();
                return;
            } else if ("SNOOZE".equals(type)) {
                snooze(activity, cfg, dialogIndex, event, close);
                return;
            }
            next.run();
        } catch (Throwable ignored) {
            // Keep the chain alive; a single bad step must not swallow the rest.
            try {
                next.run();
            } catch (Throwable ignoredAgain) {
                // Nothing else to do.
            }
        }
    }

    private static boolean condition(Activity activity, Cfg.Event event) {
        if (Ui.isBlank(event.key)) {
            return false;
        }
        SharedPreferences prefs = Store.prefs(activity);
        if (!prefs.contains(event.key)) {
            return false;
        }
        if (Ui.isBlank(event.value2)) {
            return true;
        }
        String stored = prefs.getString(event.key, "");
        return event.value2.equals(stored);
    }

    private static void snooze(final Activity activity, final Cfg cfg, final int dialogIndex,
                               Cfg.Event event, Runnable close) {
        final int seconds = (int) Math.max(1L, parseLong(event.value, 60L));
        final int max = (int) parseLong(event.value2, 0L);
        String key = "snooze_" + dialogIndex;
        int used = Store.getInt(activity, key, 0);
        safeClose(close);
        if (max > 0 && used >= max) {
            Actions.toast(activity, "لا يمكن التأجيل أكثر من ذلك");
            return;
        }
        Store.putInt(activity, key, used + 1);
        Actions.toast(activity, "سيُعرض مجدداً بعد " + seconds + " ثانية");
        MAIN.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    DialogController.show(activity, cfg, dialogIndex, true);
                } catch (Throwable ignored) {
                    // The host may have moved on; nothing to restore.
                }
            }
        }, seconds * 1000L);
    }

    private static void safeClose(Runnable close) {
        if (close == null) {
            return;
        }
        try {
            close.run();
        } catch (Throwable ignored) {
            // Dismissing twice is harmless.
        }
    }

    static void openPackage(Activity activity, String packageName, String fallbackMessage) {
        if (Ui.isBlank(packageName)) {
            return;
        }
        String target = packageName.trim();
        try {
            Intent intent = activity.getPackageManager().getLaunchIntentForPackage(target);
            if (intent == null) {
                throw new IllegalStateException("not installed");
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable error) {
            String message = Ui.isBlank(fallbackMessage)
                    ? "التطبيق غير مثبت على الجهاز" : fallbackMessage;
            Actions.toast(activity, message);
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=" + target)));
            } catch (Throwable ignored) {
                // No market app: the toast already explained the situation.
            }
        }
    }

    static void dial(Activity activity, String number) {
        if (Ui.isBlank(number)) {
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + clean(number)));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable error) {
            Actions.toast(activity, "تعذر فتح تطبيق الهاتف");
        }
    }

    static void copy(Context context, String text) {
        try {
            ClipboardManager manager = (ClipboardManager) context.getSystemService(
                    Context.CLIPBOARD_SERVICE);
            if (manager == null) {
                return;
            }
            manager.setPrimaryClip(ClipData.newPlainText("haqin", text == null ? "" : text));
            Actions.toast(context, "تم النسخ");
        } catch (Throwable ignored) {
            Actions.toast(context, "تعذر النسخ");
        }
    }

    static void share(Activity activity, String text) {
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
            share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(Intent.createChooser(share, null));
        } catch (Throwable error) {
            Actions.toast(activity, "تعذر فتح قائمة المشاركة");
        }
    }

    static void rate(Activity activity) {
        String pkg = activity.getPackageName();
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable error) {
            Actions.openUrl(activity, "https://play.google.com/store/apps/details?id=" + pkg);
        }
    }

    static void broadcast(Activity activity, String action) {
        if (Ui.isBlank(action)) {
            return;
        }
        try {
            Intent intent = new Intent(action.trim());
            intent.setPackage(activity.getPackageName());
            activity.sendBroadcast(intent);
        } catch (Throwable error) {
            Actions.toast(activity, "تعذر إرسال الحدث");
        }
    }

    private static String clean(String value) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '+' || (c >= '0' && c <= '9')) {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value == null ? "" : value.trim());
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}
