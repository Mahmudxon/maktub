package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;

/** The place of a dialog on the screen and the look of its buttons (AlertDialog). */
public final class MaktubDialogs {

    private MaktubDialogs() {
    }

    /** One UI and HyperOS keep a dialog at the bottom, near the thumb; on a tablet it stays in the middle. */
    public static boolean atBottom() {
        return MaktubSkin.current() != MaktubSkin.DEFAULT && !AndroidUtilities.isTablet();
    }

    /** Screen edge to the dialog, dp. */
    public static int sideMargin() {
        return MaktubSkin.isOneUi() ? 10 : MaktubSkin.isHyperOs() ? 12 : 28;
    }

    public static void place(WindowManager.LayoutParams params, int shadowPadding) {
        if (atBottom()) {
            params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            params.y = Math.max(0, dp(MaktubSkin.isOneUi() ? 14 : 16) - shadowPadding);
        }
    }

    public static float dim() {
        return MaktubSkin.isOneUi() ? 0.38f : MaktubSkin.isHyperOs() ? 0.32f : 0.42f;
    }

    // Buttons

    /** Buttons of one width that fill the row. */
    public static boolean equalButtons() {
        return MaktubSkin.current() != MaktubSkin.DEFAULT;
    }

    public static int buttonHeight() {
        return MaktubSkin.isOneUi() ? 44 : MaktubSkin.isHyperOs() ? 50 : 40;
    }

    public static int buttonGap() {
        return MaktubSkin.isHyperOs() ? 10 : MaktubSkin.isOneUi() ? 1 : 8;
    }

    /** Height of the row of buttons with its paddings. */
    public static int buttonsRowHeight() {
        return buttonHeight() + topPadding() + bottomPadding();
    }

    private static int topPadding() {
        return MaktubSkin.isOneUi() ? 12 : MaktubSkin.isHyperOs() ? 16 : 14;
    }

    private static int bottomPadding() {
        return MaktubSkin.isOneUi() ? 14 : MaktubSkin.isHyperOs() ? 20 : 22;
    }

    public static void padButtons(ViewGroup layout) {
        final int side = dp(MaktubSkin.isOneUi() ? 14 : 20);
        layout.setPadding(side, dp(topPadding()), side, dp(bottomPadding()));
    }

    private static int radius() {
        return MaktubSkin.isHyperOs() ? 16 : 25;
    }

    /** Filled: the main button (default, HyperOS), and every button of HyperOS. */
    private static boolean filled(boolean primary) {
        return MaktubSkin.isHyperOs() || primary && !MaktubSkin.isOneUi();
    }

    public static void styleButton(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubSkin.isOneUi() ? 17 : MaktubSkin.isHyperOs() ? 16 : 15);
        view.setTypeface(MaktubFonts.weight(MaktubSkin.isHyperOs() ? 500 : 600));
        final int side = dp(MaktubSkin.current() == MaktubSkin.DEFAULT ? 18 : 12);
        view.setPadding(side, 0, side, 0);
    }

    private static boolean isDanger(int color, Theme.ResourcesProvider resourcesProvider) {
        return color == Theme.getColor(Theme.key_text_RedBold, resourcesProvider) || color == Theme.getColor(Theme.key_text_RedRegular, resourcesProvider);
    }

    /** The caller sets one color, red for a dangerous action: this is what the text gets. */
    public static int buttonTextColor(boolean primary, int color, Theme.ResourcesProvider resourcesProvider) {
        if (!filled(primary)) {
            return color;
        }
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        if (isDanger(color, resourcesProvider)) {
            return MaktubTokens.color(MaktubTokens.ON_DANGER, dark);
        }
        return MaktubTokens.color(primary ? MaktubTokens.ON_FILL : MaktubTokens.ON_SURFACE, dark);
    }

    public static Drawable buttonBackground(boolean primary, int color, Theme.ResourcesProvider resourcesProvider) {
        if (!filled(primary)) {
            return Theme.getRoundRectSelectorDrawable(dp(radius()), color);
        }
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        final int fill;
        if (isDanger(color, resourcesProvider)) {
            fill = MaktubTokens.color(MaktubTokens.DANGER, dark);
        } else if (primary) {
            fill = MaktubTokens.color(MaktubTokens.FILL, dark);
        } else {
            fill = Theme.multAlpha(MaktubTokens.color(MaktubTokens.ON_SURFACE, dark), 0.09f);
        }
        final int pressed = Theme.multAlpha(buttonTextColor(primary, color, resourcesProvider), 0.16f);
        return Theme.createSimpleSelectorRoundRectDrawable(dp(radius()), fill, androidx.core.graphics.ColorUtils.compositeColors(pressed, fill));
    }

    private static final Paint linePaint = new Paint();

    /** One UI parts its text buttons by a short line. */
    public static void drawButtonDividers(Canvas canvas, ViewGroup layout, Theme.ResourcesProvider resourcesProvider) {
        if (!MaktubSkin.isOneUi()) {
            return;
        }
        linePaint.setColor(MaktubTokens.color(MaktubTokens.OUTLINE_VARIANT, MaktubRows.isDark(resourcesProvider)));
        for (int i = 0; i < layout.getChildCount(); i++) {
            final View child = layout.getChildAt(i);
            final int edge = LocaleController.isRTL ? layout.getWidth() - child.getRight() : child.getLeft();
            if (child.getTag() == null || child.getVisibility() != View.VISIBLE || edge <= layout.getPaddingLeft() + 1) {
                continue;
            }
            final float x = LocaleController.isRTL ? child.getRight() : child.getLeft();
            final float middle = (child.getTop() + child.getBottom()) / 2f;
            canvas.drawRect(x - dp(1) / 2f, middle - dp(8), x + dp(1) / 2f, middle + dp(8), linePaint);
        }
    }
}
