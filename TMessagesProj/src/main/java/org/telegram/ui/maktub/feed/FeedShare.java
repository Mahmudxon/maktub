package org.telegram.ui.maktub.feed;

import java.util.Random;

/**
 * How many of the posts come from channels the user has not joined, and where they stand. The share holds in every short
 * stretch, yet the order has no beat: each post is drawn by chance, within what the posts before it still allow.
 * Plain Java, no Android.
 */
final class FeedShare {

    /** The part of similar channels among all posts; stories and ads are not counted. */
    static final double SIMILAR_SHARE = 0.6;

    /** Kinds of page. */
    static final int FOLLOWED = 0, SIMILAR = 1, OTHER = 2;

    static final int MAX_SIMILAR_IN_A_ROW = 3;
    private static final int MAX_FOLLOWED_IN_A_ROW = 2;
    /** How far the count may be from the exact share. Two such distances are less than 2 posts: 5 to 7 in any ten. */
    private static final double SLACK = 0.9;
    /** Similar posts that were missing are made up for, but no more than this many of them. */
    private static final double MOST_OWED = 3;
    /** The page the user has got to and two more stay as they are. */
    private static final int FIXED_AHEAD = 3;

    private final long seed;

    FeedShare(Random random) {
        seed = random.nextLong();
    }

    /** The first index where a page may still be put in. {@code reached}: the farthest page the user has got to, or -1. */
    static int open(boolean shown, int reached) {
        return shown ? Math.max(0, reached) + FIXED_AHEAD : 0;
    }

    /**
     * The next index, {@code from} or later, at which a similar post is due, or -1. {@code atEnd}: whether one may
     * stand after the last page. The first post is always a followed one.
     */
    int place(int[] kinds, int from, boolean atEnd) {
        double owed = 0;
        int count = 0, similar = 0, followed = 0;
        for (int i = 0; i < kinds.length || atEnd && i == kinds.length; i++) {
            if (i >= from && count > 0 && !isFollowedBySimilar(kinds, i) && isDue(owed, count, similar, followed)) return i;
            if (i == kinds.length || kinds[i] == OTHER) continue;
            count++;
            if (kinds[i] == SIMILAR) {
                owed = Math.max(-MOST_OWED, owed - (1 - SIMILAR_SHARE));
                similar++;
                followed = 0;
            } else {
                owed = Math.min(MOST_OWED, owed + SIMILAR_SHARE);
                followed++;
                similar = 0;
            }
        }
        return -1;
    }

    /** The one that is due already stands here. */
    private static boolean isFollowedBySimilar(int[] kinds, int i) {
        while (i < kinds.length && kinds[i] == OTHER) i++;
        return i < kinds.length && kinds[i] == SIMILAR;
    }

    private boolean isDue(double owed, int count, int similar, int followed) {
        if (similar >= MAX_SIMILAR_IN_A_ROW) return false;
        if (followed >= MAX_FOLLOWED_IN_A_ROW || owed + SIMILAR_SHARE > SLACK) return true;
        if (owed - (1 - SIMILAR_SHARE) < -SLACK) return false;
        return new Random(seed + count * 0x9E3779B97F4A7C15L).nextDouble() < SIMILAR_SHARE;
    }
}
