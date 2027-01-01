package org.telegram.ui.maktub.guard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InAppBrowserTest {

    @Test
    public void on() {
        assertTrue(InAppBrowser.opensInside(true, false, false));
        assertFalse(InAppBrowser.opensInside(true, false, true));
        assertTrue(InAppBrowser.opensInside(true, true, false));
    }

    @Test
    public void off() {
        assertFalse(InAppBrowser.opensInside(false, false, false));
        assertTrue(InAppBrowser.opensInside(false, true, false));
        assertFalse(InAppBrowser.opensInside(false, false, true));
    }
}
