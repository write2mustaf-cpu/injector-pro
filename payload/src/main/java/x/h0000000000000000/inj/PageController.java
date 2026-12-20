package x.h0000000000000000.inj;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Builds the full page UI and wires its buttons to the same event engine as the dialog. */
final class PageController {

    private PageController() {
    }

    static void render(final Activity activity, final Cfg cfg) {
        final Cfg.Page spec = cfg.page;
        ScrollView scroll = new ScrollView(activity);
        scroll.setBackgroundColor(spec.bg);

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 24);
        column.setPadding(pad, Ui.dp(activity, 48), pad, Ui.dp(activity, 48));
        scroll.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Bitmap bitmap = decode(spec.image);
        if (bitmap != null) {
            ImageView image = new ImageView(activity);
            image.setImageBitmap(bitmap);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setAdjustViewBounds(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 180));
            lp.bottomMargin = Ui.dp(activity, 20);
            column.addView(image, lp);
        }

        if (!Ui.isBlank(spec.title)) {
            TextView title = Ui.text(activity, spec.title, spec.fg, 26, true);
            title.setGravity(Gravity.START);
            column.addView(title);
        }
        if (!Ui.isBlank(spec.message)) {
            TextView message = Ui.text(activity, spec.message,
                    Ui.mix(spec.fg, spec.bg, 0.25f), 16, false);
            message.setGravity(Gravity.START);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(activity, 14);
            column.addView(message, lp);
        }

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsParams.topMargin = Ui.dp(activity, 28);
        column.addView(buttons, buttonsParams);

        for (int i = 0; i < spec.buttons.size(); i++) {
            final Cfg.Btn buttonSpec = spec.buttons.get(i);
            TextView button = Ui.text(activity, buttonSpec.label,
                    buttonSpec.primary ? Color.WHITE : spec.accent, 16, true);
            button.setGravity(Gravity.CENTER);
            button.setPadding(Ui.dp(activity, 18), Ui.dp(activity, 16),
                    Ui.dp(activity, 18), Ui.dp(activity, 16));
            button.setClickable(true);
            button.setFocusable(true);
            android.graphics.drawable.Drawable content = buttonSpec.primary
                    ? Ui.rounded(activity, spec.accent, 26)
                    : Ui.roundedStroke(activity, Ui.withAlpha(spec.accent, 0.08f),
                            Ui.withAlpha(spec.accent, 0.5f), 26);
            button.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(Ui.withAlpha(
                            buttonSpec.primary ? Color.WHITE : spec.accent, 0.25f)),
                    content, null));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                lp.topMargin = Ui.dp(activity, 10);
            }
            button.setLayoutParams(lp);
            final Runnable close = new Runnable() {
                @Override
                public void run() {
                    activity.finish();
                }
            };
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (buttonSpec.hasChain()) {
                        Events.run(activity, cfg, buttonSpec.events, 0, 0, close);
                    } else {
                        Actions.perform(activity, cfg, buttonSpec.action, buttonSpec.value, spec.message);
                        if ("DISMISS".equalsIgnoreCase(buttonSpec.action)) {
                            close.run();
                        }
                    }
                }
            });
            if (buttonSpec.hasLongChain()) {
                button.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View view) {
                        Events.run(activity, cfg, buttonSpec.longEvents, 0, 0, close);
                        return true;
                    }
                });
            }
            buttons.addView(button);
        }

        FrameLayout root = new FrameLayout(activity);
        root.setBackground(new ColorDrawable(spec.bg));
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        activity.setContentView(root);
    }

    /** Opens the injected page activity for the current config. */
    static void open(Activity host, Cfg cfg) {
        try {
            Intent intent = new Intent();
            intent.setClassName(host, cfg.pkg + ".PageActivity");
            if (host.getPackageManager().resolveActivity(intent, 0) == null) {
                intent.setClass(host, PageActivity.class);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            host.startActivity(intent);
        } catch (Throwable error) {
            Actions.toast(host, "تعذر فتح الصفحة المضافة");
        }
    }

    private static Bitmap decode(String base64) {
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
}
