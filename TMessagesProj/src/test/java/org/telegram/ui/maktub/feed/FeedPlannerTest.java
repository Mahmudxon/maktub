package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public class FeedPlannerTest {

    private static final int NOW = 2_000_000_000, HOUR = 3600, DAY = 24 * HOUR;
    private static final HashSet<String> NONE = new HashSet<>();

    private static FeedPlanner.Post post(String key, long channel, int age, int kind) {
        return new FeedPlanner.Post(key, channel, NOW - age, kind, 0);
    }

    private static FeedPlanner.Post similar(String key, long channel, int age, long seed) {
        return new FeedPlanner.Post(key, channel, NOW - age, FeedPlanner.TEXT, seed);
    }

    /** {@code each} posts of every channel, a few hours apart, of all kinds. */
    private static List<FeedPlanner.Post> channels(int count, int each) {
        final List<FeedPlanner.Post> posts = new ArrayList<>();
        for (int c = 1; c <= count; c++) {
            for (int i = 0; i < each; i++) posts.add(post(c + "_" + i, c, (i * 6 + c) * HOUR, (c + i) % 5));
        }
        return posts;
    }

    private static List<FeedPlanner.Post> plan(long seed, List<FeedPlanner.Post> posts, HashSet<String> seen) {
        final FeedPlanner planner = new FeedPlanner(new Random(seed));
        final List<FeedPlanner.Post> left = new ArrayList<>(posts), order = new ArrayList<>();
        while (true) {
            final FeedPlanner.Post next = planner.pick(left, seen, NOW);
            if (next == null) return order;
            left.remove(next);
            planner.emitted(next);
            order.add(next);
        }
    }

    private static List<String> keys(List<FeedPlanner.Post> posts) {
        final List<String> keys = new ArrayList<>();
        for (FeedPlanner.Post post : posts) keys.add(post.key);
        return keys;
    }

    @Test
    public void everyVisitHasItsOwnOrder() {
        final List<FeedPlanner.Post> posts = channels(8, 5);
        final HashSet<List<String>> orders = new HashSet<>();
        final HashSet<String> first = new HashSet<>();
        for (int seed = 0; seed < 20; seed++) {
            final List<String> order = keys(plan(seed, posts, NONE));
            assertEquals(40, new HashSet<>(order).size());
            orders.add(order);
            first.add(order.get(0));
        }
        assertEquals(20, orders.size());
        assertTrue("the first page differs too: " + first, first.size() > 1);
    }

    @Test
    public void oneVisitKeepsItsOrderHoweverThePostsCome() {
        final List<FeedPlanner.Post> posts = channels(8, 5), shuffled = new ArrayList<>(posts);
        Collections.shuffle(shuffled, new Random(1));
        assertEquals(keys(plan(7, posts, NONE)), keys(plan(7, shuffled, NONE)));
    }

    @Test
    public void seenOnesWaitForTheUnseen() {
        final List<FeedPlanner.Post> posts = channels(5, 4);
        final HashSet<String> seen = new HashSet<>();
        // The newest of each channel.
        for (int c = 1; c <= 5; c++) seen.add(c + "_0");
        final List<String> order = keys(plan(3, posts, seen));
        assertEquals(20, order.size());
        for (int i = 0; i < 20; i++) assertEquals(i >= 15, seen.contains(order.get(i)));
    }

    @Test
    public void whenAllIsSeenItComesAgain() {
        final List<FeedPlanner.Post> posts = channels(3, 3);
        final HashSet<String> seen = new HashSet<>(keys(posts));
        assertNull(new FeedPlanner(new Random(1)).pick(posts, seen, NOW, false));
        assertEquals(9, plan(1, posts, seen).size());
        assertNotEquals(keys(plan(1, posts, seen)), keys(plan(2, posts, seen)));
    }

    @Test
    public void postOfTheLastHourIsNeverBehindLastWeek() {
        for (int seed = 0; seed < 300; seed++) {
            final FeedPlanner planner = new FeedPlanner(new Random(seed));
            // The worst for it: its channel and its kind have just been shown many times, not last.
            for (int i = 0; i < 10; i++) planner.emitted(post("x" + i, 1, HOUR, FeedPlanner.PHOTO));
            planner.emitted(post("y", 3, HOUR, FeedPlanner.PHOTO));
            final List<FeedPlanner.Post> posts = new ArrayList<>();
            posts.add(post("old", 2, 7 * DAY, FeedPlanner.VIDEO));
            posts.add(post("fresh", 1, HOUR, FeedPlanner.PHOTO));
            assertEquals("fresh", planner.pick(posts, NONE, NOW).key);
        }
    }

    @Test
    public void busyChannelDoesNotFillTheFeed() {
        for (int seed = 0; seed < 50; seed++) {
            final List<FeedPlanner.Post> posts = new ArrayList<>();
            for (int i = 0; i < 40; i++) posts.add(post("busy" + i, 1, i * 60, FeedPlanner.TEXT));
            for (int c = 2; c <= 6; c++) {
                for (int i = 0; i < 2; i++) posts.add(post(c + "_" + i, c, (c * 3 + i * 12) * HOUR, FeedPlanner.PHOTO));
            }
            final List<FeedPlanner.Post> order = plan(seed, posts, NONE);
            for (int i = 1; i < 10; i++) assertFalse("two in a row: " + keys(order), order.get(i).channel == order.get(i - 1).channel);
        }
    }

    @Test
    public void kindsTakeTurns() {
        int same = 0, blind = 0;
        for (int seed = 0; seed < 100; seed++) {
            final List<FeedPlanner.Post> posts = new ArrayList<>();
            for (int c = 1; c <= 20; c++) posts.add(post("p" + c, c, 5 * HOUR, c % 2 == 0 ? FeedPlanner.VIDEO : FeedPlanner.TEXT));
            final List<FeedPlanner.Post> order = plan(seed, posts, NONE);
            for (int i = 1; i < 12; i++) if (order.get(i).kind == order.get(i - 1).kind) same++;
            Collections.shuffle(posts, new Random(seed));
            for (int i = 1; i < 12; i++) if (posts.get(i).kind == posts.get(i - 1).kind) blind++;
        }
        assertTrue(same + " of one kind in a row, by chance alone " + blind, same < blind * 0.8);
    }

    @Test
    public void oneChannelIsShownInFull() {
        assertEquals(6, plan(1, channels(1, 6), NONE).size());
        assertEquals(0, plan(1, new ArrayList<>(), NONE).size());
    }

    @Test
    public void similarPostIsOfAnotherChannelAndRatherAnotherSeed() {
        final List<FeedPlanner.Post> posts = new ArrayList<>();
        posts.add(similar("near", 1, HOUR, 10));
        posts.add(similar("same seed", 2, HOUR, 20));
        posts.add(similar("other", 3, 5 * HOUR, 30));
        final HashSet<Long> near = new HashSet<>(Collections.singletonList(1L));
        for (int seed = 0; seed < 50; seed++) {
            final FeedPlanner planner = new FeedPlanner(new Random(seed));
            final FeedPlanner.Post post = planner.pickSimilar(posts, NONE, near, 20, new HashSet<>(), false, NOW);
            assertNotEquals("near", post.key);
        }
        near.add(3L);
        assertEquals("same seed", new FeedPlanner(new Random(1)).pickSimilar(posts, NONE, near, 20, new HashSet<>(), false, NOW).key);
        near.add(2L);
        assertNull(new FeedPlanner(new Random(1)).pickSimilar(posts, NONE, near, 20, new HashSet<>(), false, NOW));
        assertNull(new FeedPlanner(new Random(1)).pickSimilar(posts, new HashSet<>(keys(posts)), new HashSet<>(), 0, new HashSet<>(), false, NOW));
    }

    /** The not joined posts of a plan: contacts' channels 1 to {@code ofContacts}, similar ones from 101. */
    private static List<Long> notJoined(int seed, int ofContacts, int others) {
        final FeedPlanner planner = new FeedPlanner(new Random(seed));
        final HashSet<Long> contacts = new HashSet<>();
        for (long c = 1; c <= ofContacts; c++) contacts.add(c);
        final List<Long> order = new ArrayList<>();
        for (int n = 0; n < 60; n++) {
            final List<FeedPlanner.Post> free = new ArrayList<>();
            for (long c = 1; c <= ofContacts; c++) free.add(similar(c + "c" + n, c, (int) (c % 9) * HOUR, c));
            for (long c = 101; c <= 100 + others; c++) free.add(similar(c + "s" + n, c, (int) (c % 9) * HOUR, c % 3 + 1000));
            // Twelve pages hold about seven not joined posts.
            final HashSet<Long> near = new HashSet<>(order.subList(Math.max(0, n - 7), n));
            int count = 0;
            for (long channel : order.subList(Math.max(0, n - FeedContacts.WINDOW), n)) if (contacts.contains(channel)) count++;
            final FeedPlanner.Post post = planner.pickSimilar(free, NONE, near, 0, contacts, count >= FeedContacts.MOST_IN_WINDOW, NOW);
            assertTrue("no hole", post != null);
            order.add(post.channel);
        }
        return order;
    }

    @Test
    public void contactsChannelsAreLikedButDoNotCrowdOutTheRest() {
        int ofContacts = 0, all = 0;
        for (int seed = 0; seed < 100; seed++) {
            final List<Long> order = notJoined(seed, 10, 10);
            for (int i = 0; i + 6 <= order.size(); i++) {
                int count = 0;
                for (long channel : order.subList(i, i + 6)) if (channel < 100) count++;
                assertTrue("at most half: " + order, count <= FeedContacts.MOST_IN_WINDOW);
            }
            for (long channel : order) {
                if (channel < 100) ofContacts++;
                all++;
            }
        }
        System.out.println("CONTACTS of not joined, ten and ten channels: " + 100 * ofContacts / all + "%");
        assertTrue(ofContacts > all * 0.4);
        // Few of them: a part according to their number, and never twice near each other.
        for (int seed = 0; seed < 20; seed++) notJoined(seed, 1, 10);
        // Nothing but contacts' channels: they fill all the places.
        for (int seed = 0; seed < 20; seed++) assertEquals(60, notJoined(seed, 10, 0).size());
    }
}
