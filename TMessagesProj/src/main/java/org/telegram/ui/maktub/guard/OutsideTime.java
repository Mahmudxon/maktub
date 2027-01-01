package org.telegram.ui.maktub.guard;

/** When a login code has to do with a link that was opened in Chrome or another browser. All times are in seconds. */
public final class OutsideTime {

    /** A page that asks for the number and then for the code is opened this long before the code at most. */
    public static final int BEFORE_CODE = 10 * 60;

    private OutsideTime() {
    }

    /**
     * @param openedAgo since the last link was opened outside the app, negative when there was none
     * @param codeAgo since the code came
     * @param fresh how long a code is good for a warning
     */
    public static boolean isNear(long openedAgo, long codeAgo, long fresh) {
        // a link that was opened after the code counts as well
        return openedAgo >= 0 && codeAgo < fresh && openedAgo - codeAgo <= BEFORE_CODE;
    }
}
