package org.telegram.ui.maktub.tablet;

import android.graphics.Shader;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Canvas;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.maktub.MaktubSkin;

/**
 * The panes of a tablet and of an unfolded phone: a rail with the main tabs, the list, the chat. The rail belongs to
 * the main tabs, so it and the list are the left layout of LaunchActivity.
 */
public final class MaktubTablet {

    /** Between the panes and at the edges of the screen, dp. */
    public static final int GAP = 12;
    private static final int WIDE_FROM = 1000;

    private static boolean split;
    private static int fullWidth;

    private MaktubTablet() {
    }

    /** LaunchActivity, before it measures the panes: are there two of them, and the width without the insets, px. */
    public static void update(boolean splitMode, int width) {
        split = splitMode;
        fullWidth = width;
    }

    public static boolean isSplit() {
        return split && AndroidUtilities.isTablet(); // closing a fold leaves the split layout without a last measure
    }

    /** The rail has the names of the tabs beside their icons. */
    public static boolean isWide(int width) {
        return width / AndroidUtilities.density >= WIDE_FROM;
    }

    public static boolean isWide() {
        return isWide(fullWidth);
    }

    /** px; 0 where the tabs stay at the bottom of the list. */
    public static int railWidth() {
        return isSplit() ? railWidth(fullWidth) : 0;
    }

    private static int railWidth(int width) {
        return dp(isWide(width) ? pick(232, 240, 116) : pick(80, 0, 88));
    }

    /** The rail and the list, px. */
    public static int leftWidth(int width) {
        final int margin = MaktubSkin.isOneUi() && !isWide(width) ? GAP : 0;
        final int list = dp(isWide(width) ? pick(372, 384, 388) : pick(336, 388, 332));
        final int most = Math.max(dp(280), width * 42 / 100);
        final int least = isWide(width) ? width * 29 / 100 : 0;
        return railWidth(width) + margin + Math.max(least, Math.min(list, most));
    }

    /** What is not the chat, px. */
    public static int leftWidthWithGaps(int width) {
        return leftWidth(width) + dp(GAP) * 2;
    }

    /**
     * Rounds a pane. It keeps its full height, the parts under the system bars are cut off: the screens in it place
     * their content by the insets of the window.
     */
    public static void clip(View view, boolean enabled, int insetTop, int insetBottom) {
        if (!enabled) {
            view.setClipToOutline(false);
            view.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            return;
        }
        final int top = Math.min(insetTop, dp(8));
        final int bottom = Math.min(insetBottom, dp(GAP));
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, top, view.getWidth(), view.getHeight() - bottom, dp(28));
            }
        });
        view.setClipToOutline(true);
    }

    private static final Paint scrimPaint = new Paint();
    private static int scrimHeight;

    public static void drawStatusBarScrim(Canvas canvas, int left, int right, int statusBarHeight) {
        final int height = statusBarHeight * 3 / 2;
        if (height <= 0) {
            return;
        }
        if (scrimHeight != height) {
            scrimHeight = height;
            scrimPaint.setShader(new LinearGradient(0, 0, 0, height, new int[] {0x99000000, 0x8C000000, 0}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(left, 0, right, height, scrimPaint);
    }

    private static int pick(int def, int oneui, int hyperos) {
        switch (MaktubSkin.current()) {
            case ONEUI: return oneui;
            case HYPEROS: return hyperos;
            default: return def;
        }
    }
}
