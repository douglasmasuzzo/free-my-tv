package io.freemytv;

/**
 * The switches a test build reads from outside the app (R6): none of them shows in the UI, and each is off unless a
 * value says otherwise, so the normal home never lifts the mini-player window and no user ever sees a test control.
 */
public final class TestFlags {

    /**
     * Settings.Global key of the mini-player test window (R6):
     * `adb shell settings put global freemytv_test_window 1` turns it on, `0` (or removing it) turns it off.
     */
    public static final String WINDOW = "freemytv_test_window";

    /** Whether the flag's value allows the test window: absent/0 — the default — is off, any other number is on. */
    public static boolean windowOn(int value) {
        return value != 0;
    }

    /**
     * Whether KEYCODE_TV may toggle the window: lifting it needs the flag, putting it back never does — a window left
     * open when the flag goes off must still close, or the home would be stuck with it.
     */
    public static boolean mayToggle(boolean open, int value) {
        return open || windowOn(value);
    }

    private TestFlags() {}
}
