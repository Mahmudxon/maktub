package org.telegram.ui.maktub.feed;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * What is known of the channels that contacts have on their profiles, and when the server may be asked about one more
 * contact. It is meant to be slow: the most written-to come first, and the rest over days. Ids only, no names.
 * Plain Java, no Android; times are in seconds.
 */
final class FeedContacts {

    /** Questions to the server in one visit to the Feed, and in one day however many visits there are. */
    static final int PER_VISIT = 10, PER_DAY = 40;
    /** The first question comes this long after the Feed is opened, the next ones this far apart, and up to so much more. */
    static final long FIRST_DELAY_MS = 6000, GAP_MS = 5000, GAP_MORE_MS = 5000;
    static final int DAY = 24 * 60 * 60;
    /** An answer is good for so long. */
    static final int RECHECK_CHANNEL = 7 * DAY, RECHECK_NONE = 30 * DAY;
    /** Told to wait, by however little: no more questions for a day at least. */
    static final int AFTER_FLOOD = DAY;

    /** With this many contacts' posts among the last so many of not joined channels, another kind is due: half at most. */
    static final int WINDOW = 5, MOST_IN_WINDOW = 3;

    static final class Known {
        /** 0: none. */
        final long channel;
        final int time;

        Known(long channel, int time) {
            this.channel = channel;
            this.time = time;
        }
    }

    static final class Contact {
        final long id;
        /** Telegram's own measure of how much the user writes to them, 0 when it is not known. */
        final double rating;
        /** The last message with them, or when they were last online. */
        final int active;

        Contact(long id, double rating, int active) {
            this.id = id;
            this.rating = rating;
            this.active = active;
        }
    }

    final HashMap<Long, Known> known = new HashMap<>();
    int dayStart, askedToday, notBefore;
    /** Not kept: a visit ends with the app. */
    private int askedInVisit;

    FeedContacts copy() {
        final FeedContacts copy = new FeedContacts();
        copy.known.putAll(known);
        copy.dayStart = dayStart;
        copy.askedToday = askedToday;
        copy.notBefore = notBefore;
        return copy;
    }

    /** When a contact was last about: {@code online} is Telegram's status, which below zero says only roughly when. */
    static int active(int online, int lastMessage, int now) {
        final int at;
        if (online == -100 || online == -1000) at = now - 2 * DAY;
        else if (online == -101 || online == -1001) at = now - 7 * DAY;
        else if (online == -102 || online == -1002) at = now - 30 * DAY;
        else at = Math.min(now, online);
        return Math.max(0, Math.max(at, lastMessage));
    }

    long channelOf(long contact) {
        final Known one = known.get(contact);
        return one == null ? 0 : one.channel;
    }

    /** From Telegram's own storage. Its age is unknown: the time of the first sight stays, so that it is checked one day. */
    boolean stored(long contact, long channel, int now) {
        final Known one = known.get(contact);
        if (one != null && one.channel == channel) return false;
        known.put(contact, new Known(channel, now));
        return true;
    }

    /** From the server, just now. */
    boolean answered(long contact, long channel, int now) {
        final Known one = known.put(contact, new Known(channel, now));
        return (one == null ? 0 : one.channel) != channel;
    }

    void visit() {
        askedInVisit = 0;
    }

    boolean mayAsk(int now) {
        // A clock set back must not stop the questions for good.
        if (notBefore > now + 30 * DAY) notBefore = now + AFTER_FLOOD;
        if (now - dayStart >= DAY || now < dayStart) {
            dayStart = now;
            askedToday = 0;
        }
        return now >= notBefore && askedInVisit < PER_VISIT && askedToday < PER_DAY;
    }

    void asked() {
        askedInVisit++;
        askedToday++;
    }

    /** The server did not answer: no more in this visit. */
    void stopVisit() {
        askedInVisit = PER_VISIT;
    }

    /** The server refuses: {@code wait} is what it has asked for, 0 when it has not said. */
    void refused(int wait, int now) {
        stopVisit();
        notBefore = Math.max(notBefore, now + Math.max(AFTER_FLOOD, wait));
    }

    static long gap(Random random) {
        return GAP_MS + (long) (random.nextDouble() * GAP_MORE_MS);
    }

    private boolean isDue(long contact, int now) {
        final Known one = known.get(contact);
        return one == null || now - one.time >= (one.channel == 0 ? RECHECK_NONE : RECHECK_CHANNEL);
    }

    /** Whom to ask about next: those never asked about first, in order; then the old answers. Null: nobody. */
    Contact next(Collection<Contact> contacts, int now) {
        Contact best = null;
        for (Contact contact : contacts) {
            if (isDue(contact.id, now) && (best == null || compare(contact, best) < 0)) best = contact;
        }
        return best;
    }

    private int compare(Contact a, Contact b) {
        final boolean isNewA = !known.containsKey(a.id), isNewB = !known.containsKey(b.id);
        if (isNewA != isNewB) return isNewA ? -1 : 1;
        if (a.rating != b.rating) return Double.compare(b.rating, a.rating);
        if (a.active != b.active) return Integer.compare(b.active, a.active);
        return Long.compare(a.id, b.id);
    }

    /** Whose channel each one is: the closer contact's when two have the same. */
    HashMap<Long, Long> owners(Collection<Contact> contacts) {
        final HashMap<Long, Contact> best = new HashMap<>();
        for (Contact contact : contacts) {
            final long channel = channelOf(contact.id);
            if (channel == 0) continue;
            final Contact other = best.get(channel);
            if (other == null || closer(contact, other)) best.put(channel, contact);
        }
        final HashMap<Long, Long> owners = new HashMap<>();
        for (Map.Entry<Long, Contact> entry : best.entrySet()) owners.put(entry.getKey(), entry.getValue().id);
        return owners;
    }

    private static boolean closer(Contact a, Contact b) {
        if (a.rating != b.rating) return a.rating > b.rating;
        return a.active != b.active ? a.active > b.active : a.id < b.id;
    }
}
