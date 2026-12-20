package x.h0000000000000000.inj;

import android.content.Context;
import android.os.Build;

/** Biometric entry point that only touches the API 28+ classes on API 28+. */
final class LockBiometric {

    interface Callback {
        void onSuccess();

        void onFailure();
    }

    private LockBiometric() {
    }

    static boolean available(Context context) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                return LockBiometric28.available(context);
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static void prompt(Context context, Callback callback) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                LockBiometric28.prompt(context, callback);
            } else {
                callback.onFailure();
            }
        } catch (Throwable ignored) {
            callback.onFailure();
        }
    }
}
