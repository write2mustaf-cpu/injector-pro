package x.h0000000000000000.inj;

import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

import java.util.concurrent.Executor;

/** Isolated so devices below API 28 never resolve the biometric classes. */
final class LockBiometric28 {

    private LockBiometric28() {
    }

    static boolean available(Context context) {
        try {
            if (Build.VERSION.SDK_INT < 29) {
                return true;
            }
            BiometricManager manager = context.getSystemService(BiometricManager.class);
            if (manager == null) {
                return false;
            }
            return manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS;
        } catch (Throwable ignored) {
            return true;
        }
    }

    static void prompt(Context context, final LockBiometric.Callback callback) {
        Executor executor = context.getMainExecutor();
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(context)
                .setTitle("فتح التطبيق")
                .setNegativeButton("إلغاء", executor, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        callback.onFailure();
                    }
                });
        BiometricPrompt prompt = builder.build();
        prompt.authenticate(new CancellationSignal(), executor,
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        callback.onSuccess();
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence message) {
                        callback.onFailure();
                    }

                    @Override
                    public void onAuthenticationFailed() {
                        // Keep the prompt open; the user can retry.
                    }
                });
    }
}
