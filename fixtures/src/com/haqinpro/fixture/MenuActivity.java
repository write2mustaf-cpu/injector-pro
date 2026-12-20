package com.haqinpro.fixture;

import android.app.Activity;
import android.os.Bundle;
import android.view.Menu;

/** Activity that already owns an options menu: exercises the insert path of the injector. */
public class MenuActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        boolean handled = super.onCreateOptionsMenu(menu);
        menu.add(0, 1, 0, "أصلي");
        return handled;
    }
}
