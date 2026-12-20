package com.haqinpro.fixture;

/** Declares no onCreate: it inherits the (renamed) one from BaseActivity. */
public class ObfActivity extends BaseActivity {
    public int getCreated() {
        return created;
    }
}
