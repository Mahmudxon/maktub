package org.telegram.ui.Components;

import android.view.ViewGroup;
import org.telegram.ui.maktub.profile.MaktubFieldLayout;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.Utilities;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The default skin parts the rows of a card by a gap with small corners on both sides. It is drawn in the color of the
 * page over the end of the upper row, so the rows keep their places.
 */
final class SectionRowGaps {

    private static final float CORNER_DP = 6.0f;

    private Bitmap corners;
    private int cornersColor;
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Paint paint = new Paint();

    void draw(Canvas canvas, RecyclerListView parent, Utilities.CallbackReturn<View, Boolean> isSectionItem, int pageColor) {
        if (!parent.areSectionRowGapsEnabled() || !prepare(pageColor)) return;
        final int size = AndroidUtilities.dp(CORNER_DP);
        for (int i = 0; i < parent.getChildCount(); i++) {
            final View child = parent.getChildAt(i);
            final int position = parent.getChildAdapterPosition(child);
            if (position == RecyclerView.NO_POSITION || child.getVisibility() != View.VISIBLE || child.getAlpha() < 1.0f || !isSectionItem.run(child)) continue;
            final View next = parent.findViewByPosition(position + 1);
            if (next == null || areJoined(child, next) || next.getAlpha() < 1.0f || !isSectionItem.run(next)) continue;
            if (child.getHeight() < size * 4 || next.getHeight() < size * 4) continue; // a spacer or a part of a row
            final float bottom = RecyclerListView.bottom(child);
            if (Math.abs(RecyclerListView.top(next) - bottom) > 1.0f) continue;
            drawGap(canvas, child.getX(), child.getX() + child.getWidth(), bottom);
        }
    }

    /** False when the skin has no gaps. */
    boolean prepare(int pageColor) {
        if (MaktubTokens.rowGap() <= 0) return false;
        final int size = AndroidUtilities.dp(CORNER_DP);
        paint.setColor(pageColor);
        if (corners == null || cornersColor != pageColor || corners.getWidth() != size * 2) {
            cornersColor = pageColor;
            corners = Bitmap.createBitmap(size * 2, size * 2, Bitmap.Config.ARGB_8888);
            final Canvas bitmapCanvas = new Canvas(corners);
            bitmapCanvas.drawColor(pageColor);
            final Paint clearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            clearPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            bitmapCanvas.drawCircle(size, size, size, clearPaint);
        }
        return true;
    }

    /** Text fields of one card stand together. */
    static boolean areJoined(View row, View next) {
        return isField(row) && isField(next);
    }

    private static boolean isField(View view) {
        // UniversalAdapter puts a custom view in a container
        return view instanceof MaktubFieldLayout || view instanceof ViewGroup && ((ViewGroup) view).getChildCount() == 1 && ((ViewGroup) view).getChildAt(0) instanceof MaktubFieldLayout;
    }

    static int minRowHeight() {
        return AndroidUtilities.dp(CORNER_DP) * 4;
    }

    /** Between two rows that meet at {@code bottom}; after {@link #prepare}. */
    void drawGap(Canvas canvas, float left, float right, float bottom) {
        final int gap = AndroidUtilities.dp(MaktubTokens.rowGap()), size = AndroidUtilities.dp(CORNER_DP);
        canvas.drawRect(left, bottom - gap, right, bottom, paint);
        corner(canvas, size, 2, left, bottom - gap - size);
        corner(canvas, size, 3, right - size, bottom - gap - size);
        corner(canvas, size, 0, left, bottom);
        corner(canvas, size, 1, right - size, bottom);
    }

    private void corner(Canvas canvas, int size, int corner, float left, float top) {
        final int srcLeft = (corner & 1) == 0 ? 0 : size;
        final int srcTop = corner < 2 ? 0 : size;
        src.set(srcLeft, srcTop, srcLeft + size, srcTop + size);
        dst.set(left, top, left + size, top + size);
        canvas.drawBitmap(corners, src, dst, null);
    }
}
