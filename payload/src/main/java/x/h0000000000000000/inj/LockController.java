package x.h0000000000000000.inj;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Full screen password gate injected in front of the host activities.
 *
 * Verification only ever sees the PBKDF2 digest from the config; the plaintext password
 * lives in the user's head. Failures escalate through a configurable lockout ladder and
 * can optionally close the host app after the last attempt.
 */
final class LockController {

    private static final Map<Activity, Boolean> VISIBLE =
            Collections.synchronizedMap(new WeakHashMap<Activity, Boolean>());
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static boolean unlocked;
    private static boolean armed;
    private static int attempts;

    private LockController() {
    }

    /** Called from the attachBaseContext hook: registers the resume guard as early as possible. */
    static void arm(final Activity activity, final Cfg cfg) {
        if (cfg == null || cfg.lock == null) {
            return;
        }
        synchronized (LockController.class) {
            if (armed) {
                return;
            }
            armed = true;
        }
        try {
            Application application = activity.getApplication();
            if (application == null) {
                return;
            }
            application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityCreated(Activity created, Bundle state) {
                }

                @Override
                public void onActivityStarted(Activity started) {
                }

                @Override
                public void onActivityResumed(Activity resumed) {
                    try {
                        if (cfg.lock != null && cfg.lock.always()) {
                            show(resumed, cfg);
                        }
                    } catch (Throwable ignored) {
                        // A resume guard failure must not break the host.
                    }
                }

                @Override
                public void onActivityPaused(Activity paused) {
                }

                @Override
                public void onActivityStopped(Activity stopped) {
                }

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle state) {
                }

                @Override
                public void onActivityDestroyed(Activity destroyed) {
                }
            });
        } catch (Throwable ignored) {
            // Without the guard the gate still shows from onCreate.
        }
    }

    static void show(final Activity activity, final Cfg cfg) {
        try {
            if (activity == null || cfg == null || cfg.lock == null) {
                return;
            }
            if (activity.isFinishing()) {
                return;
            }
            if (unlocked && !cfg.lock.always()) {
                return;
            }
            synchronized (VISIBLE) {
                if (VISIBLE.containsKey(activity)) {
                    return;
                }
                VISIBLE.put(activity, Boolean.TRUE);
            }
            Runnable task = new Runnable() {
                @Override
                public void run() {
                    try {
                        present(activity, cfg);
                    } catch (Throwable ignored) {
                        synchronized (VISIBLE) {
                            VISIBLE.remove(activity);
                        }
                    }
                }
            };
            if (Looper.myLooper() == Looper.getMainLooper()) {
                task.run();
            } else {
                activity.runOnUiThread(task);
            }
        } catch (Throwable ignored) {
            // Never break the host because of the gate.
        }
    }

    private static void present(final Activity activity, final Cfg cfg) {
        final Cfg.Lock spec = cfg.lock;
        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(spec.bg);
        int pad = Ui.dp(activity, 28);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams columnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        columnParams.gravity = Gravity.CENTER;
        root.addView(column, columnParams);

        if (!Ui.isBlank(spec.icon)) {
            column.addView(Ui.text(activity, spec.icon, spec.fg, 44, false));
        }

        TextView title = Ui.text(activity, Ui.isBlank(spec.title) ? "قفل التطبيق" : spec.title,
                spec.fg, 24, true);
        LinearLayout.LayoutParams titleParams = Ui.params(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = Ui.dp(activity, 14);
        column.addView(title, titleParams);

        if (!Ui.isBlank(spec.subtitle)) {
            TextView subtitle = Ui.text(activity, spec.subtitle,
                    Ui.mix(spec.fg, spec.bg, 0.35f), 14, false);
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 8);
            column.addView(subtitle, lp);
        }

        final EditText input = new EditText(activity);
        final PatternView pattern = "PATTERN".equalsIgnoreCase(spec.input)
                ? new PatternView(activity) : null;
        if (pattern != null) {
            pattern.setColors(spec.fg, spec.accent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 260));
            lp.topMargin = Ui.dp(activity, 26);
            column.addView(pattern, lp);
        } else {
            input.setInputType("NUMERIC".equalsIgnoreCase(spec.input)
                    ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD
                    : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setHint("••••");
            input.setTextColor(spec.fg);
            input.setHintTextColor(Ui.withAlpha(spec.fg, 0.35f));
            input.setTextSize(20);
            input.setGravity(Gravity.CENTER);
            input.setBackground(Ui.roundedStroke(activity,
                    Ui.mix(spec.bg, spec.fg, 0.08f), Ui.withAlpha(spec.accent, 0.55f), 18));
            input.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 14),
                    Ui.dp(activity, 18), Ui.dp(activity, 14));
            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 26);
            column.addView(input, lp);
        }

        final TextView feedback = Ui.text(activity, "", spec.accent, 13, false);
        LinearLayout.LayoutParams feedbackParams = Ui.params(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        feedbackParams.topMargin = Ui.dp(activity, 12);
        column.addView(feedback, feedbackParams);

        final Button unlock = new Button(activity);
        unlock.setText("فتح");
        unlock.setTextColor(Color.WHITE);
        unlock.setTextSize(16);
        unlock.setAllCaps(false);
        unlock.setBackground(Ui.rounded(activity, spec.accent, 26));
        LinearLayout.LayoutParams unlockParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 52));
        unlockParams.topMargin = Ui.dp(activity, 18);
        column.addView(unlock, unlockParams);

        final LinearLayout extra = new LinearLayout(activity);
        extra.setOrientation(LinearLayout.VERTICAL);
        extra.setGravity(Gravity.CENTER_HORIZONTAL);
        column.addView(extra);

        if (!Ui.isBlank(spec.forgotQuestion) || !Ui.isBlank(spec.forgotUrl)) {
            TextView forgot = Ui.text(activity, "نسيت كلمة المرور؟",
                    Ui.mix(spec.fg, spec.bg, 0.45f), 13, false);
            forgot.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 16),
                    Ui.dp(activity, 8), Ui.dp(activity, 8));
            forgot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    forgotPassword(activity, spec, dialog);
                }
            });
            extra.addView(forgot);
        }

        final Runnable submit = new Runnable() {
            @Override
            public void run() {
                String value = pattern != null ? pattern.pattern() : input.getText().toString();
                if (value.isEmpty()) {
                    feedback.setText("أدخل كلمة المرور أولاً");
                    return;
                }
                if (LockCrypto.verify(value, spec.salt, spec.verifier, spec.iterations)) {
                    unlocked = true;
                    attempts = 0;
                    if (pattern != null) {
                        pattern.reset();
                    }
                    input.setText("");
                    dismiss(dialog, activity);
                    return;
                }
                attempts++;
                feedback.setText(message(spec, attempts));
                if (pattern != null) {
                    pattern.reset();
                }
                input.setText("");
                if (attempts >= spec.maxAttempts) {
                    if (spec.exitAfterAttempts) {
                        dismiss(dialog, activity);
                        activity.finishAffinity();
                        return;
                    }
                    // The attempt that reaches the limit earns the last rung of the ladder; resetting
                    // first would hand the harshest failure the mildest wait and restart the ladder.
                    lockFor(spec, attempts, unlock, input);
                    attempts = 0;
                    return;
                }
                lockFor(spec, attempts, unlock, input);
            }
        };

        unlock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                submit.run();
            }
        });
        if (input != null) {
            input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
                @Override
                public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        submit.run();
                        return true;
                    }
                    return false;
                }
            });
        }
        if (pattern != null) {
            pattern.setListener(new PatternView.Listener() {
                @Override
                public void onPattern(String value) {
                    submit.run();
                }
            });
        }

        if (spec.biometric) {
            Button fingerprint = new Button(activity);
            fingerprint.setText("استخدام البصمة");
            fingerprint.setTextColor(spec.accent);
            fingerprint.setTextSize(14);
            fingerprint.setAllCaps(false);
            fingerprint.setBackground(Ui.roundedStroke(activity, Color.TRANSPARENT,
                    Ui.withAlpha(spec.accent, 0.5f), 26));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 48));
            lp.topMargin = Ui.dp(activity, 10);
            extra.addView(fingerprint, lp);
            if (!LockBiometric.available(activity)) {
                fingerprint.setVisibility(View.GONE);
            } else {
                fingerprint.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        LockBiometric.prompt(activity, new LockBiometric.Callback() {
                            @Override
                            public void onSuccess() {
                                unlocked = true;
                                attempts = 0;
                                dismiss(dialog, activity);
                            }

                            @Override
                            public void onFailure() {
                                feedback.setText("لم يتم التعرف على البصمة");
                            }
                        });
                    }
                });
            }
        }

        dialog.setContentView(root);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface instance, int keyCode, KeyEvent event) {
                return keyCode == KeyEvent.KEYCODE_BACK;
            }
        });
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(spec.bg));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface instance) {
                synchronized (VISIBLE) {
                    VISIBLE.remove(activity);
                }
            }
        });
        dialog.show();
        if (input != null) {
            input.requestFocus();
        }
    }

    private static String message(Cfg.Lock spec, int used) {
        String base = Ui.isBlank(spec.error) ? "كلمة المرور غير صحيحة" : spec.error;
        int left = Math.max(0, spec.maxAttempts - used);
        String template = Ui.isBlank(spec.remaining) ? "المحاولات المتبقية: {n}" : spec.remaining;
        return base + " · " + template.replace("{n}", String.valueOf(left));
    }

    private static void lockFor(final Cfg.Lock spec, int used, final Button unlock,
                                final EditText input) {
        int index = Math.min(Math.max(0, used - 1), spec.steps.size() - 1);
        final int seconds = spec.steps.get(index);
        if (seconds <= 0) {
            return;
        }
        unlock.setEnabled(false);
        if (input != null) {
            input.setEnabled(false);
        }
        final int[] remaining = {seconds};
        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (remaining[0] <= 0) {
                    unlock.setEnabled(true);
                    if (input != null) {
                        input.setEnabled(true);
                    }
                    unlock.setText("فتح");
                    return;
                }
                unlock.setText("انتظر " + remaining[0] + "ث");
                remaining[0]--;
                MAIN.postDelayed(this, 1000L);
            }
        };
        MAIN.post(tick);
    }

    private static void forgotPassword(final Activity activity, final Cfg.Lock spec,
                                       final Dialog gate) {
        if (!Ui.isBlank(spec.forgotQuestion) && !Ui.isBlank(spec.forgotVerifier)) {
            final EditText answer = new EditText(activity);
            answer.setHint("الجواب");
            answer.setTextColor(spec.fg);
            answer.setHintTextColor(Ui.withAlpha(spec.fg, 0.4f));
            answer.setBackground(Ui.roundedStroke(activity, Ui.mix(spec.bg, spec.fg, 0.08f),
                    Ui.withAlpha(spec.accent, 0.5f), 16));
            answer.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 12),
                    Ui.dp(activity, 16), Ui.dp(activity, 12));

            final Dialog dialog = new Dialog(activity);
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setBackgroundColor(spec.bg);
            box.setPadding(Ui.dp(activity, 24), Ui.dp(activity, 24),
                    Ui.dp(activity, 24), Ui.dp(activity, 24));

            TextView question = Ui.text(activity, spec.forgotQuestion, spec.fg, 16, true);
            question.setGravity(Gravity.START);
            box.addView(question);

            LinearLayout.LayoutParams lp = Ui.params(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 14);
            box.addView(answer, lp);

            final TextView error = Ui.text(activity, "", spec.accent, 12, false);
            box.addView(error);

            Button confirm = new Button(activity);
            confirm.setText("تأكيد");
            confirm.setTextColor(Color.WHITE);
            confirm.setBackground(Ui.rounded(activity, spec.accent, 24));
            LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 48));
            confirmParams.topMargin = Ui.dp(activity, 12);
            box.addView(confirm, confirmParams);

            confirm.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (LockCrypto.verify(answer.getText().toString(), spec.forgotSalt,
                            spec.forgotVerifier, spec.iterations)) {
                        unlocked = true;
                        attempts = 0;
                        try {
                            dialog.dismiss();
                        } catch (Throwable ignored) {
                            Logs.swallow("LockController", ignored);
                        }
                        dismiss(gate, activity);
                        return;
                    }
                    error.setText("الجواب غير صحيح");
                }
            });

            dialog.setContentView(box);
            dialog.setCancelable(true);
            dialog.show();
            return;
        }
        if (!Ui.isBlank(spec.forgotUrl)) {
            Actions.openUrl(activity, Actions.normalizeUrl(spec.forgotUrl));
        }
    }

    private static void dismiss(Dialog dialog, Activity activity) {
        try {
            dialog.dismiss();
        } catch (Throwable ignored) {
            // Already dismissed.
        }
        synchronized (VISIBLE) {
            VISIBLE.remove(activity);
        }
    }

    /** Test hook: forget the session unlock so a fresh gate can be exercised. */
    static void resetSession() {
        unlocked = false;
        attempts = 0;
        synchronized (VISIBLE) {
            VISIBLE.clear();
        }
    }

    static boolean isUnlocked() {
        return unlocked;
    }
}
