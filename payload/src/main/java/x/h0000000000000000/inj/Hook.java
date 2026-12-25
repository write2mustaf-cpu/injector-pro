package x.h0000000000000000.inj;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Single entry point called from the injected bytecode.
 *
 * <p>The host application must never crash because of this class: every public method
 * catches {@link Throwable} and simply does nothing when the payload cannot run.</p>
 */
public final class Hook {

    private static final Map<Activity, Boolean> ATTACHED =
            Collections.synchronizedMap(new WeakHashMap<Activity, Boolean>());

    private static volatile Cfg cachedConfig;
    private static volatile boolean configLoaded;
    private static volatile boolean appOpenHandled;

    private Hook() {
    }

    /**
     * Injected right after {@code super.attachBaseContext(...)}: arms the password gate as
     * early as possible so a lifecycle override cannot skip it.
     */
    public static void attachBase(Activity activity) {
        try {
            if (activity == null) {
                return;
            }
            Cfg cfg = load(activity);
            if (cfg != null) {
                LockController.arm(activity, cfg);
            }
        } catch (Throwable ignored) {
            // The gate must never break the host.
        }
    }

    /** Config accessor used by the injected page activity. */
    static Cfg config(android.content.Context context) {
        try {
            if (!signatureMatches(context)) {
                return null;
            }
            return load(context);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Injected after {@code super.onCreate(...)} of a target Activity. */
    public static void run(Activity activity) {
        try {
            if (activity == null) {
                return;
            }
            if (!signatureMatches(activity)) {
                return;
            }
            handle(activity, load(activity));
        } catch (Throwable ignored) {
            // Never propagate into the host app.
        }
    }

    /**
     * Injected after {@code super.onResume(...)}: runs the {@code RESUME} trigger, so a dialog can
     * appear again every time the screen comes back instead of only when it is created.
     */
    public static void runResume(Activity activity) {
        try {
            if (activity == null) {
                return;
            }
            if (!signatureMatches(activity)) {
                return;
            }
            Cfg cfg = load(activity);
            if (cfg == null || !Triggers.isTargeted(cfg, activity.getClass().getName())) {
                return;
            }
            attachOnly(activity, cfg);
            if (cfg.onResume && cfg.dialog != null) {
                DialogController.show(activity, cfg, false);
            }
        } catch (Throwable ignored) {
            // Never propagate into the host app.
        }
    }

    /** Injected into {@code Application.onCreate()} when the whole app is targeted. */
    public static void runApp(final Application application) {
        try {
            if (application == null) {
                return;
            }
            if (!signatureMatches(application)) {
                return;
            }
            final Cfg cfg = load(application);
            if (cfg == null) {
                return;
            }
            application.registerActivityLifecycleCallbacks(
                    new Application.ActivityLifecycleCallbacks() {
                        @Override
                        public void onActivityCreated(Activity activity, Bundle state) {
                            try {
                                if (Triggers.isTargeted(cfg, activity.getClass().getName())) {
                                    attachOnly(activity, cfg);
                                }
                            } catch (Throwable ignored) {
                                Logs.swallow("Hook", ignored);
                            }
                        }

                        private int started;
                        private boolean backgrounded;

                        @Override
                        public void onActivityStarted(Activity activity) {
                            started++;
                        }

                        @Override
                        public void onActivityStopped(Activity activity) {
                            try {
                                started = Math.max(0, started - 1);
                                // A rotation stops and restarts the same screen: that is not a
                                // trip to the background, so the return trigger must stay armed.
                                if (started == 0 && !activity.isChangingConfigurations()) {
                                    backgrounded = true;
                                }
                            } catch (Throwable ignored) {
                                Logs.swallow("Hook", ignored);
                            }
                        }

                        @Override
                        public void onActivityResumed(Activity activity) {
                            try {
                                boolean returning = backgrounded;
                                backgrounded = false;
                                if (cfg.dialog == null) {
                                    return;
                                }
                                if (!Triggers.isTargeted(cfg, activity.getClass().getName())) {
                                    return;
                                }
                                if (cfg.onBackground && returning) {
                                    DialogController.show(activity, cfg, false);
                                    return;
                                }
                                if (cfg.onResume) {
                                    DialogController.show(activity, cfg, false);
                                    return;
                                }
                                if (!appOpenHandled && cfg.onOpen) {
                                    appOpenHandled = true;
                                    // DialogController owns the configured delay; waiting here
                                    // first made the dialog arrive after delay * delay seconds.
                                    DialogController.show(activity, cfg, false);
                                    return;
                                }
                                // Plain OPEN trigger at app level: one dialog per screen, which
                                // is what an activity-level injection would have produced.
                                DialogController.show(activity, cfg, false);
                            } catch (Throwable ignored) {
                                Logs.swallow("Hook", ignored);
                            }
                        }

                        @Override
                        public void onActivityPaused(Activity activity) {
                        }

                        @Override
                        public void onActivitySaveInstanceState(Activity activity, Bundle state) {
                        }

                        @Override
                        public void onActivityDestroyed(Activity activity) {
                            DialogController.cancel(activity);
                        }
                    });
        } catch (Throwable ignored) {
            // Never propagate into the host app.
        }
    }

    private static void handle(final Activity activity, final Cfg cfg) {
        if (cfg == null) {
            return;
        }
        LockController.arm(activity, cfg);
        LockController.show(activity, cfg);
        if (!Triggers.isTargeted(cfg, activity.getClass().getName())) {
            return;
        }
        attachOnly(activity, cfg);
        if (cfg.page != null && cfg.page.openOnLaunch) {
            PageController.open(activity, cfg);
        }
        if (cfg.dialog == null) {
            return;
        }
        if (cfg.onExit) {
            BackInterceptor.install(activity, cfg);
            return;
        }
        if (cfg.onOpen) {
            if (!appOpenHandled) {
                appOpenHandled = true;
                DialogController.show(activity, cfg, false);
            }
            return;
        }
        if (cfg.onResume || cfg.onBackground) {
            // Owned by runResume() and the lifecycle callbacks; showing here would double it.
            return;
        }
        DialogController.show(activity, cfg, false);
    }

    private static void attachOnly(Activity activity, Cfg cfg) {
        synchronized (ATTACHED) {
            if (ATTACHED.containsKey(activity)) {
                return;
            }
            ATTACHED.put(activity, Boolean.TRUE);
        }
        try {
            if (cfg.fab != null) {
                FabController.attach(activity, cfg);
            }
            if (cfg.onExit && cfg.dialog != null) {
                BackInterceptor.install(activity, cfg);
            }
        } catch (Throwable ignored) {
            // A failed decoration must not break the activity.
        }
    }

    /** Meta key holding the expected signer certificate digest (hardened level only). */
    private static final String SIG_SUFFIX = ".SIG";

    /** Nonce length of the `~2:` config format; must match ProtectionCore.NONCE_SIZE. */
    private static final int NONCE_SIZE = 8;

    /** Decodes an obfuscated config payload; plain JSON passes through unchanged. */
    private static String decodeConfig(String raw) {
        if (raw == null || raw.length() == 0 || raw.charAt(0) != '~') {
            return raw;
        }
        try {
            if (raw.startsWith("~2:")) {
                byte[] body = android.util.Base64.decode(
                        raw.substring(3), android.util.Base64.NO_WRAP);
                if (body.length <= NONCE_SIZE) {
                    return null;
                }
                byte[] nonce = new byte[NONCE_SIZE];
                System.arraycopy(body, 0, nonce, 0, NONCE_SIZE);
                stream(body, nonce);
                return new String(body, NONCE_SIZE, body.length - NONCE_SIZE, "UTF-8");
            }
            // Legacy single `~` format: repeating XOR keyed by the payload package name.
            byte[] data = android.util.Base64.decode(
                    raw.substring(1), android.util.Base64.NO_WRAP);
            byte[] key = packageName().getBytes("UTF-8");
            for (int i = 0; i < data.length; i++) {
                data[i] = (byte) (data[i] ^ key[i % key.length]);
            }
            return new String(data, "UTF-8");
        } catch (Throwable error) {
            Logs.swallow("Hook.decode", error);
            return null;
        }
    }

    /**
     * XORs everything after the nonce with SHA-256(package ‖ nonce ‖ counter). Mirrors
     * `ProtectionCore.stream` exactly; a mismatch makes the config unreadable, never corrupt.
     */
    private static void stream(byte[] body, byte[] nonce) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] prefix = packageName().getBytes("UTF-8");
            int block = 0;
            int position = NONCE_SIZE;
            while (position < body.length) {
                digest.reset();
                digest.update(prefix);
                digest.update(nonce);
                digest.update(new byte[]{
                        (byte) (block >>> 24),
                        (byte) (block >>> 16),
                        (byte) (block >>> 8),
                        (byte) block,
                });
                byte[] blockBytes = digest.digest();
                for (int i = 0; i < blockBytes.length && position < body.length; i++) {
                    body[position] = (byte) (body[position] ^ blockBytes[i]);
                    position++;
                }
                block++;
            }
        } catch (Throwable error) {
            Logs.swallow("Hook.stream", error);
        }
    }

    /** 0 = not checked yet, 1 = verified, 2 = mismatch. A signature cannot change in-process. */
    private static volatile int signatureState;

    /** True when the host signature matches the digest recorded at build time. */
    private static boolean signatureMatches(Context context) {
        int known = signatureState;
        if (known != 0) {
            return known == 1;
        }
        synchronized (Hook.class) {
            if (signatureState != 0) {
                return signatureState == 1;
            }
            signatureState = verifySignature(context) ? 1 : 2;
            return signatureState == 1;
        }
    }

    /** Runs at most once per process: two PackageManager round-trips per onResume is waste. */
    private static boolean verifySignature(Context context) {
        try {
            ApplicationInfo info = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), 128);
            String expected = info.metaData == null
                    ? null : info.metaData.getString(packageName() + SIG_SUFFIX);
            if (expected == null || expected.length() == 0) {
                return true;
            }
            android.content.pm.Signature[] signatures = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(),
                            android.content.pm.PackageManager.GET_SIGNATURES).signatures;
            if (signatures == null || signatures.length == 0) {
                return false;
            }
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(signatures[0].toByteArray());
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                String part = Integer.toHexString(b & 0xFF);
                if (part.length() == 1) {
                    hex.append('0');
                }
                hex.append(part);
            }
            return expected.equalsIgnoreCase(hex.toString());
        } catch (Throwable error) {
            Logs.swallow("Hook.signature", error);
            return false;
        }
    }

    private static volatile int loadFailures;

    private static Cfg load(Context context) {
        if (configLoaded) {
            return cachedConfig;
        }
        synchronized (Hook.class) {
            if (configLoaded) {
                return cachedConfig;
            }
            Cfg parsed = readConfig(context);
            if (parsed != null) {
                cachedConfig = parsed;
                configLoaded = true;
            } else if (++loadFailures >= 3) {
                // Three failures in a row: stop asking on every lifecycle event instead of
                // paying a package-manager lookup forever. One early failure (a context that is
                // not ready yet) no longer disables the payload for the whole process.
                configLoaded = true;
            }
            return cachedConfig;
        }
    }

    private static Cfg readConfig(Context context) {
        try {
            String pkg = packageName();
            ApplicationInfo info = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), 128);
            if (info.metaData != null) {
                String json = info.metaData.getString(pkg + ".CONFIG");
                if (json != null && json.length() > 0) {
                    String plain = decodeConfig(json);
                    if (plain != null) {
                        return Cfg.parse(plain);
                    }
                }
            }
        } catch (Throwable ignored) {
            Logs.swallow("Hook.load", ignored);
        }
        return null;
    }

    private static String packageName() {
        try {
            Package pkg = Hook.class.getPackage();
            if (pkg != null && pkg.getName() != null) {
                return pkg.getName();
            }
        } catch (Throwable ignored) {
            Logs.swallow("Hook", ignored);
        }
        String name = Hook.class.getName();
        int index = name.lastIndexOf('.');
        return index > 0 ? name.substring(0, index) : name;
    }
}
