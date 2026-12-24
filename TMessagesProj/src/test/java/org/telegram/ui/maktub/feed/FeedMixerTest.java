package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedMixerTest {

    @Test
    public void nothingIsPutWhereTheUserHasBeen() {
        final boolean[] counted = {true, true, true, true, true, true}, special = new boolean[6];
        assertEquals(2, FeedMixer.slot(counted, special, 0, 2));
        assertEquals(4, FeedMixer.slot(counted, special, 4, 2));
        assertEquals(-1, FeedMixer.slot(counted, special, 6, 2));
    }

    @Test
    public void thirdInARowIsTheLastWhileOthersHavePosts() {
        final FeedMixer mixer = new FeedMixer();
        final int week = 7 * 24 * 60 * 60;
        for (int i = 0; i < 3; i++) {
            assertEquals(false, mixer.prefersOther(week, 0));
            mixer.emitted(1);
        }
        assertTrue(mixer.isLast(1));
        assertEquals(3, mixer.count(1));
        assertTrue(mixer.prefersOther(week, 0));
    }

    @Test
    public void adsKeepTheirDistance() {
        final boolean[] organic = new boolean[30], ads = new boolean[30];
        for (int i = 0; i < 30; i++) organic[i] = true;
        assertEquals(6, FeedMixer.adPosition(organic, ads, 0, 6));
        // Never next to the page on screen.
        assertEquals(7, FeedMixer.adPosition(organic, ads, 5, 6));
        organic[6] = false;
        ads[6] = true;
        assertEquals(13, FeedMixer.adPosition(organic, ads, 0, 6));
        assertEquals(22, FeedMixer.adPosition(organic, ads, 20, 6));
    }

    @Test
    public void adGapsAreDrawnFromSevenToFifteen() {
        final java.util.Random random = new java.util.Random(1);
        final java.util.TreeSet<Integer> seen = new java.util.TreeSet<>();
        int gap = 0;
        for (int i = 0; i < 5000; i++) {
            final int next = FeedMixer.nextAdGap(random, gap);
            assertTrue(next != gap);
            seen.add(gap = next);
        }
        assertEquals(9, seen.size());
        assertEquals(7, (int) seen.first());
        assertEquals(15, (int) seen.last());
    }

    @Test
    public void noAdInAShortFeed() {
        assertEquals(-1, FeedMixer.adPosition(new boolean[] {true, true, true, true, true, true}, new boolean[6], 0, 6));
    }
}
