package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedCenterTest {

    /** A page: the header ends at 100, words may start at 140, end at 780, and the tab bar starts at 800. */
    private static int top(int height) {
        return FeedCenter.top(100, 800, 140, 780, height);
    }

    @Test
    public void shortWordsStandInTheMiddleBetweenHeaderAndTabBar() {
        assertEquals(400, top(100));
        final int height = 300, y = top(height);
        assertEquals(y - 100, 800 - (y + height));
    }

    @Test
    public void wordsAsTallAsTheRoomStartAtTheTop() {
        assertEquals(140, top(640));
        assertEquals(140, top(900));
    }

    @Test
    public void wordsNeverRunPastTheirEnd() {
        for (int height = 20; height <= 640; height += 20) {
            assertTrue(top(height) >= 140);
            assertTrue(top(height) + height <= 780);
        }
    }

    @Test
    public void discIsAsLargeAsTheRoomAllows() {
        assertEquals(300, FeedCenter.disc(100, 800, 120, 780, 150, 700, 200, 300, 96));
    }

    @Test
    public void discShrinksForALongCaption() {
        final int size = FeedCenter.disc(100, 800, 120, 780, 500, 700, 200, 300, 96);
        assertTrue(size < 300 && size + 500 <= 660);
    }

    @Test
    public void wideDiscEndsAboveTheButtons() {
        final int size = FeedCenter.disc(100, 800, 120, 780, 150, 420, 200, 300, 96);
        assertTrue(size <= 200 || FeedCenter.top(100, 800, 120, 780, size + 150) + size <= 420);
    }
}
