package org.telegram.ui.maktub.chat;

/**
 * When the buttons of the input bar make room for the text: while the keyboard or the emoji panel is open. One UI and
 * HyperOS then put an arrow in place of the attach button, which brings everything back; the default skin only hides
 * the extra buttons on the right.
 */
public final class MaktubInputFold {

    /** Between the keyboard and the emoji panel neither is open for a moment: the buttons stay where they are, ms. */
    static final long PAUSE = 100;
    /** The same when the keyboard was asked for and has not come yet: the panel's empty space waits for it as long. */
    public static final long PAUSE_KEYBOARD = 1000;

    /** Centre of the arrow and the start of the text after it, dp from the left end of the pill. */
    public static final int ARROW_CENTER = 18, TEXT_LEFT = 36;
    public static final String ICON_ARROW = "M8.8 5.5l6.5 6.5l-6.5 6.5";

    private boolean folded;
    private boolean expanded;
    private long closedAt = -1;

    public boolean isFolded() {
        return folded;
    }

    /** The arrow was pressed: everything is shown until the keyboard closes or the message is sent. */
    public void expand() {
        expanded = true;
        folded = false;
    }

    /** A message was sent: call {@link #update} after it. */
    public void onSent() {
        expanded = false;
    }

    /** The chat is left: it is always unfolded when seen again, until its keyboard opens. */
    public long reset() {
        folded = expanded = false;
        closedAt = -1;
        return 0;
    }

    /**
     * At rest nothing is ever folded, whatever is in the field.
     *
     * @param open             the keyboard of this field or a panel takes the bottom of the screen (not a hardware or a
     *                         floating keyboard)
     * @param keyboardExpected the keyboard was asked for and is not there yet
     * @param botPanel         the panel is the bot's keyboard: the button that switches it is one of those hidden
     * @param screenReader     nothing is hidden from TalkBack
     * @param now              any clock, ms
     * @return ms after which to ask again, 0 if there is nothing to wait for
     */
    public long update(boolean open, boolean keyboardExpected, boolean botPanel, boolean screenReader, long now) {
        if (open) {
            closedAt = -1;
            folded = !botPanel && !expanded && !screenReader;
            return 0;
        }
        if (!folded && !expanded) {
            closedAt = -1;
            return 0;
        }
        if (closedAt < 0) {
            closedAt = now;
        }
        final long left = closedAt + (keyboardExpected ? PAUSE_KEYBOARD : PAUSE) - now;
        if (left > 0) {
            return Math.min(left, PAUSE);
        }
        closedAt = -1;
        folded = expanded = false;
        return 0;
    }
}
