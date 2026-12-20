package x.h0000000000000000.inj;

import android.app.Activity;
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
            if (current instanceof BackInterceptor) {
                return;
            }
            window.setCallback(new BackInterceptor(current, activity, cfg));
        } catch (Throwable ignored) {
            // If the window cannot be wrapped the exit dialog is simply not shown.
        }
    }

    private boolean interceptBack() {
        if (handled) {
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
