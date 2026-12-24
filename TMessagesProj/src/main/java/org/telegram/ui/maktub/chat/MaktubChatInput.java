package org.telegram.ui.maktub.chat;

import org.telegram.ui.maktub.MaktubSkin;

/**
 * Sizes of the message input bar, dp. The default skin has a pill and a round send button next to it, One UI also has
 * a separate round attach button on the left, HyperOS keeps everything in one pill.
 */
public final class MaktubChatInput {

    private MaktubChatInput() {}

    public static final String ICON_PLUS = "M12 5v14M5 12h14";

    private static int pick(int normal, int oneUi, int hyperOs) {
        return MaktubSkin.isOneUi() ? oneUi : MaktubSkin.isHyperOs() ? hyperOs : normal;
    }

    public static int height() { return pick(56, 52, 56); }

    /** What a row of 44 dp buttons needs above and below to stay in the middle of the bar. */
    public static int inset() { return (height() - 44) / 2; }

    public static int side() { return 12; }

    public static int circle() { return pick(56, 52, 44); }
    public static int circleMargin() { return pick(0, 0, 6); }

    /** Width that the send button takes from the pill, with the gap before it. */
    public static int sendSpace() { return pick(64, 60, 56); }

    /** Width of the pieces outside of the pill. */
    public static int outsideRight() { return pick(64, 60, 0); }
    public static int outsideLeft() { return pick(0, 60, 0); }

    public static int attachLeft() { return pick(4, 4, 6); }

    /** Where the text starts in the text row (which begins at the pill in One UI, after the attach button). */
    public static int textLeft() { return pick(50, 18, 52); }

    public static int textSize() { return pick(16, 17, 16); }
    public static int textPaddingTop() { return inset() + 11; }
    public static int textPaddingBottom() { return inset() + pick(12, 11, 12); }

    /** Right and bottom offsets of the record circle's centre in its view, whose layout is shifted by 3 and 7 dp. */
    public static float recordRight() { return side() + circleMargin() + circle() / 2f - 3; }
    public static float recordBottom() { return 9 + circleMargin() + circle() / 2f - 7; }
}
