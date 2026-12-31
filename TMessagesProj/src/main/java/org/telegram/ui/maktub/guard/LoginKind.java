package org.telegram.ui.maktub.guard;

/** What the list of devices tells about a new login. Nothing here means "safe": strangers use official apps too. */
final class LoginKind {

    /** The usual question: an official app, Maktub, or nothing is known about the app. */
    static final int ORDINARY = 0;
    /** Neither an official app of Telegram nor Maktub. */
    static final int SUSPICIOUS = 1;
    /** The sign-in on this very phone. */
    static final int OWN = 2;
    /** Was in the list before and is not any more: somebody has ended it. */
    static final int GONE = 3;

    private LoginKind() {
    }

    /**
     * @param listed      the login is in the list of devices, found by its hash
     * @param wasListed   an earlier list had it
     * @param nearSignIn  it came within minutes of the sign-in on this phone, which is in the list without its hash
     * @param unconfirmed the server still waits for an answer
     * @param official    the server's own mark, unlike the name of the app, which its author chooses
     */
    static int of(boolean listed, boolean wasListed, boolean nearSignIn, boolean unconfirmed, boolean official, int apiId, int maktubApiId) {
        if (!listed) {
            return wasListed ? GONE : nearSignIn ? OWN : ORDINARY;
        }
        return official || !unconfirmed || apiId == 0 || apiId == maktubApiId ? ORDINARY : SUSPICIOUS;
    }

    /** The server lets nobody end other sessions during the first 24 hours of their own one. */
    static boolean isTooFresh(String error) {
        return error != null && error.contains("FRESH_RESET_AUTHORI");
    }

    /** The author of an app writes its name: one short line, without marks that turn the text around. */
    static String appName(String name, String version) {
        String text = ((name == null ? "" : name) + " " + (version == null ? "" : version))
            .replaceAll("[\\p{Cntrl}\\p{Cf}\\u2028\\u2029]", " ").replaceAll("\\s+", " ").trim();
        if (text.codePointCount(0, text.length()) > 60) {
            text = text.substring(0, text.offsetByCodePoints(0, 60)).trim() + "…";
        }
        return text;
    }
}
