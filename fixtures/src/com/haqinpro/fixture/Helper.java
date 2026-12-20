package com.haqinpro.fixture;

/** Only used from MainActivity: R8 is free to rename and inline it. */
public final class Helper {
    private Helper() {
    }

    public static String greeting(int counter) {
        return "counter=" + counter;
    }

    public static int doubled(int value) {
        return value * 2;
    }
}
