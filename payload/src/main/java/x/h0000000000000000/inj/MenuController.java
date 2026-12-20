package x.h0000000000000000.inj;

import android.app.Activity;
import android.view.Menu;
import android.view.MenuItem;

/**
 * Adds the configured entry to the host activity's options menu. The click is handled by the
 * item itself, so the host's {@code onOptionsItemSelected} is never touched.
 */
final class MenuController {

    private static final int ITEM_ID = 0x0FA10001;

    private MenuController() {
    }

    /** Called from the injected {@code onCreateOptionsMenu}; returns true when an item was added. */
    static boolean inject(Activity activity, Menu menu) {
        try {
            if (activity == null || menu == null) {
                return false;
            }
            return inject(activity, menu, Hook.config(activity));
        } catch (Throwable error) {
            Logs.swallow("MenuController", error);
            return false;
        }
    }

    static boolean inject(Activity activity, Menu menu, Cfg cfg) {
        try {
            if (activity == null || menu == null || cfg == null || cfg.fab == null) {
                return false;
            }
            if (!"MENU".equalsIgnoreCase(cfg.fab.mode)) {
                return false;
            }
            final Cfg.Fab spec = cfg.fab;
            if (menu.findItem(ITEM_ID) != null) {
                return true;
            }
            String title = !Ui.isBlank(spec.label) ? spec.label
                    : (!Ui.isBlank(spec.icon) ? spec.icon : "\u22EE");
            MenuItem item = menu.add(Menu.NONE, ITEM_ID, Menu.NONE, title);
            item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            item.setOnMenuItemClickListener(new MenuItem.OnMenuItemClickListener() {
                @Override
                public boolean onMenuItemClick(MenuItem clicked) {
                    try {
                        Actions.perform(activity, cfg, spec.action, spec.value, null);
                    } catch (Throwable error) {
                        Logs.swallow("MenuController.click", error);
                    }
                    return true;
                }
            });
            return true;
        } catch (Throwable error) {
            Logs.swallow("MenuController", error);
            return false;
        }
    }
}
