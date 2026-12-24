package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;

public class FeedReplyRulesTest {

    @Test
    public void aMessageNumberMakesAReply() {
        assertTrue(FeedReplyRules.isReply(7, 0, false, 0, false, false));
    }

    @Test
    public void theRootOfATopicIsNotAReply() {
        assertFalse(FeedReplyRules.isReply(7, 0, true, 0, false, false));
        assertTrue(FeedReplyRules.isReply(9, 7, true, 0, false, false));
    }

    @Test
    public void storiesAndUnsentMessagesAreNotShown() {
        assertFalse(FeedReplyRules.isReply(0, 0, false, 5, false, false));
        assertFalse(FeedReplyRules.isReply(7, 0, false, 0, true, false));
    }

    @Test
    public void withoutANumberTheHeaderMustBringTheOriginal() {
        assertFalse(FeedReplyRules.isReply(0, 0, false, 0, false, false));
        assertTrue(FeedReplyRules.isReply(0, 0, false, 0, false, true));
    }

    @Test
    public void onlyPagesNearTheShownOneLoad() {
        assertArrayEquals(new int[] {0, 4}, FeedReplyRules.near(0, 40));
        assertArrayEquals(new int[] {9, 14}, FeedReplyRules.near(10, 40));
        assertArrayEquals(new int[] {38, 39}, FeedReplyRules.near(39, 40));
    }

    @Test
    public void oneBatchForEachChannelAndNoMessageTwice() {
        final Map<Long, ArrayList<Integer>> batches = FeedReplyRules.batches();
        FeedReplyRules.add(batches, -1, 5);
        FeedReplyRules.add(batches, -2, 5);
        FeedReplyRules.add(batches, -1, 6);
        FeedReplyRules.add(batches, -1, 5);
        assertEquals(2, batches.size());
        assertEquals(Arrays.asList(5, 6), batches.get(-1L));
    }

    @Test
    public void aSmallPageGivesTheCardLessAndThenNothing() {
        assertEquals(3, FeedReplyRules.lines(600, false));
        assertEquals(2, FeedReplyRules.lines(600, true));
        assertEquals(1, FeedReplyRules.lines(200, false));
        assertEquals(0, FeedReplyRules.lines(100, false));
    }
}
