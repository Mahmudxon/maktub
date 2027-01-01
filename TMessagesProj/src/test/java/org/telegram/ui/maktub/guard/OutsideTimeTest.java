package org.telegram.ui.maktub.guard;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OutsideTimeTest {

    private static final int FRESH = 300;

    @Test
    public void linkBeforeTheCode() {
        assertTrue(OutsideTime.isNear(60, 0, FRESH));
        assertTrue(OutsideTime.isNear(600, 0, FRESH));
        assertFalse(OutsideTime.isNear(601, 0, FRESH));
        assertTrue(OutsideTime.isNear(800, 250, FRESH)); // the ten minutes end with the code, not now
    }

    @Test
    public void linkAfterTheCode() {
        assertTrue(OutsideTime.isNear(0, 120, FRESH));
    }

    @Test
    public void oldCodeOrNoLink() {
        assertFalse(OutsideTime.isNear(10, 300, FRESH));
        assertFalse(OutsideTime.isNear(-1, 0, FRESH));
    }
}
