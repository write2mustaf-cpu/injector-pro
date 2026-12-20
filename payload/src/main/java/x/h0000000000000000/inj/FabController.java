package x.h0000000000000000.inj;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.WeakHashMap;

/**
 * Injected button. [Cfg.Fab#mode] selects where it lives: an overlay pinned above the host
 * content (draggable, remembers its place) or a real button anchored inside the content.
 */
final class FabController {

    private static final WeakHashMap<Activity, Boolean> ATTACHED = new WeakHashMap<Activity, Boolean>();

    private FabController() {
    }

    static void attach(final Activity activity, final Cfg cfg) {
        if (activity == null || cfg == null || cfg.fab == null) {
            return;
        }
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        final ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        synchronized (ATTACHED) {
            if (ATTACHED.containsKey(activity)) {
                return;
            }
            ATTACHED.put(activity, Boolean.TRUE);
        }
        if ("MENU".equalsIgnoreCase(cfg.fab.mode)) {
            // The menu entry is added by MenuController from onCreateOptionsMenu.
            return;
        }
        if ("INLINE".equalsIgnoreCase(cfg.fab.mode)) {
            attachInline(activity, cfg, content);
            return;
        }

        final Cfg.Fab spec = cfg.fab;
        final FrameLayout overlay = new FrameLayout(activity);
        overlay.setClipChildren(false);
        content.addView(overlay, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final TextView fab = new TextView(activity);
        fab.setText(Ui.isBlank(spec.icon) ? "\u2605" : spec.icon);
        fab.setTextSize(24);
        fab.setTextColor(0xFFFFFFFF);
        fab.setGravity(Gravity.CENTER);
        fab.setIncludeFontPadding(false);
        final int size = Ui.dp(activity, 56);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Ui.withAlpha(spec.color, spec.alpha / 100f));
        if ("CIRCLE".equals(spec.shape)) {
            background.setShape(GradientDrawable.OVAL);
        } else {
            background.setShape(GradientDrawable.RECTANGLE);
            background.setCornerRadius(Ui.dp(activity, "SQUARE".equals(spec.shape) ? 8 : 18));
        }
        fab.setBackground(background);
        fab.setElevation(Ui.dp(activity, 8));

        final FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
        lp.gravity = Gravity.TOP | Gravity.START;
        overlay.addView(fab, lp);

        final int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
        final float[] startRaw = new float[2];
        final float[] startTranslation = new float[2];
        final boolean[] dragged = new boolean[1];

        fab.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startRaw[0] = event.getRawX();
                        startRaw[1] = event.getRawY();
                        startTranslation[0] = view.getTranslationX();
                        startTranslation[1] = view.getTranslationY();
                        dragged[0] = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - startRaw[0];
                        float dy = event.getRawY() - startRaw[1];
                        if (!dragged[0] && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                            dragged[0] = true;
                        }
                        if (dragged[0]) {
                            view.setTranslationX(startTranslation[0] + dx);
                            view.setTranslationY(startTranslation[1] + dy);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragged[0]) {
                            clamp(view, overlay);
                            save(activity, view, overlay);
                        } else {
                            Actions.perform(activity, cfg, spec.action, spec.value, null);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });

        overlay.post(new Runnable() {
            @Override
            public void run() {
                int width = overlay.getWidth();
                int height = overlay.getHeight();
                if (width <= 0 || height <= 0) {
                    return;
                }
                float x = Store.fabX(activity, spec.x);
                float y = Store.fabY(activity, spec.y);
                fab.setTranslationX(clampValue(x * (width - size), 0, Math.max(0, width - size)));
                fab.setTranslationY(clampValue(y * (height - size), 0, Math.max(0, height - size)));
            }
        });
    }

    /** A non-draggable button that sits at the bottom of the host content, like a real action. */
    private static void attachInline(final Activity activity, final Cfg cfg, final ViewGroup content) {
        final Cfg.Fab spec = cfg.fab;
        final TextView button = new TextView(activity);
        String label = Ui.isBlank(spec.label) ? "" : spec.label;
        String icon = Ui.isBlank(spec.icon) ? "" : spec.icon;
        String text = label.isEmpty() ? icon : (icon.isEmpty() ? label : icon + "  " + label);
        button.setText(Ui.isBlank(text) ? "\u2605" : text);
        button.setTextSize(16);
        button.setTextColor(0xFFFFFFFF);
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Ui.withAlpha(spec.color, spec.alpha / 100f));
        if ("SQUARE".equals(spec.shape)) {
            background.setShape(GradientDrawable.RECTANGLE);
            background.setCornerRadius(Ui.dp(activity, 8));
        } else {
            background.setCornerRadius(Ui.dp(activity, 26));
        }
        button.setBackground(background);
        button.setElevation(Ui.dp(activity, 4));
        button.setClickable(true);
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Actions.perform(activity, cfg, spec.action, spec.value, null);
            }
        });

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 52));
        lp.gravity = Gravity.BOTTOM;
        int margin = Ui.dp(activity, 16);
        lp.setMargins(margin, margin, margin, margin);
        content.addView(button, lp);
    }

    private static void clamp(View view, View parent) {
        int maxX = Math.max(0, parent.getWidth() - view.getWidth());
        int maxY = Math.max(0, parent.getHeight() - view.getHeight());
        view.setTranslationX(clampValue(view.getTranslationX(), 0, maxX));
        view.setTranslationY(clampValue(view.getTranslationY(), 0, maxY));
    }

    private static void save(Activity activity, View view, View parent) {
        try {
            int width = Math.max(1, parent.getWidth() - view.getWidth());
            int height = Math.max(1, parent.getHeight() - view.getHeight());
            Store.saveFab(activity,
                    clampValue(view.getTranslationX() / width, 0f, 1f),
                    clampValue(view.getTranslationY() / height, 0f, 1f));
        } catch (Throwable ignored) {
            Logs.swallow("FabController", ignored);
        }
    }

    private static float clampValue(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
