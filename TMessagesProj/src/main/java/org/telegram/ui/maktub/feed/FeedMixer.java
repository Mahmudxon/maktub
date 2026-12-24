package org.telegram.ui.maktub.feed;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Random;

/** Distances in the feed: between posts of one channel, and between ads or similar channels. Plain Java, no Android. */
final class FeedMixer {

    static final int WINDOW = 12;
    /** A neighbour this much older is still preferred to a second post in a row from one channel. */
    static final int SAME_CHANNEL_SLACK_SECONDS = 3 * 24 * 60 * 60;
    static final int MAX_IN_A_ROW = 3;
    static final int MIN_AD_GAP = 7, MAX_AD_GAP = 15;

    private final ArrayDeque<Long> recent = new ArrayDeque<>();

    /** How many of the last posts were this channel's. */
    int count(long channel) {
        int count = 0;
        for (Long id : recent) {
            if (id == channel) count++;
        }
        return count;
    }

    boolean isLast(long channel) {
        return !recent.isEmpty() && recent.peekLast() == channel;
    }

    /** The best post follows one of its own channel: true to show another channel's best instead. */
    boolean prefersOther(int date, int otherDate) {
        return (long) date - otherDate <= SAME_CHANNEL_SLACK_SECONDS || inARow() >= MAX_IN_A_ROW;
    }

    private int inARow() {
        int count = 0;
        final Long last = recent.peekLast();
        for (Iterator<Long> it = recent.descendingIterator(); it.hasNext(); ) {
            if (!it.next().equals(last)) break;
            count++;
        }
        return count;
    }

    void emitted(long channel) {
        recent.addLast(channel);
        while (recent.size() > WINDOW) recent.removeFirst();
    }

    /**
     * Where the next page of a special kind may go, or -1: before an existing page, not before {@code from}, and at
     * least {@code gap} counted pages after the previous special one or the start.
     */
    static int slot(boolean[] counted, boolean[] special, int from, int gap) {
        int last = -1;
        for (int i = 0; i < special.length; i++) {
            if (special[i]) last = i;
        }
        int count = 0;
        for (int i = last + 1; i < counted.length; i++) {
            if (count >= gap && i >= from) return i;
            if (counted[i]) count++;
        }
        return -1;
    }

    /** The number of posts before the next ad: by chance, and never the same twice in a row. {@code previous}: 0 if none. */
    static int nextAdGap(Random random, int previous) {
        final boolean known = previous >= MIN_AD_GAP && previous <= MAX_AD_GAP;
        final int gap = MIN_AD_GAP + random.nextInt(MAX_AD_GAP - MIN_AD_GAP + (known ? 0 : 1));
        return known && gap >= previous ? gap + 1 : gap;
    }

    /** A place for an ad: never right next to the page on screen and its neighbours, which are already bound. */
    static int adPosition(boolean[] organic, boolean[] ads, int current, int gap) {
        return slot(organic, ads, current + 2, gap);
    }
}
