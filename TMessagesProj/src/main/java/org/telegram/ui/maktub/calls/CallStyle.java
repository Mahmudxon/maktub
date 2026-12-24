package org.telegram.ui.maktub.calls;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubSkin;

/** Colours, sizes and icons of the call screen. {@code video}: the controls lie over a camera picture. */
public final class CallStyle {

    static final String ICON_SPEAKER = "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4.5 4.5 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11";
    static final String ICON_BLUETOOTH = "M7 7.5l10 9 -5 4.500v-18l5 4.500 -10 9";
    static final String ICON_VIDEO = "M4.5 6.5h8A2.5 2.5 0 0 1 15 9v6a2.5 2.5 0 0 1 -2.5 2.5h-8A2.5 2.5 0 0 1 2 15V9a2.5 2.5 0 0 1 2.5 -2.5zM15 11l6 -3.2v8.4L15 13";
    static final String ICON_FLIP = "M4.3 10.5A8 8 0 0 1 18.5 7.3M19 3.5v4.2h-4.2M19.7 13.5A8 8 0 0 1 5.5 16.7M5 20.5v-4.2h4.2M12 14.6a2.6 2.6 0 1 0 0 -5.2 2.6 2.6 0 0 0 0 5.2z";
    static final String ICON_MIC = "M12 14a3 3 0 0 0 3 -3V6a3 3 0 0 0 -6 0v5a3 3 0 0 0 3 3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3";
    static final String ICON_MIC_OFF = "M9 9V6a3 3 0 0 1 6 0v5M5.5 11.5a6.5 6.5 0 0 0 11 4.7M12 18v3M4 4l16 16";
    static final String ICON_ADD = "M6.200 8.500a3.500 3.500 0 1 0 7 0a3.500 3.500 0 1 0 -7 0zM3 19.500c0 -3.200 3 -5.200 6.700 -5.200s6.700 2 6.700 5.200M18.500 7.500v6M15.500 10.500h6";
    static final String ICON_MINIMIZE = "M5.5 9l6.5 6.5L18.5 9";
    static final String ICON_END = "M4.51 15.48l2 -1.59c.48 -.38 .76 -.96 .76 -1.57v-2.6c3.02 -.98 6.29 -.99 9.32 0v2.61c0 .61 .28 1.19 .76 1.57l1.99 1.58c.8 .63 1.94 .57 2.66 -.15l1.22 -1.22c.8 -.8 .8 -2.13 -.05 -2.88 -6.41 -5.66 -16.07 -5.66 -22.48 0 -.85 .75 -.85 2.08 -.05 2.88l1.22 1.22c.71 .72 1.85 .78 2.65 .15z";
    static final String ICON_ANSWER = "M19.23 15.26l-2.54 -.29c-.61 -.07 -1.21 .14 -1.64 .57l-1.84 1.84c-2.83 -1.44 -5.15 -3.75 -6.59 -6.59l1.85 -1.85c.43 -.43 .64 -1.03 .57 -1.64l-.29 -2.52c-.12 -1.01 -.97 -1.77 -1.99 -1.77H5.03c-1.13 0 -2.07 .94 -2 2.07 .53 8.54 7.36 15.36 15.89 15.89 1.13 .07 2.07 -.87 2.07 -2v-1.73c.01 -1.01 -.75 -1.86 -1.76 -1.98z";
    static final String ICON_ANSWER_VIDEO = "M5 6h7.500A2.500 2.500 0 0 1 15 8.500v7a2.500 2.500 0 0 1 -2.500 2.500H5a2.500 2.500 0 0 1 -2.500 -2.500v-7A2.500 2.500 0 0 1 5 6zM16.500 11.200l4 -2.700c.500 -.300 1 0 1 .500v6c0 .500 -.500 .800 -1 .500l-4 -2.700z";
    static final String ICON_CLOSE = "M6 6l12 12M18 6L6 18";

    private CallStyle() {
    }

    /** One UI and HyperOS: two rows of buttons above a separate end button; the default skin has one row. */
    public static boolean isGrid() {
        return MaktubSkin.current() != MaktubSkin.DEFAULT;
    }

    public static boolean dark() {
        return Theme.isCurrentThemeDark();
    }

    private static int pick(int day, int night, int oneuiDay, int oneuiNight, int hyperDay, int hyperNight) {
        final boolean dark = dark();
        switch (MaktubSkin.current()) {
            case ONEUI: return dark ? oneuiNight : oneuiDay;
            case HYPEROS: return dark ? hyperNight : hyperDay;
            default: return dark ? night : day;
        }
    }

    public static int page() {
        return pick(0xFFEDEEF2, 0xFF00234E, 0xFFEADDF1, 0xFF241A31, 0xFFEBE3FA, 0xFF10101E);
    }

    /** Lies over the user's own camera while the call has not started; default skin. */
    public static int veil() {
        return dark() ? 0xB300234E : 0xB3EDEEF2;
    }

    public static int on(boolean video) {
        if (video && isGrid()) {
            return 0xFFFFFFFF;
        }
        return pick(0xFF191C1F, 0xFFFFFFFF, 0xFF121214, 0xFFFAFAFC, 0xFF000000, 0xFFF2F2F2);
    }

    public static int dim(boolean video) {
        if (video && isGrid()) {
            return 0xFFE6EAF0;
        }
        return pick(0xFF41474F, 0xFFBBD4F3, 0xFF4C4A55, 0xFFCFCAD8, 0xFF4C4A5A, 0xFFCFCAD8);
    }

    /** Buttons and pills. */
    public static int tile(boolean video) {
        if (video && isGrid()) {
            return MaktubSkin.isOneUi() ? 0x8F5C6880 : 0x6B46526A;
        }
        return pick(0xFFFFFFFF, 0xFF003C7E, 0x9EFFFFFF, 0x24FFFFFF, 0x5CFFFFFF, 0x1FFFFFFF);
    }

    /** The light edge of HyperOS glass, else 0. */
    public static int rim(boolean video) {
        if (!MaktubSkin.isHyperOs()) {
            return 0;
        }
        return video ? 0x4DFFFFFF : dark() ? 0x2BFFFFFF : 0xB8FFFFFF;
    }

    public static int active() {
        return pick(0xFF0A62EE, 0xFFD0E4FF, 0xFF0A62EE, 0xFF0A62EE, 0xFFFFFFFF, 0xFFFFFFFF);
    }

    public static int onActive() {
        return pick(0xFFFFFFFF, 0xFF001D35, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF0A62EE, 0xFF0A62EE);
    }

    public static int end() {
        return pick(0xFFBA1A1A, 0xFFBA1A1A, 0xFFC62828, 0xFFC62828, 0xFFE5362C, 0xFFE5362C);
    }

    static int answer() {
        return pick(0xFF00602B, 0xFF5FD98A, 0xFF0E8A43, 0xFF0E8A43, 0xFF12934A, 0xFF12934A);
    }

    static int answerText(boolean video) {
        if (video && isGrid()) {
            return 0xFFA4F5C3;
        }
        return pick(0xFF00602B, 0xFF5FD98A, 0xFF005024, 0xFF7ADB9A, 0xFF005A28, 0xFF7ADB9A);
    }

    static int declineText(boolean video) {
        if (video && isGrid()) {
            return 0xFFFFD3CE;
        }
        return pick(0xFFA11212, 0xFFFFB4AB, 0xFF980F0F, 0xFFFFB4AB, 0xFFA31515, 0xFFFFB4AB);
    }

    static int onKnob() {
        return dark() ? 0xFF00602B : 0xFFFFFFFF;
    }

    /** The first ring behind the avatar. */
    static int halo(boolean video) {
        if (video && isGrid()) {
            return dark() ? 0x1FFFFFFF : 0x33FFFFFF;
        }
        return pick(0xFFD0E4FF, 0xFF003C7E, 0x8CFFFFFF, 0x17FFFFFF, 0x75FFFFFF, 0x14FFFFFF);
    }

    static int halo2() {
        return dark() ? 0xFF1E4F94 : 0xFF9CC6FF;
    }

    /** Diameter of the end button, dp. */
    public static int endSize() {
        return MaktubSkin.isOneUi() ? 72 : MaktubSkin.isHyperOs() ? 80 : 68;
    }

    /** Corners of the small camera picture, dp. */
    public static int cameraRadius() {
        return MaktubSkin.isOneUi() ? 26 : MaktubSkin.isHyperOs() ? 20 : 28;
    }

    /** Frame of the small camera picture: width in dp, then colour. */
    public static int cameraFrameWidth() {
        return MaktubSkin.isOneUi() ? 2 : MaktubSkin.isHyperOs() ? 1 : 4;
    }

    public static int cameraFrameColor() {
        return MaktubSkin.isOneUi() ? 0xD9FFFFFF : MaktubSkin.isHyperOs() ? 0x8CFFFFFF : page();
    }
}
