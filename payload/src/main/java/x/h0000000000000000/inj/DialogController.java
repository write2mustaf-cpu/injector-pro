package x.h0000000000000000.inj;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.WeakHashMap;

/** Builds and shows the injected dialog. Every failure is swallowed on purpose. */
final class DialogController {

    private static final WeakHashMap<Activity, Boolean> ACTIVE = new WeakHashMap<Activity, Boolean>();

    /** Delayed presentations, so a screen that dies before the delay expires can cancel its own. */
    private static final WeakHashMap<Activity, Runnable> PENDING = new WeakHashMap<Activity, Runnable>();

    private DialogController() {
    }

    static void show(final Activity activity, final Cfg cfg, final boolean force) {
        show(activity, cfg, 0, force);
    }

    static void show(final Activity activity, final Cfg cfg, final int dialogIndex,
                     final boolean force) {
        final Cfg.Dialog target = cfg == null ? null : cfg.dialogAt(dialogIndex);
        if (activity == null || cfg == null || target == null) {
            return;
        }
        if (activity.isFinishing() || isDestroyed(activity)) {
            return;
        }
        synchronized (ACTIVE) {
            if (ACTIVE.containsKey(activity)) {
                return;
            }
            ACTIVE.put(activity, Boolean.TRUE);
        }
        Runnable task = new Runnable() {
            @Override
            public void run() {
                synchronized (PENDING) {
                    PENDING.remove(activity);
                }
                boolean presented = false;
                try {
                    // The screen may have been finished or rotated away during the delay.
                    if (!activity.isFinishing() && !isDestroyed(activity)) {
                        presented = present(activity, cfg, dialogIndex, target, force);
                    }
                } catch (Throwable error) {
                    // The host app must keep running even if the dialog cannot be shown.
                } finally {
                    if (!presented) {
                        synchronized (ACTIVE) {
                            ACTIVE.remove(activity);
                        }
                    }
                }
            }
        };
        int delay = Math.max(0, target.delaySeconds);
        if (delay > 0) {
            synchronized (PENDING) {
                PENDING.put(activity, task);
            }
            new Handler(Looper.getMainLooper()).postDelayed(task, delay * 1000L);
        } else if (Looper.myLooper() == Looper.getMainLooper()) {
            task.run();
        } else {
            activity.runOnUiThread(task);
        }
    }

    /**
     * Whether a dialog would be shown right now, without consuming a schedule slot or a counter.
     * The exit interceptor uses it to avoid swallowing a back press that shows nothing.
     */
    static boolean canShow(Activity activity, Cfg cfg, int dialogIndex) {
        try {
            Cfg.Dialog spec = cfg == null ? null : cfg.dialogAt(dialogIndex);
            if (activity == null || spec == null) {
                return false;
            }
            if (activity.isFinishing() || isDestroyed(activity)) {
                return false;
            }
            synchronized (ACTIVE) {
                if (ACTIVE.containsKey(activity)) {
                    return false;
                }
            }
            return Store.peekShouldShow(activity, spec, versionCode(activity));
        } catch (Throwable error) {
            Logs.swallow("DialogController.canShow", error);
            return false;
        }
    }

    /** Drops any dialog waiting for this screen and frees its slot, so a new instance can show. */
    static void cancel(Activity activity) {
        if (activity == null) {
            return;
        }
        Runnable pending;
        synchronized (PENDING) {
            pending = PENDING.remove(activity);
        }
        if (pending != null) {
            try {
                new Handler(Looper.getMainLooper()).removeCallbacks(pending);
            } catch (Throwable error) {
                Logs.swallow("DialogController.cancel", error);
            }
        }
        synchronized (ACTIVE) {
            ACTIVE.remove(activity);
        }
    }

    private static boolean present(final Activity activity, final Cfg cfg, final int dialogIndex,
                                   final Cfg.Dialog spec, boolean force) {
        long version = versionCode(activity);
        if (!force && !Store.shouldShow(activity, spec, version)) {
            return false;
        }

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(activity);
        int outer = Ui.dp(activity, 20);
        root.setPadding(outer, outer, outer, outer);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(activity, spec.bg, spec.cornerDp));
        card.setElevation(Ui.dp(activity, spec.elevationDp));
        int padH = Ui.dp(activity, 24);
        card.setPadding(padH, Ui.dp(activity, 26), padH, Ui.dp(activity, 20));
        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!Ui.isBlank(spec.icon)) {
            TextView icon = Ui.text(activity, spec.icon, spec.fg, 40, false);
            card.addView(icon, Ui.params(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        Bitmap bitmap = decodeImage(spec.image);
        if (bitmap != null) {
            ImageView image = new ImageView(activity);
            image.setImageBitmap(bitmap);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setAdjustViewBounds(true);
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 150));
            lp.bottomMargin = Ui.dp(activity, 12);
            card.addView(image, lp);
        }

        if (!Ui.isBlank(spec.title)) {
            TextView title = Ui.text(activity, spec.title, spec.fg, 21, true);
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 12);
            card.addView(title, lp);
        }

        if (!Ui.isBlank(spec.message)) {
            TextView message = Ui.text(activity, spec.message,
                    Ui.mix(spec.fg, spec.bg, 0.15f), spec.textSizeSp, false);
            message.setGravity(Gravity.CENTER);
            message.setAutoLinkMask(Linkify.WEB_URLS | Linkify.EMAIL_ADDRESSES | Linkify.PHONE_NUMBERS);
            message.setLinkTextColor(spec.accent);
            message.setLinksClickable(true);
            message.setMovementMethod(LinkMovementMethod.getInstance());
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 10);
            card.addView(message, lp);
        }

        final CheckBox dontShow = new CheckBox(activity);
        if (spec.dontShowAgain) {
            dontShow.setText("لا تعرض مجدداً");
            dontShow.setTextColor(Ui.mix(spec.fg, spec.bg, 0.2f));
            dontShow.setTextSize(13);
            dontShow.setButtonTintList(ColorStateList.valueOf(spec.accent));
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 12);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            card.addView(dontShow, lp);
        }

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(spec.buttons.size() >= 3
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonsParams = Ui.params(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsParams.topMargin = Ui.dp(activity, 20);
        card.addView(buttons, buttonsParams);

        for (int i = 0; i < spec.buttons.size(); i++) {
            final Cfg.Btn buttonSpec = spec.buttons.get(i);
            TextView button = buildButton(activity, spec, buttonSpec);
            LinearLayout.LayoutParams lp;
            if (buttons.getOrientation() == LinearLayout.HORIZONTAL) {
                lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (i > 0) {
                    lp.setMarginStart(Ui.dp(activity, 10));
                }
            } else {
                lp = Ui.params(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) {
                    lp.topMargin = Ui.dp(activity, 10);
                }
            }
            button.setLayoutParams(lp);
            final Runnable close = new Runnable() {
                @Override
                public void run() {
                    try {
                        dialog.dismiss();
                    } catch (Throwable ignored) {
                        Logs.swallow("DialogController", ignored);
                    }
                }
            };
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (buttonSpec.hasChain()) {
                        Events.run(activity, cfg, buttonSpec.events, 0, dialogIndex, close);
                        return;
                    }
                    close.run();
                    Actions.perform(activity, cfg, buttonSpec.action, buttonSpec.value, spec.message);
                }
            });
            if (buttonSpec.hasLongChain()) {
                button.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View view) {
                        Events.run(activity, cfg, buttonSpec.longEvents, 0, dialogIndex, close);
                        return true;
                    }
                });
            }
            buttons.addView(button);
        }

        if (spec.cancelable) {
            TextView close = Ui.text(activity, "\u2715", Ui.mix(spec.fg, spec.bg, 0.45f), 17, false);
            close.setPadding(Ui.dp(activity, 10), Ui.dp(activity, 10),
                    Ui.dp(activity, 10), Ui.dp(activity, 10));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.topMargin = Ui.dp(activity, 26);
            lp.setMarginEnd(Ui.dp(activity, 20));
            close.setLayoutParams(lp);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    try {
                        dialog.dismiss();
                    } catch (Throwable ignored) {
                        Logs.swallow("DialogController", ignored);
                    }
                }
            });
            root.addView(close);
        }

        dialog.setContentView(root);
        dialog.setCancelable(spec.cancelable);
        dialog.setCanceledOnTouchOutside(spec.cancelable);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.dimAmount = 0.55f;
            attrs.width = WindowManager.LayoutParams.MATCH_PARENT;
            attrs.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.setAttributes(attrs);
        }

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface ignored) {
                synchronized (ACTIVE) {
                    ACTIVE.remove(activity);
                }
                try {
                    if (spec.dontShowAgain && dontShow.isChecked()) {
                        Store.setNeverAgain(activity);
                    }
                } catch (Throwable ignoredError) {
                    Logs.swallow("DialogController", ignoredError);
                }
            }
        });

        dialog.show();
        Store.markShown(activity, version);
        return true;
    }

    private static TextView buildButton(Context context, Cfg.Dialog spec, Cfg.Btn button) {
        TextView view = Ui.text(context, button.label,
                button.primary ? Color.WHITE : spec.accent, 16, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(Ui.dp(context, 16), Ui.dp(context, 15),
                Ui.dp(context, 16), Ui.dp(context, 15));
        view.setClickable(true);
        view.setFocusable(true);
        Drawable content = button.primary
                ? Ui.rounded(context, spec.accent, 16)
                : Ui.roundedStroke(context, Ui.withAlpha(spec.accent, 0.08f),
                        Ui.withAlpha(spec.accent, 0.55f), 16);
        view.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Ui.withAlpha(
                        button.primary ? Color.WHITE : spec.accent, 0.25f)),
                content, null));
        return view;
    }

    private static Bitmap decodeImage(String base64) {
        if (Ui.isBlank(base64)) {
            return null;
        }
        try {
            byte[] raw = Base64.decode(base64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(raw, 0, raw.length);
        } catch (Throwable error) {
            return null;
        }
    }

    static long versionCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= 28) {
                return info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (Throwable error) {
            return 0L;
        }
    }

    static boolean isDestroyed(Activity activity) {
        try {
            return activity.isDestroyed();
        } catch (Throwable ignored) {
            return false;
        }
    }
}
