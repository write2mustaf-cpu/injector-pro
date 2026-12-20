package x.h0000000000000000.inj;

import android.app.Activity;
import android.os.Bundle;

/**
 * Real activity registered in the host manifest by the injector. It renders the configured
 * page (title, image, text and a free button column) instead of a floating dialog.
 */
public class PageActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        setTheme(android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        try {
            Cfg cfg = Hook.config(this);
            if (cfg == null || cfg.page == null) {
                finish();
                return;
            }
            PageController.render(this, cfg);
        } catch (Throwable error) {
            finish();
        }
    }
}
