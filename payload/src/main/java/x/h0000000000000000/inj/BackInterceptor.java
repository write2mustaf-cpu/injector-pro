package x.h0000000000000000.inj;

import android.app.Activity;
import android.os.Build;
import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Intercepts the system back gesture so the injected dialog can be shown on exit.
 * The wrapper only observes; it always forwards to the original callback unless the
 * configured dialog is actually displayed.
 */
final class BackInterceptor implements Window.Callback {

    private final Window.Callback delegate;
    private final Activity activity;
    private final Cfg cfg;
    private boolean handled;

    /** Registered {@code OnBackInvokedCallback} and its dispatcher, on API 33+ only. */
    private Object predictiveCallback;
    private Object predictiveDispatcher;

    private BackInterceptor(Window.Callback delegate, Activity activity, Cfg cfg) {
        this.delegate = delegate;
        this.activity = activity;
        this.cfg = cfg;
    }

    static void install(Activity activity, Cfg cfg) {
        try {
            Window window = activity.getWindow();
            if (window == null) {
                return;
            }
            Window.Callback current = window.getCallback();
            BackInterceptor interceptor;
            if (current instanceof BackInterceptor) {
                interceptor = (BackInterceptor) current;
            } else {
                interceptor = new BackInterceptor(current, activity, cfg);
                window.setCallback(interceptor);
            }
            interceptor.registerPredictiveBack();
        } catch (Throwable ignored) {
            // If the window cannot be wrapped the exit dialog is simply not shown.
        }
    }

    /**
     * Android 13+ can deliver back through {@code OnBackInvokedDispatcher} without any key event,
     * so a host targeting a recent SDK would otherwise never show the exit dialog. Registration is
     * reflective: the payload must still load on Android 7.
     */
    private void registerPredictiveBack() {
        if (Build.VERSION.SDK_INT < 33 || predictiveCallback != null) {
            return;
        }
        try {
            Object dispatcher = activity.getClass()
                    .getMethod("getOnBackInvokedDispatcher").invoke(activity);
            if (dispatcher == null) {
                return;
            }
            final Class<?> callbackType = Class.forName("android.window.OnBackInvokedCallback");
            Object callback = Proxy.newProxyInstance(
                    callbackType.getClassLoader(),
                    new Class<?>[]{callbackType},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object instance, Method method, Object[] args) {
                            if ("onBackInvoked".equals(method.getName())) {
                                onPredictiveBack();
                            }
                            return null;
                        }
                    });
            Class<?> dispatcherType = Class.forName("android.window.OnBackInvokedDispatcher");
            // PRIORITY_OVERLAY: the exit dialog is the point of the injection, so it must win over
            // the host's default-priority callback.
            dispatcherType.getMethod("registerOnBackInvokedCallback", int.class, callbackType)
                    .invoke(dispatcher, 1000000, callback);
            predictiveCallback = callback;
            predictiveDispatcher = dispatcher;
        } catch (Throwable ignored) {
            Logs.swallow("BackInterceptor.predictive", ignored);
        }
    }

    private void onPredictiveBack() {
        boolean shown = false;
        try {
            shown = interceptBack();
        } catch (Throwable ignored) {
            Logs.swallow("BackInterceptor", ignored);
        }
        // At overlay priority the host never sees the gesture unless we step aside.
        unregisterPredictiveBack();
        if (!shown) {
            try {
                activity.onBackPressed();
            } catch (Throwable ignored) {
                Logs.swallow("BackInterceptor", ignored);
            }
        }
    }

    private void unregisterPredictiveBack() {
        Object callback = predictiveCallback;
        Object dispatcher = predictiveDispatcher;
        predictiveCallback = null;
        predictiveDispatcher = null;
        if (callback == null || dispatcher == null) {
            return;
        }
        try {
            Class<?> callbackType = Class.forName("android.window.OnBackInvokedCallback");
            Class.forName("android.window.OnBackInvokedDispatcher")
                    .getMethod("unregisterOnBackInvokedCallback", callbackType)
                    .invoke(dispatcher, callback);
        } catch (Throwable ignored) {
            Logs.swallow("BackInterceptor.predictive", ignored);
        }
    }

    private boolean interceptBack() {
        if (handled) {
            return false;
        }
        // Swallowing a press that shows nothing leaves the user pressing back on a dead screen.
        if (activity.isFinishing() || !DialogController.canShow(activity, cfg, 0)) {
            return false;
        }
        handled = true;
        DialogController.show(activity, cfg, true);
        return true;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        try {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK
                    && event.getAction() == KeyEvent.ACTION_UP
                    && event.getRepeatCount() == 0) {
                if (interceptBack()) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            Logs.swallow("BackInterceptor", ignored);
        }
        return delegate != null && delegate.dispatchKeyEvent(event);
    }

    @Override
    public boolean dispatchKeyShortcutEvent(KeyEvent event) {
        return delegate != null && delegate.dispatchKeyShortcutEvent(event);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        return delegate != null && delegate.dispatchTouchEvent(event);
    }

    @Override
    public boolean dispatchTrackballEvent(MotionEvent event) {
        return delegate != null && delegate.dispatchTrackballEvent(event);
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return delegate != null && delegate.dispatchGenericMotionEvent(event);
    }

    @Override
    public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) {
        return delegate != null && delegate.dispatchPopulateAccessibilityEvent(event);
    }

    @Override
    public View onCreatePanelView(int featureId) {
        return delegate != null ? delegate.onCreatePanelView(featureId) : null;
    }

    @Override
    public boolean onCreatePanelMenu(int featureId, Menu menu) {
        return delegate != null && delegate.onCreatePanelMenu(featureId, menu);
    }

    @Override
    public boolean onPreparePanel(int featureId, View view, Menu menu) {
        return delegate != null && delegate.onPreparePanel(featureId, view, menu);
    }

    @Override
    public boolean onMenuOpened(int featureId, Menu menu) {
        return delegate != null && delegate.onMenuOpened(featureId, menu);
    }

    @Override
    public boolean onMenuItemSelected(int featureId, MenuItem item) {
        return delegate != null && delegate.onMenuItemSelected(featureId, item);
    }

    @Override
    public void onWindowAttributesChanged(WindowManager.LayoutParams attrs) {
        if (delegate != null) {
            delegate.onWindowAttributesChanged(attrs);
        }
    }

    @Override
    public void onContentChanged() {
        if (delegate != null) {
            delegate.onContentChanged();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        if (delegate != null) {
            delegate.onWindowFocusChanged(hasFocus);
        }
    }

    @Override
    public void onAttachedToWindow() {
        if (delegate != null) {
            delegate.onAttachedToWindow();
        }
    }

    @Override
    public void onDetachedFromWindow() {
        if (delegate != null) {
            delegate.onDetachedFromWindow();
        }
    }

    @Override
    public void onPanelClosed(int featureId, Menu menu) {
        if (delegate != null) {
            delegate.onPanelClosed(featureId, menu);
        }
    }

    @Override
    public boolean onSearchRequested() {
        return delegate != null && delegate.onSearchRequested();
    }

    @Override
    public boolean onSearchRequested(SearchEvent searchEvent) {
        return delegate != null && delegate.onSearchRequested(searchEvent);
    }

    @Override
    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) {
        return delegate != null ? delegate.onWindowStartingActionMode(callback) : null;
    }

    @Override
    public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) {
        return delegate != null ? delegate.onWindowStartingActionMode(callback, type) : null;
    }

    @Override
    public void onActionModeStarted(ActionMode mode) {
        if (delegate != null) {
            delegate.onActionModeStarted(mode);
        }
    }

    @Override
    public void onActionModeFinished(ActionMode mode) {
        if (delegate != null) {
            delegate.onActionModeFinished(mode);
        }
    }

}
