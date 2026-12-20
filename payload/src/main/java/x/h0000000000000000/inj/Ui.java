package x.h0000000000000000.inj;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small view helpers so the payload can build a modern dialog without any library. */
final class Ui {

    private Ui() {
    }

    static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable rounded(Context context, int color, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    static GradientDrawable roundedStroke(Context context, int fill, int stroke, float radiusDp) {
        GradientDrawable drawable = rounded(context, fill, radiusDp);
        drawable.setStroke(dp(context, 1.5f), stroke);
        return drawable;
    }

    static Typeface typeface(boolean bold) {
        return bold ? Typeface.create("sans-serif-medium", Typeface.BOLD)
                : Typeface.create("sans-serif", Typeface.NORMAL);
    }

    static TextView text(Context context, String value, int color, float sizeSp, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTypeface(typeface(bold));
        view.setLineSpacing(dp(context, 4), 1f);
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    static LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    static void setMargins(View view, int left, int top, int right, int bottom) {
        if (view.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) view.getLayoutParams();
            lp.setMargins(left, top, right, bottom);
            view.setLayoutParams(lp);
        }
    }

    static int withAlpha(int color, float alpha) {
        int a = (int) (Color.alpha(color) * Math.max(0f, Math.min(1f, alpha)));
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    static boolean isBlank(String value) {
        return value == null || TextUtils.isEmpty(value.trim());
    }

    static int mix(int base, int overlay, float amount) {
        float inv = 1f - amount;
        return Color.argb(
                (int) (Color.alpha(base) * inv + Color.alpha(overlay) * amount),
                (int) (Color.red(base) * inv + Color.red(overlay) * amount),
                (int) (Color.green(base) * inv + Color.green(overlay) * amount),
                (int) (Color.blue(base) * inv + Color.blue(overlay) * amount));
    }
}
