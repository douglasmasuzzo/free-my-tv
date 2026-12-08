package io.freemytv;

/** The outside switches of a test build (R6): off by default, invisible, and closing never gated. */
public final class TestFlagsTest {
    private static int assertions;
    private static void check(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(TestFlags.WINDOW.equals("freemytv_test_window"), "the key the docs and the adb line use");

        check(!TestFlags.windowOn(0), "absent/0 is off: the normal home never lifts the window");
        check(TestFlags.windowOn(1), "1 turns the test window on");
        check(TestFlags.windowOn(2), "any non-zero value is on");

        check(!TestFlags.mayToggle(false, 0), "closed and flag off: the key does nothing");
        check(TestFlags.mayToggle(true, 0), "open and flag off: the window still goes back");
        check(TestFlags.mayToggle(false, 1), "flag on: the key lifts the window");
        check(TestFlags.mayToggle(true, 1), "flag on and open: the key toggles it back");

        System.out.println("TestFlags: " + assertions + " assertions passed");
    }
}
