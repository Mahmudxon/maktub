package org.telegram.ui.maktub.feed;

import java.util.ArrayList;
import java.util.Collections;

/** When a tap may vote, what of a poll is shown and how its percentages are rounded. Plain Java, no Android. */
final class FeedPollRules {

    // MARK: what a tap on an answer does

    static final int NOTHING = 0;
    /** The poll in its channel. */
    static final int OPEN = 1;
    static final int VOTE = 2;
    static final int TICK = 3;
    /** Says why this user may not vote. */
    static final int EXPLAIN = 4;
    /** The whole poll, when the page has no room for it. */
    static final int ALL = 5;
    /** "Vote" was pressed with nothing ticked. */
    static final int PICK = 6;

    /**
     * {@code onlyInChannel}: the poll has something the Feed cannot show, so it takes no votes here. Nobody votes for an
     * answer without having all of them in front of them, hence {@code cut}.
     */
    static int onAnswer(boolean sending, boolean onlyInChannel, boolean cut, boolean voted, boolean over, boolean restricted, boolean multiple) {
        if (sending) return NOTHING;
        if (onlyInChannel) return OPEN;
        if (cut) return ALL;
        if (voted || over) return OPEN;
        if (restricted) return EXPLAIN;
        return multiple ? TICK : VOTE;
    }

    /** Past its closing time a poll takes no votes, even before the server has said that it is closed. */
    static boolean isOver(boolean closed, int closeDate, int now) {
        return closed || closeDate > 0 && closeDate <= now;
    }

    // MARK: results

    /** Whether the numbers at hand are numbers at all: until the vote the server leaves them out. */
    static boolean isKnown(int[] voters, int total, boolean voted) {
        for (int count : voters) {
            if (count > 0) return true;
        }
        return total == 0 && !voted;
    }

    /** {@code hidden}: until the poll closes only its creator sees the results. */
    static boolean showsResults(boolean known, boolean voted, boolean closed, boolean restricted, boolean hidden, boolean creator) {
        return known && (voted || closed || restricted) && (closed || creator || !hidden);
    }

    /** Percentages rounded the way the chat rounds them, so that a poll reads the same in both places. */
    static int[] percents(int[] voters, int total) {
        final int count = voters.length;
        final int[] percents = new int[count];
        if (total <= 0) return percents;
        final float[] rest = new float[count];
        int left = 100, previous = 0;
        boolean different = false;
        for (int i = 0; i < count; i++) {
            final float percent = 100 * Math.max(0f, Math.min(1f, voters[i] / (float) total));
            percents[i] = (int) percent;
            rest[i] = percent - percents[i];
            if (previous == 0) previous = percents[i];
            else if (percents[i] != 0 && percents[i] != previous) different = true;
            left -= percents[i];
        }
        if (!different || left == 0) return percents;
        final ArrayList<Integer> order = new ArrayList<>();
        for (int i = 0; i < count; i++) order.add(i);
        Collections.sort(order, (a, b) -> rest[a] != rest[b] ? Float.compare(rest[b], rest[a]) : Integer.compare(percents[a], percents[b]));
        for (int i = 0; i < count && left > 0; i++) {
            final int at = order.get(i);
            if (percents[at] == 0) continue;
            percents[at]++;
            left--;
        }
        return percents;
    }

    // MARK: why a vote failed

    static final int FAILED = 0, CLOSED = 1, OFTEN = 2, ONCE = 3;

    static int reason(String error) {
        if (error == null) return FAILED;
        if (error.contains("POLL_CLOSED")) return CLOSED;
        if (error.startsWith("FLOOD_WAIT")) return OFTEN;
        return error.contains("REVOTE") ? ONCE : FAILED;
    }

    // MARK: a touch

    static final int NONE = -1;
    /** A finger that rests longer than this was not a tap. */
    static final int LONGEST_TAP_MS = 500;
    /** The page must have stood still for this long before the finger came down. */
    static final int STILL_MS = 250;

    /**
     * One touch on the poll. It counts only when the page stood still from beginning to end, the finger stayed where it
     * came down, left soon, and there is the same thing under it as before.
     */
    static final class Tap {
        private int target = NONE;
        private float x, y;
        private long at;

        void down(int target, float x, float y, long time, boolean still) {
            this.target = still ? target : NONE;
            this.x = x;
            this.y = y;
            at = time;
        }

        void move(float x, float y, float slop) {
            if (Math.abs(x - this.x) > slop || Math.abs(y - this.y) > slop) cancel();
        }

        /** Another finger, a swipe, or the poll has changed under the finger. */
        void cancel() {
            target = NONE;
        }

        /** What is pressed right now. */
        int target() {
            return target;
        }

        /** What was tapped, or {@link #NONE}. */
        int up(int target, float x, float y, float slop, long time, boolean still) {
            move(x, y, slop);
            final int tapped = still && time - at <= LONGEST_TAP_MS && target == this.target ? target : NONE;
            cancel();
            return tapped;
        }
    }

    private FeedPollRules() {}
}
