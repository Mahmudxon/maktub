package org.telegram.ui.maktub.feed;

/** Places a page's words, or its disc and words, in the middle of the page. Plain Java, no Android. */
final class FeedCenter {

    /**
     * The top of a group centred between {@code from} and {@code to} (the header and the tab bar). It never starts above
     * {@code min}; a group as tall as the whole room starts exactly there.
     */
    static int top(int from, int to, int min, int end, int height) {
        return Math.max(min, Math.min(end - height, (from + to - height) / 2));
    }

    /**
     * The largest disc, over {@code below} pixels of words, that fits between {@code min} and {@code end} and clears the
     * buttons, which start at {@code buttons}. A disc of {@code narrow} or less stands beside them.
     */
    static int disc(int from, int to, int min, int end, int below, int buttons, int narrow, int largest, int smallest) {
        for (int size = largest; size > smallest; size -= 2) {
            if (size + below > end - min) continue;
            if (size <= narrow || top(from, to, min, end, size + below) + size <= buttons) return size;
        }
        return smallest;
    }

    private FeedCenter() {}
}
