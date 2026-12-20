package com.haqinpro.fixture;

import android.app.Activity;
import android.os.Bundle;

/** R8 renames this class, so the injector must follow the real parent, not the name. */
public class BaseActivity extends Activity {
    protected int created;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        created = 1;
    }
}
