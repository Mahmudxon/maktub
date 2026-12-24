package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.ui.maktub.MaktubSkin;

/**
 * Places the call buttons. Default skin and unanswered calls: one row. One UI and HyperOS: the first six children in
 * two rows of three and the seventh, the end button, below them.
 */
public class CallButtonsLayout extends FrameLayout {

    private boolean row = !CallStyle.isGrid();

    public CallButtonsLayout(Context context) {
        super(context);
        setClipChildren(false);
        setClipToPadding(false);
    }

    /** A single row, above the answer controls. */
    public void setRow(boolean row) {
        row |= !CallStyle.isGrid();
        if (this.row != row) {
            this.row = row;
            requestLayout();
        }
    }

    public boolean isRow() {
        return row;
    }

    /** Height in dp over the system bar. */
    public static int height(boolean row) {
        if (!CallStyle.isGrid()) {
            return 84;
        }
        return MaktubSkin.isOneUi() ? row ? 104 : 336 : row ? 88 : 332;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        return isEnabled() && super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(unspecified, unspecified);
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(height(row)));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        final int width = r - l, height = b - t;
        if (!row) {
            final int step = (int) (Math.min(width, dp(460)) * (120f / 412f));
            final int rowStep = dp(MaktubSkin.isOneUi() ? 116 : 100);
            for (int i = 0; i < getChildCount(); i++) {
                final View child = getChildAt(i);
                if (i < 6) {
                    place(child, width / 2 + (i % 3 - 1) * step, i / 3 * rowStep);
                } else {
                    place(child, width / 2, height - dp(MaktubSkin.isOneUi() ? 16 : 24) - child.getMeasuredHeight());
                }
            }
            return;
        }
        int count = 0, childWidth = 0;
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                count++;
                childWidth = Math.max(childWidth, child.getMeasuredWidth());
            }
        }
        if (count == 0) {
            return;
        }
        // four buttons fill the row; fewer keep the same distance around the middle
        final int full = Math.max(4, count);
        final int step = (Math.min(width, dp(460)) - dp(48) - childWidth) / (full - 1);
        int x = width / 2 - step * (count - 1) / 2;
        for (int i = 0; i < getChildCount(); i++) {
            final View child = getChildAt(i);
            if (child.getVisibility() != GONE) {
                place(child, x, 0);
                x += step;
            }
        }
    }

    private static void place(View child, int centerX, int top) {
        final int left = centerX - child.getMeasuredWidth() / 2;
        child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
    }
}
