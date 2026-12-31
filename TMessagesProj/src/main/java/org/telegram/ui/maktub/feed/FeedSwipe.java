package org.telegram.ui.maktub.feed;

/** What a finger means: up and down go between posts, sideways between the pictures of one. Plain Java, no Android. */
final class FeedSwipe {

    static final int NONE = 0, VERTICAL = 1, SIDEWAYS = 2;

    /** A movement counts as sideways only when it is this much longer across than along: a slanted swipe goes to a post. */
    static final float SIDEWAYS_RATIO = 1.5f;

    /** The direction of a movement from where the finger came down; {@link #NONE} while it is short or unclear. */
    static int axis(float dx, float dy, float slop) {
        final float x = Math.abs(dx), y = Math.abs(dy);
        if (x <= slop && y <= slop) return NONE;
        if (x > y * SIDEWAYS_RATIO) return SIDEWAYS;
        return y >= x || y > slop * 2 ? VERTICAL : NONE;
    }

    /** From the edge of the screen a movement goes to a post only when it is this much longer along than across. */
    static final float EDGE_RATIO = 2f;

    /**
     * {@link #axis} for a finger that came down where the system's back gesture begins. The system turns down a back
     * swipe that is too slanted, and that one must not turn a page either. Never {@link #SIDEWAYS}.
     */
    static int edgeAxis(float dx, float dy, float slop) {
        return Math.abs(dy) > slop * 2 && isAlong(dx, dy) ? VERTICAL : NONE;
    }

    /** Whether a finger from the edge has moved up or down, all in all, and not across. */
    static boolean isAlong(float dx, float dy) {
        return Math.abs(dy) > Math.abs(dx) * EDGE_RATIO;
    }

    /**
     * Whether a movement may change the tab around the Feed: only a clearly sideways one over a post with nothing
     * beside it. Both the post under the finger as it came down and the one there now count, as it can change meanwhile.
     * An album keeps every sideways movement, at its first and last picture too.
     */
    static boolean leavesToTabs(int axis, boolean moving, int stopsAtDown, int stops) {
        return axis == SIDEWAYS && !moving && stopsAtDown <= 1 && stops <= 1;
    }

    /**
     * Where a finger's movement ends: one place at most from {@code origin}, whatever the speed. For a finger that
     * catches a page in flight the origin is where that page was going, or a swipe back would skip a page.
     */
    static int target(int origin, float position, float speed, float fling, int last) {
        int to = Math.round(position);
        if (Math.abs(speed) > fling) to = speed > 0 ? (int) Math.floor(position) + 1 : (int) Math.ceil(position) - 1;
        else if (Math.abs(position - origin) > 0.16f) to = position > origin ? origin + 1 : origin - 1;
        return clamp(Math.max(origin - 1, Math.min(origin + 1, to)), last);
    }

    /** Past either end the content follows the finger less and less willingly. */
    static float stretch(float value, int last, float start, float end) {
        return value < 0 ? value * start : value > last ? last + (value - last) * end : value;
    }

    static int clamp(int value, int last) {
        return Math.max(0, Math.min(Math.max(0, last), value));
    }

    private FeedSwipe() {}
}
