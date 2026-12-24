package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;

/**
 * Measures and small drawings shared by the rows of cards (TextCell, TextSettingsCell, TextCheckCell...).
 * All sizes are dp numbers, all colors come from {@link MaktubTokens} through Theme keys.
 */
public final class MaktubRows {

    private MaktubRows() {
    }

    private static final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint arrowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Path arrowPath = new Path();

    private static int pick(int def, int oneui, int hyperos) {
        return MaktubSkin.isOneUi() ? oneui : MaktubSkin.isHyperOs() ? hyperos : def;
    }

    public static boolean isDark(Theme.ResourcesProvider resourcesProvider) {
        return resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
    }

    /** Telegram's side padding of a row (19 to 24) becomes the skin's; any other value was chosen on purpose and stays. */
    public static int padding(int telegramPadding) {
        return telegramPadding >= 19 && telegramPadding <= 24 ? MaktubTokens.cardPadding() : telegramPadding;
    }

    // Title and the line under it

    public static Typeface titleTypeface() {
        return MaktubFonts.weight(500);
    }

    /** The grey line under the title. */
    public static int subtitleSize() {
        return pick(13, 14, 13);
    }

    /** The current value of a row: under the title, on HyperOS at the right. */
    public static int valueSize() {
        return pick(13, 14, 15);
    }

    public static boolean valueUnderTitle() {
        return !MaktubSkin.isHyperOs();
    }

    public static void title(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textRowTitle());
        view.setTypeface(titleTypeface());
    }

    public static void title(SimpleTextView view) {
        view.setTextSize(MaktubTokens.textRowTitle());
        view.setTypeface(titleTypeface());
    }

    public static void subtitle(TextView view) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, subtitleSize());
    }

    // Icon at the start of a row: a 40 dp circle in the default skin, a bare 24 dp line icon in the others

    /** Row edge to the slot of the icon. */
    public static int iconLeft() {
        return pick(12, 20, 16);
    }

    public static int iconSlot() {
        return pick(40, 24, 24);
    }

    /** Row edge to the text of a row with an icon. */
    public static int textLeftWithIcon() {
        return pick(66, 60, 54);
    }

    public static boolean hasIconTile() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT;
    }

    /** The circle behind the icon, only in the default skin. {@code danger}: grey, for a red icon. */
    public static void drawIconTile(Canvas canvas, View row, int height, boolean danger, float alpha, Theme.ResourcesProvider resourcesProvider) {
        if (!hasIconTile()) {
            return;
        }
        tilePaint.setColor(MaktubTokens.color(danger ? MaktubTokens.FIELD : MaktubTokens.PRIMARY_CONTAINER, isDark(resourcesProvider)));
        tilePaint.setAlpha((int) (0xFF * alpha));
        final float half = dpf2(iconSlot()) / 2f;
        final float x = dp(iconLeft()) + half;
        canvas.drawCircle(LocaleController.isRTL ? row.getMeasuredWidth() - x : x, height / 2f, half, tilePaint);
    }

    public static boolean isDangerKey(int colorKey) {
        return colorKey == Theme.key_text_RedRegular || colorKey == Theme.key_text_RedBold || colorKey == Theme.key_fill_RedNormal;
    }

    // Arrow after the value, only on HyperOS

    /** Space the arrow takes from the end of the row, on top of its padding. */
    public static int arrowSpace() {
        return MaktubSkin.isHyperOs() ? 20 : 0;
    }

    public static void drawArrow(Canvas canvas, View row, int height, Theme.ResourcesProvider resourcesProvider) {
        if (!MaktubSkin.isHyperOs()) {
            return;
        }
        final float x = dpf2(MaktubTokens.cardPadding() + 1.5f);
        final float w = dpf2(5.25f);
        final boolean rtl = LocaleController.isRTL;
        final float tip = rtl ? x : row.getMeasuredWidth() - x;
        final float back = rtl ? tip + w : tip - w;
        arrowPath.rewind();
        arrowPath.moveTo(back, height / 2f - w);
        arrowPath.lineTo(tip, height / 2f);
        arrowPath.lineTo(back, height / 2f + w);
        arrowPaint.setStyle(Paint.Style.STROKE);
        arrowPaint.setStrokeCap(Paint.Cap.ROUND);
        arrowPaint.setStrokeJoin(Paint.Join.ROUND);
        arrowPaint.setStrokeWidth(dpf2(1.65f));
        arrowPaint.setColor(MaktubTokens.color(MaktubTokens.ON_SURFACE, isDark(resourcesProvider)));
        arrowPaint.setAlpha(0x57);
        canvas.drawPath(arrowPath, arrowPaint);
    }

    // Line between two rows of a card: One UI only. The default skin parts them by a gap, HyperOS by nothing.

    public static void drawDivider(Canvas canvas, View row, int leftDp, Paint paint) {
        if (!MaktubTokens.rowDividers() || paint == null) {
            return;
        }
        final int left = dp(leftDp), right = dp(MaktubTokens.cardPadding());
        final int bottom = row.getMeasuredHeight(), width = row.getMeasuredWidth();
        canvas.drawRect(LocaleController.isRTL ? right : left, bottom - dp(1), width - (LocaleController.isRTL ? left : right), bottom, paint);
    }

    /** The same line between two places of the row, px. */
    public static void drawDividerAt(Canvas canvas, View row, float left, float right, Paint paint) {
        if (MaktubTokens.rowDividers() && paint != null) {
            canvas.drawRect(left, row.getMeasuredHeight() - dp(1), right, row.getMeasuredHeight(), paint);
        }
    }

    // Switch

    public static int switchWidth() {
        return pick(52, 42, 48);
    }

    public static int switchHeight() {
        return pick(32, 25, 28);
    }

    public static int switchMargin() {
        return pick(14, 20, 16);
    }

    /** What the title leaves free for the switch at the end of the row. */
    public static int switchSpace() {
        return switchMargin() + switchWidth() + 10;
    }
}
