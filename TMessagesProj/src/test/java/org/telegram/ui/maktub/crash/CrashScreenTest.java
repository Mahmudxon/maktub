package org.telegram.ui.maktub.crash;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;
import org.telegram.ui.EmptyBaseFragment;

public class CrashScreenTest {

    static class Screen {
    }

    @Test
    public void namesTheScreenBehindAnUnnamedClass() {
        assertEquals("CrashScreenTest$Screen", CrashScreen.name(Screen.class));
        assertEquals("CrashScreenTest$Screen", CrashScreen.name(new Screen() { }.getClass()));
        assertNull(CrashScreen.name(new Object() { }.getClass()));
        // Holds the sheets over every screen and resumes after it
        assertNull(CrashScreen.name(EmptyBaseFragment.class));
    }
}
