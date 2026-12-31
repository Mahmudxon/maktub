package org.telegram.ui.maktub.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MaktubInputFoldTest {

    private final MaktubInputFold fold = new MaktubInputFold();
    private long now = 1000;

    private long open() {
        return fold.update(true, false, false, false, now);
    }

    private long closed(boolean keyboardExpected) {
        return fold.update(false, keyboardExpected, false, false, now);
    }

    @Test
    public void foldsAtOnceAndUnfoldsAfterThePause() {
        assertEquals(0, closed(false));
        assertFalse(fold.isFolded());
        assertEquals(0, open());
        assertTrue(fold.isFolded());
        assertEquals(MaktubInputFold.PAUSE, closed(false));
        assertTrue(fold.isFolded());
        now += MaktubInputFold.PAUSE;
        assertEquals(0, closed(false));
        assertFalse(fold.isFolded());
    }

    @Test
    public void staysFoldedBetweenEmojiPanelAndKeyboard() {
        open();
        for (int i = 0; i < 5; i++) { // the panel is gone, the keyboard is on its way
            assertTrue(closed(true) > 0);
            assertTrue(fold.isFolded());
            now += MaktubInputFold.PAUSE;
        }
        open();
        assertTrue(fold.isFolded());
        closed(false); // the pause starts anew
        assertTrue(fold.isFolded());
    }

    @Test
    public void unfoldsWhenTheExpectedKeyboardTakesNoRoom() { // a floating keyboard
        open();
        long wait;
        final long start = now;
        while ((wait = closed(true)) > 0) now += wait;
        assertFalse(fold.isFolded());
        assertEquals(MaktubInputFold.PAUSE_KEYBOARD, now - start);
    }

    @Test
    public void anExpectedKeyboardAloneFoldsNothing() {
        assertEquals(0, closed(true));
        assertFalse(fold.isFolded());
    }

    @Test
    public void arrowShowsEverythingUntilTheKeyboardCloses() {
        open();
        fold.expand();
        assertFalse(fold.isFolded());
        open();
        assertFalse(fold.isFolded());
        closed(true); // to the emoji panel and back
        now += MaktubInputFold.PAUSE;
        open();
        assertFalse(fold.isFolded());
        closed(false);
        now += MaktubInputFold.PAUSE;
        assertEquals(0, closed(false));
        open();
        assertTrue(fold.isFolded());
    }

    @Test
    public void sendingFoldsAgain() {
        open();
        fold.expand();
        fold.onSent();
        open();
        assertTrue(fold.isFolded());
    }

    @Test
    public void nothingIsHiddenFromAScreenReaderOrOverTheBotKeyboard() {
        fold.update(true, false, false, true, now);
        assertFalse(fold.isFolded());
        fold.update(true, false, true, false, now);
        assertFalse(fold.isFolded());
        open();
        assertTrue(fold.isFolded());
        fold.update(true, false, true, false, now);
        assertFalse(fold.isFolded());
    }

    /** The user's rule: the attach button at rest, the arrow only over an open keyboard or the emoji panel. */
    @Test
    public void atRestNothingIsFolded() {
        final boolean[] both = {false, true};
        for (boolean opened : both) for (boolean expanded : both) for (boolean sent : both) for (boolean expected : both) for (boolean bot : both) {
            final MaktubInputFold f = new MaktubInputFold();
            if (opened) f.update(true, false, false, false, now);
            if (expanded) f.expand();
            if (sent) f.onSent();
            long wait, start = now;
            while ((wait = f.update(false, expected, bot, false, now)) > 0) now += wait;
            assertFalse(f.isFolded());
            assertTrue(now - start <= (expected ? MaktubInputFold.PAUSE_KEYBOARD : MaktubInputFold.PAUSE));
            f.update(false, true, bot, false, now += 5000); // and it stays so
            assertFalse(f.isFolded());
        }
    }

    @Test
    public void aNewChatNeverStartsFolded() {
        assertFalse(new MaktubInputFold().isFolded());
        assertEquals(0, new MaktubInputFold().update(false, true, false, false, now));
        assertFalse(fold.isFolded());
    }

    @Test
    public void leavingTheChatUnfoldsAtOnce() { // the app switcher, another screen
        open();
        assertEquals(0, fold.reset());
        assertFalse(fold.isFolded());
        assertEquals(0, closed(false));
        assertFalse(fold.isFolded());
        open();
        assertTrue(fold.isFolded());
    }
}
