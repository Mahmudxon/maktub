package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FeedPollRulesTest {

    private static final float SLOP = 8;

    private static int onAnswer(boolean sending, boolean onlyInChannel, boolean cut, boolean voted, boolean over, boolean restricted, boolean multiple) {
        return FeedPollRules.onAnswer(sending, onlyInChannel, cut, voted, over, restricted, multiple);
    }

    // MARK: when a tap votes

    @Test
    public void anOpenPollTakesAVoteOrATick() {
        assertEquals(FeedPollRules.VOTE, onAnswer(false, false, false, false, false, false, false));
        assertEquals(FeedPollRules.TICK, onAnswer(false, false, false, false, false, false, true));
    }

    @Test
    public void whileAVoteIsSentATapDoesNothing() {
        for (int i = 0; i < 64; i++) {
            assertEquals(FeedPollRules.NOTHING, onAnswer(true, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0, (i & 16) != 0, (i & 32) != 0));
        }
    }

    @Test
    public void onlyAWholeOpenPollWithoutAVoteIsEverVotedIn() {
        for (int i = 0; i < 64; i++) {
            final int action = onAnswer(false, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0, (i & 16) != 0, (i & 32) != 0);
            assertEquals((i & 31) == 0, action == FeedPollRules.VOTE || action == FeedPollRules.TICK);
        }
    }

    @Test
    public void aCutPollOpensWholeAndARestrictedOneExplains() {
        assertEquals(FeedPollRules.ALL, onAnswer(false, false, true, false, false, false, false));
        assertEquals(FeedPollRules.EXPLAIN, onAnswer(false, false, false, false, false, true, true));
        assertEquals(FeedPollRules.OPEN, onAnswer(false, true, true, false, false, false, false));
        // Closed: there is nothing left to explain.
        assertEquals(FeedPollRules.OPEN, onAnswer(false, false, false, false, true, true, false));
    }

    @Test
    public void theClosingTimeEndsAPollByItself() {
        assertTrue(FeedPollRules.isOver(true, 0, 100));
        assertFalse(FeedPollRules.isOver(false, 0, 100));
        assertFalse(FeedPollRules.isOver(false, 101, 100));
        assertTrue(FeedPollRules.isOver(false, 100, 100));
    }

    // MARK: a touch

    private static FeedPollRules.Tap down(int target, boolean still) {
        final FeedPollRules.Tap tap = new FeedPollRules.Tap();
        tap.down(target, 100, 100, 1000, still);
        return tap;
    }

    @Test
    public void aShortTouchInPlaceIsATap() {
        assertEquals(2, down(2, true).up(2, 103, 98, SLOP, 1090, true));
    }

    @Test
    public void aSwipeNeverCounts() {
        final FeedPollRules.Tap tap = down(2, true);
        tap.move(100, 120, SLOP);
        // Back to where it began: it was a movement all the same.
        tap.move(100, 100, SLOP);
        assertEquals(FeedPollRules.NONE, tap.up(2, 100, 100, SLOP, 1090, true));
        // A slanted or sideways one that the pager did not take is none either.
        assertEquals(FeedPollRules.NONE, down(2, true).up(2, 112, 108, SLOP, 1090, true));
    }

    @Test
    public void aMovingPageTakesNoTap() {
        assertEquals(FeedPollRules.NONE, down(2, false).up(2, 100, 100, SLOP, 1090, true));
        assertEquals(FeedPollRules.NONE, down(2, true).up(2, 100, 100, SLOP, 1090, false));
    }

    @Test
    public void aRestingFingerIsNoTap() {
        assertEquals(2, down(2, true).up(2, 100, 100, SLOP, 1500, true));
        assertEquals(FeedPollRules.NONE, down(2, true).up(2, 100, 100, SLOP, 1501, true));
    }

    @Test
    public void anotherAnswerUnderTheFingerIsNoTap() {
        assertEquals(FeedPollRules.NONE, down(2, true).up(3, 100, 100, SLOP, 1090, true));
        final FeedPollRules.Tap tap = down(2, true);
        tap.cancel();
        assertEquals(FeedPollRules.NONE, tap.up(2, 100, 100, SLOP, 1090, true));
    }

    @Test
    public void oneTouchIsOneTap() {
        final FeedPollRules.Tap tap = down(2, true);
        assertEquals(2, tap.up(2, 100, 100, SLOP, 1090, true));
        assertEquals(FeedPollRules.NONE, tap.up(2, 100, 100, SLOP, 1095, true));
    }

    // MARK: results

    @Test
    public void resultsWaitForAVoteOrTheEnd() {
        assertFalse(FeedPollRules.showsResults(true, false, false, false, false, false));
        assertTrue(FeedPollRules.showsResults(true, true, false, false, false, false));
        assertTrue(FeedPollRules.showsResults(true, false, true, false, false, false));
        // Who may not vote sees them, as in the chat.
        assertTrue(FeedPollRules.showsResults(true, false, false, true, false, false));
    }

    @Test
    public void hiddenResultsStayHiddenUntilTheEnd() {
        assertFalse(FeedPollRules.showsResults(true, true, false, false, true, false));
        assertFalse(FeedPollRules.showsResults(true, false, false, true, true, false));
        assertTrue(FeedPollRules.showsResults(true, true, false, false, true, true));
        assertTrue(FeedPollRules.showsResults(true, false, true, false, true, false));
    }

    @Test
    public void unknownNumbersAreNeverShown() {
        assertFalse(FeedPollRules.isKnown(new int[] {0, 0}, 40, true));
        assertFalse(FeedPollRules.isKnown(new int[] {0, 0}, 0, true));
        assertTrue(FeedPollRules.isKnown(new int[] {0, 0}, 0, false));
        assertTrue(FeedPollRules.isKnown(new int[] {0, 3}, 3, true));
        assertFalse(FeedPollRules.showsResults(false, true, true, true, false, true));
    }

    // MARK: percentages

    @Test
    public void percentagesOfOneChoiceAddUp() {
        assertArrayEquals(new int[] {50, 50}, FeedPollRules.percents(new int[] {5, 5}, 10));
        assertArrayEquals(new int[] {67, 33}, FeedPollRules.percents(new int[] {2, 1}, 3));
        assertArrayEquals(new int[] {100, 0}, FeedPollRules.percents(new int[] {7, 0}, 7));
        int sum = 0;
        for (int percent : FeedPollRules.percents(new int[] {11, 23, 5, 61, 2, 9}, 111)) sum += percent;
        assertEquals(100, sum);
    }

    @Test
    public void equalAnswersStayEqualAsInTheChat() {
        assertArrayEquals(new int[] {33, 33, 33}, FeedPollRules.percents(new int[] {1, 1, 1}, 3));
    }

    @Test
    public void severalAnswersMayPassAHundred() {
        assertArrayEquals(new int[] {80, 60, 10}, FeedPollRules.percents(new int[] {8, 6, 1}, 10));
    }

    @Test
    public void nobodyVotedOrMoreVotesThanVoters() {
        assertArrayEquals(new int[] {0, 0}, FeedPollRules.percents(new int[] {0, 0}, 0));
        assertArrayEquals(new int[] {100}, FeedPollRules.percents(new int[] {12}, 10));
        assertArrayEquals(new int[0], FeedPollRules.percents(new int[0], 4));
    }

    // MARK: errors

    @Test
    public void errorsAreTold() {
        assertEquals(FeedPollRules.CLOSED, FeedPollRules.reason("MESSAGE_POLL_CLOSED"));
        assertEquals(FeedPollRules.OFTEN, FeedPollRules.reason("FLOOD_WAIT_12"));
        assertEquals(FeedPollRules.ONCE, FeedPollRules.reason("REVOTE_NOT_ALLOWED"));
        assertEquals(FeedPollRules.FAILED, FeedPollRules.reason("CHANNEL_PRIVATE"));
        assertEquals(FeedPollRules.FAILED, FeedPollRules.reason(null));
    }
}
