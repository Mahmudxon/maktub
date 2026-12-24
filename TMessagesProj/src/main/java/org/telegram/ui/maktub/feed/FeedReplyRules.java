package org.telegram.ui.maktub.feed;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** What counts as a reply, which originals to ask for and how tall their card may be. Plain Java, no Android. */
final class FeedReplyRules {

    private static final int BEHIND = 1, AHEAD = 4;

    /**
     * True for a reply to a post. A post in a forum's topic also has a reply header, with the topic's first message and
     * no top id: that is a place, not a reply. {@code carried}: the header itself brings something of the original.
     */
    static boolean isReply(int messageId, int topId, boolean forumTopic, int storyId, boolean unsent, boolean carried) {
        if (storyId != 0 || unsent) return false;
        return messageId > 0 ? !forumTopic || topId != 0 : carried;
    }

    /** The first and the last page, of {@code count}, whose originals are worth loading while this one is on screen. */
    static int[] near(int index, int count) {
        return new int[] {Math.max(0, index - BEHIND), Math.min(count - 1, index + AHEAD)};
    }

    /** Requests are per channel: puts the message into its channel's batch, once. */
    static void add(Map<Long, ArrayList<Integer>> batches, long dialogId, int id) {
        ArrayList<Integer> batch = batches.get(dialogId);
        if (batch == null) batches.put(dialogId, batch = new ArrayList<>());
        if (!batch.contains(id)) batch.add(id);
    }

    static Map<Long, ArrayList<Integer>> batches() {
        return new LinkedHashMap<>();
    }

    /**
     * Lines of the original's text on a page with this much room, in dp, for the card and the words; 0 for no card.
     * One that is still to come gets two, whatever it brings.
     */
    static int lines(float room, boolean waiting) {
        return room < 180 ? 0 : room < 300 ? 1 : waiting || room < 420 ? 2 : 3;
    }

    private FeedReplyRules() {}
}
