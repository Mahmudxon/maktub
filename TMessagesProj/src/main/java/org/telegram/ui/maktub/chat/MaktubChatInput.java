package org.telegram.ui.maktub.chat;

import org.telegram.ui.maktub.MaktubSkin;

/**
 * Sizes of the message input bar, dp. The default skin has a pill and a round send button next to it, One UI also has
 * a separate round attach button on the left, HyperOS keeps everything in one pill.
 */
public final class MaktubChatInput {

    private MaktubChatInput() {}

    private static final String ICON_PLUS = "M12 5v14M5 12h14";
    private static final String ICON_PLUS_CIRCLE = "M2.9 12a9.1 9.1 0 1 0 18.2 0a9.1 9.1 0 1 0 -18.2 0M12 8v8M8 12h8";

    private static int pick(int normal, int oneUi, int hyperOs) {
        return MaktubSkin.isOneUi() ? oneUi : MaktubSkin.isHyperOs() ? hyperOs : normal;
    }

    public static int height() { return pick(48, 44, 56); }

    /** What a row of 44 dp buttons needs above and below to stay in the middle of the bar. */
    public static int inset() { return (height() - 44) / 2; }

    public static int side() { return pick(8, 8, 12); }

    /** The attach icon; the default skin follows Google Messages, where every icon of the bar is 20 dp wide. */
    public static String iconPlus() { return MaktubSkin.isOneUi() || MaktubSkin.isHyperOs() ? ICON_PLUS : ICON_PLUS_CIRCLE; }

    /** Box of the smiley, whose drawing takes 4/5 of it. */
    public static int emojiSize() { return pick(25, 29, 29); }

    public static int circle() { return pick(48, 44, 44); }
    public static int circleMargin() { return pick(0, 0, 6); }

    /** Width that the send button takes from the pill, with the gap before it. */
    public static int sendSpace() { return pick(56, 50, 56); }

    /** Width of the pieces outside of the pill. */
    public static int outsideRight() { return pick(56, 50, 0); }
    public static int outsideLeft() { return pick(0, 50, 0); }

    public static int attachLeft() { return pick(2, 0, 6); }

    /** Where the text starts in the text row (which begins at the pill in One UI, after the attach button). */
    public static int textLeft() { return pick(49, 16, 52); }

    public static int textSize() { return 16; }
    public static int textPaddingTop() { return inset() + pick(12, 12, 11); }
    public static int textPaddingBottom() { return inset() + pick(11, 12, 12); }
    /** The hint is centred in the field without its paddings: moves it to the line of the typed text. */
    public static int hintShift() { return pick(1, 0, 0); }

    /** Right and bottom offsets of the record circle's centre in its view, whose layout is shifted by 3 and 7 dp. */
    public static float recordRight() { return side() + circleMargin() + circle() / 2f - 3; }
    public static float recordBottom() { return 9 + circleMargin() + circle() / 2f - 7; }
}
