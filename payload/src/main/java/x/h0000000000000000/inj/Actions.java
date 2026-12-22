package x.h0000000000000000.inj;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Executes the user configured button actions. Never throws into the host app. */
final class Actions {

    private Actions() {
    }

    static void perform(Activity activity, Cfg cfg, String action, String value, String fallbackText) {
        try {
            String act = action == null ? "DISMISS" : action;
            if ("DISMISS".equals(act)) {
                return;
            }
            if ("EXIT".equals(act)) {
                activity.finishAffinity();
                return;
            }
            if ("URL".equals(act)) {
                openUrl(activity, normalizeUrl(value));
                return;
            }
            if ("TELEGRAM".equals(act)) {
                openUrl(activity, telegramUrl(value));
                return;
            }
            if ("WHATSAPP".equals(act)) {
                openUrl(activity, whatsappUrl(value, fallbackText));
                return;
            }
            if ("SHARE".equals(act)) {
                String text = Ui.isBlank(value) ? fallbackText : value;
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
                share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(Intent.createChooser(share, null));
                return;
            }
            if ("RATE".equals(act)) {
                openRate(activity);
                return;
            }
            if ("ACTIVITY".equals(act)) {
                openActivity(activity, value);
                return;
            }
        } catch (Throwable error) {
            toast(activity, "تعذر تنفيذ الإجراء");
        }
    }

    static void openUrl(Activity activity, String url) {
        if (Ui.isBlank(url)) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            activity.startActivity(intent);
        } catch (ActivityNotFoundException error) {
            toast(activity, "لا يوجد تطبيق يفتح هذا الرابط");
        } catch (Throwable error) {
            toast(activity, "تعذر فتح الرابط");
        }
    }

    static void openActivity(Activity activity, String className) {
        if (Ui.isBlank(className)) {
            return;
        }
        try {
            Intent intent = new Intent();
            intent.setClassName(activity, className);
            // Probing beats catching: the class may have been renamed or removed by the host build,
            // and an explicit intent to a missing component must say so rather than fail blindly.
            if (!canResolve(activity, intent)) {
                toast(activity, "الشاشة المطلوبة غير موجودة في هذا التطبيق");
                return;
            }
            activity.startActivity(intent);
        } catch (Throwable error) {
            toast(activity, "تعذر فتح الشاشة المطلوبة");
        }
    }

    /**
     * Opens the store listing of the host app, falling back to the web listing.
     *
     * The market URL is probed first: on devices without Play Store (or with a store that does not
     * answer {@code market://}) an exception-driven fallback never fires, because [openUrl] already
     * swallows the failure — the user would just see "no app can open this link".
     */
    static void openRate(Activity activity) {
        String pkg = activity.getPackageName();
        String market = "market://details?id=" + pkg;
        String web = "https://play.google.com/store/apps/details?id=" + pkg;
        openUrl(activity, canResolve(activity, new Intent(Intent.ACTION_VIEW, Uri.parse(market)))
                ? market : web);
    }

    static boolean canResolve(Context context, Intent intent) {
        try {
            return context.getPackageManager().resolveActivity(intent, 0) != null;
        } catch (Throwable error) {
            Logs.swallow("Actions.canResolve", error);
            return false;
        }
    }

    static String normalizeUrl(String value) {
        if (Ui.isBlank(value)) {
            return "";
        }
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://") || v.startsWith("market://")
                || v.startsWith("mailto:") || v.startsWith("tel:") || v.startsWith("tg://")) {
            return v;
        }
        return "https://" + v;
    }

    static String telegramUrl(String value) {
        if (Ui.isBlank(value)) {
            return "";
        }
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://") || v.startsWith("tg://")) {
            return v;
        }
        if (v.startsWith("@")) {
            v = v.substring(1);
        }
        return "https://t.me/" + v;
    }

    static String whatsappUrl(String value, String text) {
        if (Ui.isBlank(value)) {
            return "";
        }
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://")) {
            return v;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        if (digits.length() == 0) {
            return "https://wa.me/";
        }
        String url = "https://wa.me/" + digits;
        if (!Ui.isBlank(text)) {
            url += "?text=" + Uri.encode(text);
        }
        return url;
    }

    static void toast(Context context, String message) {
        try {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
            // A toast failure must never surface to the user as a crash.
        }
    }
}
