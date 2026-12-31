package org.telegram.ui.maktub.guard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoginKindTest {

    private static final int MAKTUB = 777;

    private static int listed(boolean unconfirmed, boolean official, int apiId) {
        return LoginKind.of(true, false, false, unconfirmed, official, apiId, MAKTUB);
    }

    @Test
    public void onlyAForeignAppIsSuspicious() {
        assertEquals(LoginKind.SUSPICIOUS, listed(true, false, 12345));
        assertEquals(LoginKind.ORDINARY, listed(true, true, 6));
        assertEquals(LoginKind.ORDINARY, listed(true, false, MAKTUB));
        assertEquals(LoginKind.ORDINARY, listed(true, false, 0));
    }

    @Test
    public void nearTheOwnSignInAListedLoginIsStillJudged() {
        assertEquals(LoginKind.SUSPICIOUS, LoginKind.of(true, false, true, true, false, 12345, MAKTUB));
        assertEquals(LoginKind.ORDINARY, LoginKind.of(true, false, true, true, true, 6, MAKTUB));
        assertEquals(LoginKind.OWN, LoginKind.of(false, false, true, false, false, 0, MAKTUB));
    }

    @Test
    public void unknownOrConfirmedIsNotCalledSuspicious() {
        assertEquals(LoginKind.ORDINARY, LoginKind.of(false, false, false, false, false, 0, MAKTUB));
        assertEquals(LoginKind.ORDINARY, listed(false, false, 12345));
    }

    @Test
    public void endedElsewhere() {
        assertEquals(LoginKind.GONE, LoginKind.of(false, true, false, false, false, 0, MAKTUB));
        assertEquals(LoginKind.GONE, LoginKind.of(false, true, true, false, false, 0, MAKTUB));
    }

    @Test
    public void refusalOfAFreshSession() {
        assertTrue(LoginKind.isTooFresh("FRESH_RESET_AUTHORISATION_FORBIDDEN"));
        assertFalse(LoginKind.isTooFresh("HASH_INVALID"));
        assertFalse(LoginKind.isTooFresh(null));
    }

    @Test
    public void nameOfTheApp() {
        assertEquals("Votes Bot 1.0", LoginKind.appName("Votes Bot", "1.0"));
        assertEquals("a b", LoginKind.appName("a\n\n\u202Eb", null));
        assertEquals("", LoginKind.appName(null, ""));
        final String cut = LoginKind.appName(new String(new char[80]).replace("\0", "\uD83D\uDE00"), "1");
        assertEquals(60 * 2 + 1, cut.length());
    }
}
