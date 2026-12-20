package com.haqinpro.fixture;

import android.app.Activity;
import android.os.Bundle;

public class MainActivity extends Activity {
    private int counter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        counter = 42;
    }

    public int getCounter() {
        return Helper.doubled(counter);
    }

    public String describe() {
        return Helper.greeting(counter);
    }
}
