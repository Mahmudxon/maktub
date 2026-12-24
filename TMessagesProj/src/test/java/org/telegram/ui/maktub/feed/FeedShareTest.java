package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

public class FeedShareTest {

    private static final int F = FeedShare.FOLLOWED, S = FeedShare.SIMILAR, O = FeedShare.OTHER;

    private static int[] array(List<Integer> kinds) {
        final int[] array = new int[kinds.size()];
        for (int i = 0; i < array.length; i++) array[i] = kinds.get(i);
        return array;
    }

    /** Puts in up to {@code supply} similar posts, as the source does. */
    private static int weave(FeedShare share, List<Integer> kinds, int from, int supply) {
        int put = 0;
        while (put < supply) {
            final int at = share.place(array(kinds), from, true);
            if (at < 0) break;
            assertTrue(at >= from);
            kinds.add(at, S);
            put++;
        }
        return put;
    }

    /** {@code batches} of six followed posts, with all the similar ones they ask for. */
    private static List<Integer> feed(int seed, int batches) {
        final FeedShare share = new FeedShare(new Random(seed));
        final List<Integer> kinds = new ArrayList<>();
        for (int i = 0; i < batches; i++) {
            final int from = kinds.size();
            kinds.addAll(Collections.nCopies(6, F));
            weave(share, kinds, from, 1000);
        }
        return kinds;
    }

    private static int similar(List<Integer> kinds) {
        return Collections.frequency(kinds, S);
    }

    private static int longestRun(List<Integer> kinds) {
        int run = 0, longest = 0;
        for (int kind : kinds) {
            run = kind == S ? run + 1 : 0;
            longest = Math.max(longest, run);
        }
        return longest;
    }

    @Test
    public void sixtyPercentInTheWholeAndInAnyTen() {
        int all = 0, shown = 0, least = 10, most = 0;
        for (int seed = 0; seed < 200; seed++) {
            final List<Integer> kinds = feed(seed, 10);
            assertEquals("the first page is followed", F, (int) kinds.get(0));
            assertTrue(longestRun(kinds) <= FeedShare.MAX_SIMILAR_IN_A_ROW);
            final double share = similar(kinds) / (double) kinds.size();
            assertEquals(FeedShare.SIMILAR_SHARE, share, 0.02);
            for (int i = 0; i + 10 <= kinds.size(); i++) {
                final int count = similar(kinds.subList(i, i + 10));
                least = Math.min(least, count);
                most = Math.max(most, count);
            }
            all += kinds.size();
            shown += similar(kinds);
        }
        System.out.println("SHARE whole " + 100.0 * shown / all + "%, in ten " + least + ".." + most);
        assertTrue(least >= 5 && most <= 7);
    }

    /** The share with the channels' distance too: a reserve of 4 posts from each of so many channels, filled up as it is used. */
    private static double withDistance(int channels, int distance) {
        int all = 0, shown = 0;
        for (int seed = 0; seed < 40; seed++) {
            final FeedShare share = new FeedShare(new Random(seed));
            final FeedPlanner planner = new FeedPlanner(new Random(seed));
            final List<Integer> kinds = new ArrayList<>();
            final List<Long> at = new ArrayList<>();
            int number = 0;
            for (int batch = 0; batch < 8; batch++) {
                int from = kinds.size();
                for (int i = 0; i < 6; i++) {
                    kinds.add(F);
                    at.add(-1L);
                }
                while (true) {
                    final int place = share.place(array(kinds), from, true);
                    if (place < 0) break;
                    final List<FeedPlanner.Post> free = new ArrayList<>();
                    for (long c = 1; c <= channels; c++) free.add(new FeedPlanner.Post(c + "_" + number, c, 0, 0, c % 3 + 1));
                    final HashSet<Long> near = new HashSet<>(at.subList(Math.max(0, place - distance), Math.min(at.size(), place + distance)));
                    final FeedPlanner.Post post = planner.pickSimilar(free, new HashSet<>(), near, 0, new HashSet<>(), false, 3600);
                    if (post == null) {
                        from = place + 1;
                        continue;
                    }
                    kinds.add(place, S);
                    at.add(place, post.channel);
                    number++;
                }
            }
            all += kinds.size();
            shown += similar(kinds);
        }
        return shown / (double) all;
    }

    @Test
    public void channelsStandApartAndTheShareHolds() {
        for (int channels = 6; channels <= 12; channels += 2) {
            System.out.println("SHARE with " + channels + " channels " + 100 * withDistance(channels, 12) + "%");
        }
        assertEquals(FeedShare.SIMILAR_SHARE, withDistance(10, 12), 0.02);
    }

    @Test
    public void noBeatAndAnotherPatternEachTime() {
        final HashSet<List<Integer>> patterns = new HashSet<>();
        final HashSet<Integer> runs = new HashSet<>();
        for (int seed = 0; seed < 50; seed++) {
            final List<Integer> kinds = feed(seed, 5);
            patterns.add(kinds);
            int run = 0;
            for (int kind : kinds) {
                if (kind == F && run > 0) runs.add(run);
                run = kind == S ? run + 1 : 0;
            }
        }
        assertEquals(50, patterns.size());
        assertTrue("runs of one, two and three: " + runs, runs.contains(1) && runs.contains(2) && runs.contains(3));
    }

    @Test
    public void storiesAreNotCounted() {
        final FeedShare share = new FeedShare(new Random(3));
        final List<Integer> kinds = new ArrayList<>(Collections.nCopies(20, F));
        for (int i = 18; i > 0; i -= 4) kinds.add(i, O);
        weave(share, kinds, 0, 1000);
        final double posts = kinds.size() - Collections.frequency(kinds, O);
        assertEquals(FeedShare.SIMILAR_SHARE, similar(kinds) / posts, 0.05);
    }

    @Test
    public void shortSupplyIsMadeUpForGradually() {
        for (int seed = 0; seed < 100; seed++) {
            final FeedShare share = new FeedShare(new Random(seed));
            final List<Integer> kinds = new ArrayList<>(Collections.nCopies(20, F));
            // Nothing at hand for twenty posts, then plenty.
            assertEquals(0, weave(share, kinds, 0, 0));
            for (int i = 0; i < 8; i++) {
                final int from = kinds.size();
                kinds.addAll(Collections.nCopies(6, F));
                weave(share, kinds, from, 1000);
            }
            assertTrue(longestRun(kinds) <= FeedShare.MAX_SIMILAR_IN_A_ROW);
            final List<Integer> after = kinds.subList(20, 40);
            assertTrue("a little more than usual, " + similar(after), similar(after) >= 11 && similar(after) <= 15);
            final List<Integer> later = kinds.subList(kinds.size() - 40, kinds.size());
            assertEquals(FeedShare.SIMILAR_SHARE, similar(later) / 40.0, 0.06);
        }
    }

    @Test
    public void withoutSimilarPostsNothingChanges() {
        final List<Integer> kinds = new ArrayList<>(Collections.nCopies(12, F));
        assertEquals(0, weave(new FeedShare(new Random(1)), kinds, 0, 0));
        assertEquals(12, kinds.size());
        // Nor does a feed begin with one when there is nothing followed.
        assertEquals(-1, new FeedShare(new Random(1)).place(new int[0], 0, true));
        assertEquals(-1, new FeedShare(new Random(1)).place(new int[] {O}, 0, true));
    }

    @Test
    public void pagesTheUserHasGotToNeverMove() {
        final Random random = new Random(9);
        for (int seed = 0; seed < 300; seed++) {
            final FeedShare share = new FeedShare(new Random(seed));
            // Numbers from 0 are followed posts, below it similar ones.
            final List<Integer> pages = new ArrayList<>();
            int next = 0, similar = -1, reached = -1;
            boolean shown = false;
            for (int step = 0; step < 60; step++) {
                final List<Integer> before = new ArrayList<>(pages);
                if (pages.size() - reached < 7) for (int i = 0; i < 6; i++) pages.add(next++);
                for (int supply = random.nextInt(4); supply > 0; supply--) {
                    final int[] kinds = new int[pages.size()];
                    for (int i = 0; i < kinds.length; i++) kinds[i] = pages.get(i) < 0 ? S : F;
                    final int at = share.place(kinds, FeedShare.open(shown, reached), true);
                    if (at < 0) break;
                    pages.add(at, similar--);
                }
                if (shown) {
                    // The page on screen, the one the finger may be pulling in, and the one after it.
                    final int fixed = Math.min(before.size(), Math.max(0, reached) + 3);
                    assertEquals(before.subList(0, fixed), pages.subList(0, fixed));
                }
                shown = true;
                if (random.nextInt(3) > 0) reached = Math.min(pages.size() - 1, reached + 1);
            }
            assertNotEquals(-1, similar);
        }
    }

    @Test
    public void beforeTheFirstPageIsReachedTheScreenIsFixedToo() {
        assertEquals(0, FeedShare.open(false, -1));
        assertEquals(3, FeedShare.open(true, -1));
        assertEquals(8, FeedShare.open(true, 5));
    }
}
