package org.telegram.ui.maktub.feed;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/**
 * Decides the order of one visit to the Feed. A post's place depends on how fresh it is, on what stands right before
 * it, so that channels and kinds of post take turns, and on chance, which is different on every visit and the same
 * within one. Posts already seen wait until there is nothing else. Plain Java, no Android.
 */
final class FeedPlanner {

    static final int TEXT = 0, PHOTO = 1, VIDEO = 2, ALBUM = 3, AUDIO = 4;

    /**
     * Points. An hour of age costs 1, a day 4.6, a week 7.4. Everything else together makes 6 at most, less than
     * what lies between the last hour and last week.
     */
    static final double CHANCE = 2;
    private static final double SAME_CHANNEL = 1, SAME_CHANNEL_MOST = 3, SAME_KIND = 0.5, SAME_SEED = 3, CONTACT = 1;

    static final class Post {
        final String key;
        final long channel;
        final int date, kind;
        /** For a post of a similar channel: the followed channel it is similar to. */
        final long seed;
        /** The key of the post this one is a forwarded copy of, or its own. */
        final String origin;

        Post(String key, long channel, int date, int kind, long seed) {
            this(key, channel, date, kind, seed, key);
        }

        Post(String key, long channel, int date, int kind, long seed, String origin) {
            this.key = key;
            this.channel = channel;
            this.date = date;
            this.kind = kind;
            this.seed = seed;
            this.origin = origin;
        }
    }

    private final long seed;
    private final FeedMixer mixer = new FeedMixer();
    private int lastKind = -1, sameKind;

    FeedPlanner(Random random) {
        seed = random.nextLong();
    }

    /** What a post's age is worth: the difference between one hour and ten matters more than between ten days and eleven. */
    static double freshness(int date, int now) {
        return -Math.log(1 + Math.max(0, now - date) / 3600.0) / Math.log(2);
    }

    /** From 0 to 1, by the post alone: it does not depend on when the post was loaded or how often it was asked for. */
    private double chance(String key) {
        long x = seed;
        for (int i = 0; i < key.length(); i++) x = (x ^ key.charAt(i)) * 0x100000001B3L;
        x = (x ^ (x >>> 30)) * 0xBF58476D1CE4E5B9L;
        x = (x ^ (x >>> 27)) * 0x94D049BB133111EBL;
        return ((x ^ (x >>> 31)) >>> 11) / (double) (1L << 53);
    }

    private double channelCost(long channel) {
        return Math.min(SAME_CHANNEL_MOST, SAME_CHANNEL * mixer.count(channel));
    }

    double score(Post post, int now) {
        final double kinds = post.kind == lastKind ? SAME_KIND * Math.min(2, sameKind) : 0;
        return freshness(post.date, now) + CHANCE * chance(post.key) - channelCost(post.channel) - kinds;
    }

    /** What a post not loaded yet is likely to be worth, when it is no newer than this. */
    double expected(long channel, int date, int now) {
        return freshness(date, now) + CHANCE / 2 - channelCost(channel);
    }

    /** The post to show next: an unseen one while there is any. Null when there is none at all. */
    Post pick(List<Post> posts, Collection<String> seen, int now) {
        final Post unseen = pick(posts, seen, now, false);
        return unseen != null ? unseen : pick(posts, seen, now, true);
    }

    Post pick(List<Post> posts, Collection<String> seen, int now, boolean fromSeen) {
        Post best = null, other = null;
        double bestScore = 0, otherScore = 0;
        for (Post post : posts) {
            if (seen.contains(post.key) != fromSeen) continue;
            final double score = score(post, now);
            if (best == null || score > bestScore) {
                best = post;
                bestScore = score;
            }
            if (!mixer.isLast(post.channel) && (other == null || score > otherScore)) {
                other = post;
                otherScore = score;
            }
        }
        return other == null || best == other || !mixer.prefersOther(best.date, other.date) ? best : other;
    }

    void emitted(Post post) {
        mixer.emitted(post.channel);
        sameKind = post.kind == lastKind ? sameKind + 1 : 1;
        lastKind = post.kind;
    }

    /**
     * A post for a not joined channel's place, or null: none of a channel that is {@code near}, rather of another seed than the
     * last. Contacts' channels are preferred a little, until they have had their part ({@code enoughOfContacts}).
     */
    Post pickSimilar(List<Post> posts, Collection<String> seen, HashSet<Long> near, long lastSeed, Collection<Long> contacts, boolean enoughOfContacts, int now) {
        if (enoughOfContacts) {
            final HashSet<Long> others = new HashSet<>(near);
            others.addAll(contacts);
            final Post other = pickSimilar(posts, seen, others, lastSeed, contacts, false, now);
            // Rather one more of theirs than a hole in the share.
            if (other != null) return other;
        }
        Post best = null;
        double bestScore = 0;
        for (Post post : posts) {
            if (seen.contains(post.key) || near.contains(post.channel)) continue;
            final double score = freshness(post.date, now) / 2 + CHANCE * chance(post.key) - (post.seed == lastSeed ? SAME_SEED : 0) + (contacts.contains(post.channel) ? CONTACT : 0);
            if (best == null || score > bestScore) {
                best = post;
                bestScore = score;
            }
        }
        return best;
    }
}
