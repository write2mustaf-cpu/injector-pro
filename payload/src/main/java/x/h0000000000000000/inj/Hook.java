package x.h0000000000000000.inj;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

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
            handle(activity, load(activity));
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
            final Cfg cfg = load(application);
            if (cfg == null) {
                return;
            }
            application.registerActivityLifecycleCallbacks(
                    new Application.ActivityLifecycleCallbacks() {
                        @Override
                        public void onActivityCreated(Activity activity, Bundle state) {
                            try {
                                attachOnly(activity, cfg);
                            } catch (Throwable ignored) {
                                Logs.swallow("Hook", ignored);
                            }
                        }

                        @Override
                        public void onActivityStarted(Activity activity) {
                        }

                        @Override
                        public void onActivityResumed(Activity activity) {
                            try {
                                if (!appOpenHandled) {
                                    appOpenHandled = true;
                                    if (cfg.dialog != null && cfg.onOpen) {
                                        final Activity target = activity;
                                        new Handler(Looper.getMainLooper()).postDelayed(
                                                new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        try {
                                                            DialogController.show(target, cfg, false);
                                                        } catch (Throwable ignored) {
                                                            Logs.swallow("Hook", ignored);
                                                        }
                                                    }
                                                }, Math.max(0, cfg.dialog.delaySeconds) * 1000L);
                                    }
                                }
                            } catch (Throwable ignored) {
                                Logs.swallow("Hook", ignored);
                            }
                        }

                        @Override
                        public void onActivityPaused(Activity activity) {
                        }

                        @Override
                        public void onActivityStopped(Activity activity) {
                        }

                        @Override
                        public void onActivitySaveInstanceState(Activity activity, Bundle state) {
                        }

                        @Override
                        public void onActivityDestroyed(Activity activity) {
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
        boolean targeted = cfg.targets.isEmpty() || cfg.targets.contains(activity.getClass().getName());
        LockController.arm(activity, cfg);
        LockController.show(activity, cfg);
        attachOnly(activity, cfg);
        if (!targeted) {
            return;
        }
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

    private static Cfg load(Context context) {
        if (configLoaded) {
            return cachedConfig;
        }
        synchronized (Hook.class) {
            if (configLoaded) {
                return cachedConfig;
            }
            configLoaded = true;
            try {
                String pkg = packageName();
                ApplicationInfo info = context.getPackageManager()
                        .getApplicationInfo(context.getPackageName(), 128);
                if (info.metaData != null) {
                    String json = info.metaData.getString(pkg + ".CONFIG");
                    if (json != null && json.length() > 0) {
                        cachedConfig = Cfg.parse(json);
                    }
                }
            } catch (Throwable ignored) {
                cachedConfig = null;
            }
            return cachedConfig;
        }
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
