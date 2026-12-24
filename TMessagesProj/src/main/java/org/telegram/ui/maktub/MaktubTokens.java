package org.telegram.ui.maktub;

import org.telegram.ui.ActionBar.Theme;

/**
 * Design tokens of Maktub, one value set per {@link MaktubSkin}, day and night.
 * Colors come from the design's Foundations files. Sizes are in dp, text sizes in sp-like dp
 * (pass them through AndroidUtilities.dp / setTextSize(COMPLEX_UNIT_DIP) as the rest of the app does).
 */
public final class MaktubTokens {

    private MaktubTokens() {}

    public static final int PRIMARY = 0;
    public static final int ON_PRIMARY = 1;
    public static final int FILL = 2;
    public static final int ON_FILL = 3;
    public static final int PAGE = 4;
    public static final int SHEET = 5;
    public static final int FIELD = 6;
    public static final int ON_SURFACE = 7;
    public static final int ON_SURFACE_VARIANT = 8;
    public static final int OUTLINE_VARIANT = 9;
    public static final int ERROR = 10;
    public static final int ON_ERROR = 11;
    public static final int PRIMARY_CONTAINER = 12;
    public static final int ON_PRIMARY_CONTAINER = 13;
    public static final int SECONDARY_CONTAINER = 14;
    public static final int ON_SECONDARY_CONTAINER = 15;
    public static final int TERTIARY = 16;
    public static final int ON_TERTIARY = 17;
    public static final int TERTIARY_CONTAINER = 18;
    public static final int ON_TERTIARY_CONTAINER = 19;
    public static final int NAV = 20;
    public static final int OK = 21;
    public static final int BUBBLE_IN = 22;
    public static final int ON_BUBBLE_IN = 23;
    public static final int BUBBLE_OUT = 24;
    public static final int ON_BUBBLE_OUT = 25;
    public static final int POP = 26;
    public static final int SEG = 27;
    public static final int THUMB = 28;
    public static final int TRACK = 29;
    public static final int RIM = 30;
    public static final int DANGER = 31;
    public static final int ON_DANGER = 32;
    public static final int SNACKBAR = 33;
    public static final int ON_SNACKBAR = 34;
    public static final int AV_BLUE = 35;
    public static final int ON_AV_BLUE = 36;
    public static final int AV_TEAL = 37;
    public static final int ON_AV_TEAL = 38;
    public static final int AV_GREEN = 39;
    public static final int ON_AV_GREEN = 40;
    public static final int AV_AMBER = 41;
    public static final int ON_AV_AMBER = 42;
    public static final int AV_ORANGE = 43;
    public static final int ON_AV_ORANGE = 44;
    public static final int AV_PINK = 45;
    public static final int ON_AV_PINK = 46;
    public static final int AV_VIOLET = 47;
    public static final int ON_AV_VIOLET = 48;
    public static final int CHAT_TOP = 49;
    public static final int CHAT_MIDDLE = 50;
    public static final int CHAT_BOTTOM = 51;
    public static final int COUNT = 52;

    /** Avatar tones in the order blue, teal, green, amber, orange, pink, violet. */
    public static final int AVATAR_TONES = 7;

    // Columns: default day, default night, One UI day, One UI night, HyperOS day, HyperOS night.
    private static final int[][] COLORS = {
        /* PRIMARY                  */ {0xFF0A62EE, 0xFF9CCAFF, 0xFF0A62EE, 0xFF7DB0FF, 0xFF0A62EE, 0xFF7DB0FF},
        /* ON_PRIMARY               */ {0xFFFFFFFF, 0xFF003256, 0xFFFFFFFF, 0xFF06255C, 0xFFFFFFFF, 0xFF06255C},
        /* FILL                     */ {0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE},
        /* ON_FILL                  */ {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF},
        /* PAGE                     */ {0xFFEDEEF2, 0xFF111417, 0xFFEFEFF2, 0xFF000000, 0xFFF7F7F7, 0xFF000000},
        /* SHEET                    */ {0xFFFFFFFF, 0xFF1D2023, 0xFFFFFFFF, 0xFF17171A, 0xFFFFFFFF, 0xFF212123},
        /* FIELD                    */ {0xFFE1E2E7, 0xFF323538, 0xFFECECF0, 0xFF2B2B30, 0xFFF0F0F2, 0xFF343437},
        /* ON_SURFACE               */ {0xFF191C1F, 0xFFE1E2E7, 0xFF121214, 0xFFFAFAFC, 0xFF000000, 0xFFF2F2F2},
        /* ON_SURFACE_VARIANT       */ {0xFF41474F, 0xFFC1C7D0, 0xFF5C5C63, 0xFFA9A9B0, 0xFF606066, 0xFFA6A6AB},
        /* OUTLINE_VARIANT          */ {0xFFC1C7D0, 0xFF41474F, 0xFFDEDEE3, 0xFF333338, 0xFFE4E4E7, 0xFF3A3A3E},
        /* ERROR                    */ {0xFFBA1A1A, 0xFFFFB4AB, 0xFFC9252D, 0xFFFF7A73, 0xFFD42A22, 0xFFFF7A73},
        /* ON_ERROR                 */ {0xFFFFFFFF, 0xFF690005, 0xFFFFFFFF, 0xFF4A0005, 0xFFFFFFFF, 0xFF4A0005},
        /* PRIMARY_CONTAINER        */ {0xFFD0E4FF, 0xFF00497A, 0xFFDFE9FF, 0xFF1B2F52, 0xFFE1EBFF, 0xFF1C3155},
        /* ON_PRIMARY_CONTAINER     */ {0xFF001D35, 0xFFD0E4FF, 0xFF0A3A8C, 0xFFD3E2FF, 0xFF0A3A8C, 0xFFD3E2FF},
        /* SECONDARY_CONTAINER      */ {0xFFD0E4FF, 0xFF34485F, 0xFFDCDCE1, 0xFF3E3E44, 0xFFE4E4E7, 0xFF434346},
        /* ON_SECONDARY_CONTAINER   */ {0xFF051D32, 0xFFD0E4FF, 0xFF121214, 0xFFFAFAFC, 0xFF000000, 0xFFF2F2F2},
        /* TERTIARY                 */ {0xFF0B57D0, 0xFF82B6FF, 0xFF0B57D0, 0xFF7DB0FF, 0xFF0B5CE0, 0xFF7DB0FF},
        /* ON_TERTIARY              */ {0xFFFFFFFF, 0xFF1D2023, 0xFFFFFFFF, 0xFF17171A, 0xFFFFFFFF, 0xFF212123},
        /* TERTIARY_CONTAINER       */ {0xFFA9CCFF, 0xFF1F4E8F, 0xFFDFE9FF, 0xFF1B2F52, 0xFFE1EBFF, 0xFF1C3155},
        /* ON_TERTIARY_CONTAINER    */ {0xFF001D35, 0xFFD0E4FF, 0xFF0A3A8C, 0xFFD3E2FF, 0xFF0A3A8C, 0xFFD3E2FF},
        /* NAV                      */ {0xFFEDEEF2, 0xFF323538, 0xFFFFFFFF, 0xFF2A2A2E, 0xBDFFFFFF, 0xBD323236},
        /* OK                       */ {0xFF006D3B, 0xFF7ADB9A, 0xFF0B7A3E, 0xFF7ADB9A, 0xFF0B7A3E, 0xFF7ADB9A},
        /* BUBBLE_IN                */ {0xFFEDEEF2, 0xFF323538, 0xFFFFFFFF, 0xFF26272C, 0xFFFFFFFF, 0xFF28282C},
        /* ON_BUBBLE_IN             */ {0xFF191C1F, 0xFFE1E2E7, 0xFF121214, 0xFFFAFAFC, 0xFF000000, 0xFFF2F2F2},
        /* BUBBLE_OUT               */ {0xFFD0E4FF, 0xFF00497A, 0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE, 0xFF0A62EE},
        /* ON_BUBBLE_OUT            */ {0xFF001D35, 0xFFD0E4FF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF},
        /* POP                      */ {0xFFFFFFFF, 0xFF1D2023, 0xFFFFFFFF, 0xFF25252A, 0xFFFFFFFF, 0xFF2B2B2E},
        /* SEG                      */ {0xFFFFFFFF, 0xFF1D2023, 0xFFE1E1E6, 0xFF1E1E22, 0xFFEAEAED, 0xFF2C2C30},
        /* THUMB                    */ {0xFF0A62EE, 0xFF0A62EE, 0xFFFFFFFF, 0xFF434349, 0xFFFFFFFF, 0xFF515157},
        /* TRACK                    */ {0xFFC1C7D0, 0xFF41474F, 0xFF8B8B92, 0xFF6F6F76, 0xFFD3D3D8, 0xFF4C4C51},
        /* RIM                      */ {0x00000000, 0x00000000, 0x00000000, 0x00000000, 0xF2FFFFFF, 0x21FFFFFF},
        /* DANGER                   */ {0xFFC62828, 0xFFC62828, 0xFFC62828, 0xFFC62828, 0xFFC62828, 0xFFC62828},
        /* ON_DANGER                */ {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF},
        /* SNACKBAR                 */ {0xFF2E3135, 0xFF2E3135, 0xFF36363B, 0xFF36363B, 0xFF3A3A3E, 0xFF3A3A3E},
        /* ON_SNACKBAR              */ {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF},
        /* AV_BLUE                  */ {0xFFCFE2FF, 0xFF1F4678, 0xFFCFE2FF, 0xFF1F4678, 0xFFCFE2FF, 0xFF1F4678},
        /* ON_AV_BLUE               */ {0xFF0B3A75, 0xFFD6E6FF, 0xFF0B3A75, 0xFFD6E6FF, 0xFF0B3A75, 0xFFD6E6FF},
        /* AV_TEAL                  */ {0xFFB5ECE4, 0xFF0B524C, 0xFFB5ECE4, 0xFF0B524C, 0xFFB5ECE4, 0xFF0B524C},
        /* ON_AV_TEAL               */ {0xFF004D47, 0xFFB5ECE4, 0xFF004D47, 0xFFB5ECE4, 0xFF004D47, 0xFFB5ECE4},
        /* AV_GREEN                 */ {0xFFCDEFBF, 0xFF2B5320, 0xFFCDEFBF, 0xFF2B5320, 0xFFCDEFBF, 0xFF2B5320},
        /* ON_AV_GREEN              */ {0xFF1D4F12, 0xFFCDEFBF, 0xFF1D4F12, 0xFFCDEFBF, 0xFF1D4F12, 0xFFCDEFBF},
        /* AV_AMBER                 */ {0xFFFFE08F, 0xFF5C4600, 0xFFFFE08F, 0xFF5C4600, 0xFFFFE08F, 0xFF5C4600},
        /* ON_AV_AMBER              */ {0xFF574100, 0xFFFFE5A3, 0xFF574100, 0xFFFFE5A3, 0xFF574100, 0xFFFFE5A3},
        /* AV_ORANGE                */ {0xFFFFD9C2, 0xFF74391A, 0xFFFFD9C2, 0xFF74391A, 0xFFFFD9C2, 0xFF74391A},
        /* ON_AV_ORANGE             */ {0xFF743200, 0xFFFFDDCB, 0xFF743200, 0xFFFFDDCB, 0xFF743200, 0xFFFFDDCB},
        /* AV_PINK                  */ {0xFFFFD3E4, 0xFF742E51, 0xFFFFD3E4, 0xFF742E51, 0xFFFFD3E4, 0xFF742E51},
        /* ON_AV_PINK               */ {0xFF7F1B4F, 0xFFFFD9E7, 0xFF7F1B4F, 0xFFFFD9E7, 0xFF7F1B4F, 0xFFFFD9E7},
        /* AV_VIOLET                */ {0xFFE4DAFF, 0xFF4A3F82, 0xFFE4DAFF, 0xFF4A3F82, 0xFFE4DAFF, 0xFF4A3F82},
        /* ON_AV_VIOLET             */ {0xFF48358F, 0xFFE8DFFF, 0xFF48358F, 0xFFE8DFFF, 0xFF48358F, 0xFFE8DFFF},
        /* CHAT_TOP                 */ {0xFFFFFFFF, 0xFF1D2023, 0xFFDDE9E7, 0xFF0C1416, 0xFFE0E8FF, 0xFF131A30},
        /* CHAT_MIDDLE              */ {0xFFFFFFFF, 0xFF1D2023, 0xFFD9E4F2, 0xFF0D131D, 0xFFF2EFFB, 0xFF0B0A10},
        /* CHAT_BOTTOM              */ {0xFFFFFFFF, 0xFF1D2023, 0xFFD4DBEF, 0xFF10121F, 0xFFE6F0FB, 0xFF0C1626},
    };

    public static int color(int token, boolean dark) {
        return color(MaktubSkin.current(), token, dark);
    }

    public static int color(MaktubSkin skin, int token, boolean dark) {
        return COLORS[token][skin.ordinal() * 2 + (dark ? 1 : 0)];
    }

    /** Same as {@link #color(int, boolean)} for the theme that is active now. */
    public static int color(int token) {
        return color(token, Theme.isCurrentThemeDark());
    }

    public static int avatarBackground(int tone, boolean dark) {
        return color(AV_BLUE + Math.floorMod(tone, AVATAR_TONES) * 2, dark);
    }

    public static int avatarText(int tone, boolean dark) {
        return color(ON_AV_BLUE + Math.floorMod(tone, AVATAR_TONES) * 2, dark);
    }

    private static int pick(int def, int oneui, int hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }

    // Radii, dp

    /** Card or group of rows. */
    public static int radiusCard() { return pick(24, 28, 20); }
    /** Bottom sheet, top corners. */
    public static int radiusSheet() { return pick(28, 32, 28); }
    /** Popup menu. */
    public static int radiusMenu() { return pick(20, 28, 20); }
    public static int radiusDialog() { return pick(28, 32, 32); }
    public static int radiusBubble() { return pick(18, 22, 20); }
    /** The small corner of a bubble next to its neighbour; One UI bubbles have no tail corner. */
    public static int radiusBubbleSmall() { return pick(6, 22, 6); }
    /** Multi-line or titled input field. */
    public static int radiusField() { return pick(18, 18, 16); }
    public static int radiusTile() { return pick(18, 26, 20); }
    public static int radiusImage() { return 16; }
    /** Full-width button; the default and One UI skins use a full pill. */
    public static int radiusButton() { return pick(28, 28, 16); }
    /** Sliding segment track, and the thumb inside it. */
    public static int radiusSegment() { return pick(26, 24, 15); }
    public static int radiusSegmentThumb() { return pick(22, 20, 11); }

    // Text sizes, dp

    public static int textLargeTitle() { return pick(26, 32, 32); }
    public static int textTitle() { return pick(22, 21, 18); }
    public static int textDialogTitle() { return pick(20, 20, 18); }
    public static int textRowTitle() { return pick(16, 17, 17); }
    public static int textMessage() { return pick(15, 16, 16); }
    public static int textButton() { return pick(15, 16, 16); }
    /** Row value, last message in the chat list. */
    public static int textBody() { return pick(14, 15, 15); }
    public static int textSectionHeader() { return pick(14, 14, 13); }
    public static int textCaption() { return 13; }
    public static int textTime() { return pick(12, 13, 13); }
    public static int textBubbleTime() { return pick(11, 12, 11); }

    // Spacing, dp

    /** Screen edge to card. */
    public static int pageMargin() { return pick(16, 12, 12); }
    /** Padding inside a card. */
    public static int cardPadding() { return pick(16, 20, 16); }
    /** Between two cards. */
    public static int cardGap() { return pick(16, 16, 12); }
    public static int rowHeight() { return pick(64, 60, 56); }
    /** Gap between rows of one group: the default skin splits rows by 2 dp, the others do not. */
    public static int rowGap() { return pick(2, 0, 0); }
    /** One UI draws a hairline between the rows of a card. */
    public static boolean rowDividers() { return MaktubSkin.current() == MaktubSkin.ONEUI; }
}
