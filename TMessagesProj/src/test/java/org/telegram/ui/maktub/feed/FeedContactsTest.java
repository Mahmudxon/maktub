package org.telegram.ui.maktub.feed;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class FeedContactsTest {

    private static final int NOW = 1_790_000_000, DAY = FeedContacts.DAY;

    private static FeedContacts.Contact contact(long id, double rating, int active) {
        return new FeedContacts.Contact(id, rating, active);
    }

    @Test
    public void theMostWrittenToFirstThenTheMostRecent() {
        final FeedContacts contacts = new FeedContacts();
        final List<FeedContacts.Contact> all = Arrays.asList(contact(1, 0, 10), contact(2, 0, 90), contact(3, 0.5, 0), contact(4, 2, 5), contact(5, 0, 50));
        final List<Long> order = new ArrayList<>();
        for (FeedContacts.Contact next; (next = contacts.next(all, NOW)) != null; ) {
            order.add(next.id);
            contacts.answered(next.id, 0, NOW);
        }
        assertEquals(Arrays.asList(4L, 3L, 2L, 5L, 1L), order);
    }

    @Test
    public void anAnswerIsGoodForDaysAlsoWhenThereIsNoChannel() {
        final FeedContacts contacts = new FeedContacts();
        final List<FeedContacts.Contact> all = Arrays.asList(contact(1, 9, 0), contact(2, 1, 0));
        contacts.answered(1, 77, NOW);
        contacts.answered(2, 0, NOW);
        assertNull(contacts.next(all, NOW));
        assertNull(contacts.next(all, NOW + FeedContacts.RECHECK_CHANNEL - 1));
        assertEquals(1, contacts.next(all, NOW + FeedContacts.RECHECK_CHANNEL).id);
        contacts.answered(1, 77, NOW + FeedContacts.RECHECK_NONE);
        assertEquals(2, contacts.next(all, NOW + FeedContacts.RECHECK_NONE).id);
        // Somebody never asked about comes before old answers, however close the others are.
        final List<FeedContacts.Contact> more = new ArrayList<>(all);
        more.add(contact(3, 0, 0));
        assertEquals(3, contacts.next(more, NOW + 90 * DAY).id);
    }

    @Test
    public void whatTelegramHasStoredNeedsNoQuestion() {
        final FeedContacts contacts = new FeedContacts();
        final List<FeedContacts.Contact> all = Arrays.asList(contact(1, 0, 0));
        assertTrue(contacts.stored(1, 5, NOW));
        assertNull(contacts.next(all, NOW));
        // The same thing read at every start does not make it fresh for ever.
        assertFalse(contacts.stored(1, 5, NOW + FeedContacts.RECHECK_CHANNEL));
        assertEquals(1, contacts.next(all, NOW + FeedContacts.RECHECK_CHANNEL).id);
        assertTrue(contacts.stored(1, 6, NOW + 1));
        assertEquals(6, contacts.channelOf(1));
    }

    @Test
    public void aLargeListIsNeverAskedAboutAtOnce() {
        final FeedContacts contacts = new FeedContacts();
        final List<FeedContacts.Contact> all = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) all.add(contact(i, 0, i));
        int asked = 0;
        // Twenty visits a day, a minute and more apart.
        for (int day = 0; day < 10; day++) {
            int today = 0;
            for (int visit = 0; visit < 20; visit++) {
                contacts.visit();
                int inVisit = 0;
                final int now = NOW + day * DAY + visit * 600;
                while (contacts.mayAsk(now)) {
                    final FeedContacts.Contact next = contacts.next(all, now);
                    contacts.asked();
                    contacts.answered(next.id, 0, now);
                    inVisit++;
                }
                assertTrue(inVisit <= FeedContacts.PER_VISIT);
                today += inVisit;
            }
            assertEquals(FeedContacts.PER_DAY, today);
            asked += today;
        }
        assertEquals(400, asked);
        assertEquals("nobody twice", 400, contacts.known.size());
    }

    @Test
    public void aRefusalStopsEverythingForADayOrLonger() {
        final FeedContacts contacts = new FeedContacts();
        assertTrue(contacts.mayAsk(NOW));
        contacts.refused(30, NOW);
        contacts.visit();
        assertFalse(contacts.mayAsk(NOW + 31));
        assertFalse(contacts.mayAsk(NOW + DAY - 1));
        assertTrue(contacts.mayAsk(NOW + DAY));
        contacts.refused(3 * DAY, NOW);
        contacts.visit();
        assertFalse(contacts.mayAsk(NOW + 3 * DAY - 1));
        assertTrue(contacts.mayAsk(NOW + 3 * DAY));
        // No answer at all: only till the next visit.
        contacts.stopVisit();
        assertFalse(contacts.mayAsk(NOW + 4 * DAY));
        contacts.visit();
        assertTrue(contacts.mayAsk(NOW + 4 * DAY));
    }

    @Test
    public void questionsAreSpacedOut() {
        final Random random = new Random(1);
        for (int i = 0; i < 1000; i++) {
            final long gap = FeedContacts.gap(random);
            assertTrue(gap >= 5000 && gap <= 10000);
        }
    }

    @Test
    public void aChannelOfTwoContactsIsTheClosersOne() {
        final FeedContacts contacts = new FeedContacts();
        contacts.stored(1, 7, NOW);
        contacts.stored(2, 7, NOW);
        contacts.stored(3, 0, NOW);
        contacts.stored(4, 8, NOW);
        final List<FeedContacts.Contact> all = Arrays.asList(contact(1, 0, 5), contact(2, 1, 0), contact(3, 5, 0));
        assertEquals(Long.valueOf(2), contacts.owners(all).get(7L));
        assertEquals("4 is not a contact any more", 1, contacts.owners(all).size());
    }

    @Test
    public void lastSeenRoughlyIsStillAnOrder() {
        final int recently = FeedContacts.active(-100, 0, NOW), week = FeedContacts.active(-101, 0, NOW), month = FeedContacts.active(-102, 0, NOW);
        assertTrue(recently > week && week > month && month > FeedContacts.active(0, 0, NOW));
        assertEquals("online: the time is in the future", NOW, FeedContacts.active(NOW + 300, 0, NOW));
        assertEquals(NOW - 5, FeedContacts.active(-102, NOW - 5, NOW));
    }

    @Test
    public void allOfItSurvivesARestart() {
        final FeedContacts contacts = new FeedContacts();
        contacts.mayAsk(NOW);
        contacts.asked();
        contacts.refused(0, NOW);
        for (int i = 0; i < 3000; i++) contacts.answered(5_000_000_000L + i, i % 3 == 0 ? 2_000_000_000L + i : 0, NOW - i);
        final FeedContacts read = FeedCache.readContacts(FeedCache.bytes(contacts));
        assertEquals(3000, read.known.size());
        assertEquals(2_000_000_003L, read.channelOf(5_000_000_003L));
        assertEquals(NOW - 4, read.known.get(5_000_000_004L).time);
        assertEquals(1, read.askedToday);
        assertEquals(NOW, read.dayStart);
        assertEquals(NOW + DAY, read.notBefore);
    }
}
