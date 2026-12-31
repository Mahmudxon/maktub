package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedSwipeTest {

    private static final float SLOP = 8f, FLING = 100f;

    @Test
    public void aShortMovementMeansNothingYet() {
        assertEquals(FeedSwipe.NONE, FeedSwipe.axis(0, 0, SLOP));
        assertEquals(FeedSwipe.NONE, FeedSwipe.axis(8, -8, SLOP));
    }

    @Test
    public void aSlantedSwipeStillGoesToThePost() {
        // From straight up to 45 degrees, to either side and in both directions.
        for (int angle = 0; angle <= 45; angle += 5) {
            final float x = (float) Math.sin(Math.toRadians(angle)) * 60, y = (float) Math.cos(Math.toRadians(angle)) * 60;
            for (int sign = -1; sign <= 1; sign += 2) {
                assertEquals("angle " + angle, FeedSwipe.VERTICAL, FeedSwipe.axis(sign * x, y, SLOP));
                assertEquals("angle " + angle, FeedSwipe.VERTICAL, FeedSwipe.axis(sign * x, -y, SLOP));
            }
        }
    }

    @Test
    public void sidewaysMustBeClear() {
        assertEquals(FeedSwipe.SIDEWAYS, FeedSwipe.axis(20, 0, SLOP));
        assertEquals(FeedSwipe.SIDEWAYS, FeedSwipe.axis(-20, 10, SLOP));
        // Neither one nor the other: wait, and in the end go to the post.
        assertEquals(FeedSwipe.NONE, FeedSwipe.axis(12, 10, SLOP));
        assertEquals(FeedSwipe.VERTICAL, FeedSwipe.axis(22, 18, SLOP));
    }

    @Test
    public void aSlantedSwipeFromTheEdgeIsABackAndNotAPost() {
        // Angles from the edge inwards: up to 60 degrees nothing moves, straight up still goes to the post.
        for (int angle = 0; angle <= 90; angle += 5) {
            final float x = (float) Math.cos(Math.toRadians(angle)) * 300, y = (float) Math.sin(Math.toRadians(angle)) * 300;
            final int expected = angle <= 60 ? FeedSwipe.NONE : angle >= 65 ? FeedSwipe.VERTICAL : -1;
            for (int sign = -1; sign <= 1; sign += 2) {
                assertEquals("angle " + angle, expected, FeedSwipe.edgeAxis(sign * x, y, SLOP));
                assertEquals("angle " + angle, expected, FeedSwipe.edgeAxis(sign * x, -y, SLOP));
            }
        }
        assertEquals(FeedSwipe.NONE, FeedSwipe.edgeAxis(0, 12, SLOP));
    }

    @Test
    public void anAlbumNeverGivesASwipeToTheTabs() {
        assertTrue(FeedSwipe.leavesToTabs(FeedSwipe.SIDEWAYS, false, 1, 1));
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.SIDEWAYS, false, 3, 3));
        // The post changed under the finger, from an album or to one.
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.SIDEWAYS, false, 3, 1));
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.SIDEWAYS, false, 1, 3));
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.SIDEWAYS, true, 1, 1));
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.VERTICAL, false, 1, 1));
        assertFalse(FeedSwipe.leavesToTabs(FeedSwipe.NONE, false, 1, 1));
    }

    @Test
    public void oneGestureIsOnePlace() {
        assertEquals(2, FeedSwipe.target(1, 1.3f, 9000f, FLING, 4));
        assertEquals(2, FeedSwipe.target(1, 2.6f, 9000f, FLING, 4));
        assertEquals(4, FeedSwipe.target(3, 3.2f, 0f, FLING, 4));
        assertEquals(0, FeedSwipe.target(1, 0.8f, 0f, FLING, 4));
        assertEquals(3, FeedSwipe.target(3, 3.1f, 0f, FLING, 4));
    }

    @Test
    public void aPageCaughtInFlightIsNotSkipped() {
        // On its way from 1 to 2, caught early: back is 1, not 0, and on is 3 at most.
        assertEquals(1, FeedSwipe.target(2, 1.3f, -9000f, FLING, 4));
        assertEquals(1, FeedSwipe.target(2, 0.9f, -9000f, FLING, 4));
        assertEquals(2, FeedSwipe.target(2, 1.3f, 9000f, FLING, 4));
    }

    @Test
    public void nothingBeyondTheEnds() {
        assertEquals(4, FeedSwipe.target(4, 4.4f, 9000f, FLING, 4));
        assertEquals(0, FeedSwipe.target(0, -0.1f, -9000f, FLING, 4));
        assertEquals(0, FeedSwipe.clamp(3, -1));
        assertEquals(-0.1f, FeedSwipe.stretch(-0.2f, 4, 0.5f, 0.3f), 0.0001f);
        assertEquals(4.3f, FeedSwipe.stretch(5f, 4, 0.5f, 0.3f), 0.0001f);
        assertEquals(2.5f, FeedSwipe.stretch(2.5f, 4, 0.5f, 0.3f), 0f);
    }
}
