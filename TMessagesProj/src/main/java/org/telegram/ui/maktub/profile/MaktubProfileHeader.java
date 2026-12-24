package org.telegram.ui.maktub.profile;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Typeface;

import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The measures of the profile's header at rest, by skin. {@code ProfileActivity} still moves everything itself: collapsed
 * and with the photo expanded it is as it was, these are only the values the movement starts from.
 */
public final class MaktubProfileHeader {

    /** The name is laid out in this size and scaled, the title of a simple header is the same view at scale 1. */
    private static final float NAME_BASE_SIZE = 17.5f;

    private static final int ACTION_TOP = 8;
    private static final int ACTION_HEIGHT = 76;
    private static final int ACTION_BOTTOM = 12;

    private MaktubProfileHeader() {
    }

    private static float pick(float standard, float oneUi, float hyperOs) {
        return MaktubSkin.isOneUi() ? oneUi : MaktubSkin.isHyperOs() ? hyperOs : standard;
    }

    /** From the bottom of the action bar to the top of the actions. */
    public static int headerHeight(boolean hasActions) {
        return dp(pick(174, 192, 178) + (hasActions ? 0 : 16));
    }

    /** The row of the action tiles with the space around it. */
    public static int actionsHeight() {
        return dp(ACTION_TOP + ACTION_HEIGHT + ACTION_BOTTOM);
    }

    public static float actionsTop() {
        return dpf2(ACTION_TOP);
    }

    public static float actionsBottom() {
        return dpf2(ACTION_BOTTOM);
    }

    public static float actionGap() {
        return dpf2(pick(10, 8, 8));
    }

    /** Between the icon and the label of a tile. */
    public static float actionIconGap() {
        return dpf2(pick(8, 6, 6));
    }

    /** The avatar in the units of the profile: 100 is its view's size in dp. */
    public static float avatarSize() {
        return pick(104, 104, 96);
    }

    /** How much lower than 21dp above the action bar's bottom the avatar is at rest. */
    public static float avatarShift() {
        return dpf2(pick(13, 25, 21));
    }

    public static float nameScale() {
        return pick(26, 28, 26) / NAME_BASE_SIZE;
    }

    /** The offset of the name under the avatar, added as the header opens. */
    public static float nameShift() {
        return dpf2(pick(.6f, 2.7f, 3.5f));
    }

    public static float statusShift() {
        return dpf2(pick(15.8f, 21.2f, 19.8f));
    }

    public static int statusTextSize() {
        return dp(pick(14, 15, 14));
    }

    public static Typeface nameTypeface() {
        return MaktubFonts.weight((int) pick(600, 700, 500));
    }

    public static Typeface statusTypeface(boolean online) {
        return MaktubFonts.weight(online ? (int) pick(600, 600, 400) : 400);
    }

    public static Typeface actionTypeface() {
        return MaktubFonts.weight((int) pick(600, 600, 500));
    }

    /** The tiles are a tonal fill in the default skin and cards in the other two. */
    public static int actionColor(boolean dark) {
        return MaktubTokens.color(isCardTile() ? MaktubTokens.SHEET : MaktubTokens.PRIMARY_CONTAINER, dark);
    }

    public static int actionTextColor(boolean dark) {
        return MaktubTokens.color(isCardTile() ? MaktubTokens.ON_SURFACE : MaktubTokens.ON_PRIMARY_CONTAINER, dark);
    }

    /** Under the back button and the menu: nothing in the default skin. */
    public static int headerButtonColor(boolean dark) {
        return isCardTile() ? MaktubTokens.color(MaktubTokens.NAV, dark) : 0;
    }

    private static boolean isCardTile() {
        return MaktubSkin.isOneUi() || MaktubSkin.isHyperOs();
    }
}
