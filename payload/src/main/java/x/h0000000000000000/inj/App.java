package x.h0000000000000000.inj;

import android.app.Application;

/**
 * Registered as {@code android:name} of the host application when it declares no Application
 * class of its own, so app-level triggers (app open, return from background) still work.
 *
 * <p>It adds nothing to the host: {@code super.onCreate()} runs first and every failure is
 * swallowed.</p>
 */
public final class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            Hook.runApp(this);
        } catch (Throwable ignored) {
            Logs.swallow("App", ignored);
        }
    }
}
