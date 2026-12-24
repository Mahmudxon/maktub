package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;

/**
 * Holds an {@link EntryPage} that may be taller than the room for it: small screen, large font, open keyboard. What scrolls under
 * the top row is not drawn, and the focused field goes up as far as it takes to show the button below it.
 */
public class EntryScrollView extends ScrollView {

    private final Rect rect = new Rect();
    private final int[] location = new int[2];
    private View bar;
    private int lastHeight, lastContentHeight;

    public EntryScrollView(Context context) {
        super(context);
        setFillViewport(true);
        // an animated scroll that began with the old sizes would go on after the page has been laid out again
        setSmoothScrollingEnabled(false);
    }

    /** The row with the back button when it lies over this view. */
    public void setBar(View bar) {
        this.bar = bar;
    }

    /** Height of the top row over this view, px. */
    protected int coverHeight() {
        if (bar == null) {
            return 0;
        }
        bar.getLocationInWindow(location);
        final int bottom = location[1] + bar.getHeight();
        getLocationInWindow(location);
        return Math.max(0, bottom - location[1]);
    }

    private int range() {
        return getChildCount() == 0 ? 0 : Math.max(0, getChildAt(0).getHeight() - getHeight());
    }

    /** The row of the sheet that holds the focused field, together with its label. Null when nothing on a sheet has the focus. */
    private View focusedRow() {
        View view = findFocus();
        while (view != null && view != this) {
            final ViewParent parent = view.getParent();
            if (parent instanceof EntryPage.Sheet) {
                final EntryPage.Sheet sheet = (EntryPage.Sheet) parent;
                final int index = sheet.indexOfChild(view);
                return index > 0 && sheet.getChildAt(index - 1) instanceof EntryPage.Label ? sheet.getChildAt(index - 1) : view;
            }
            view = parent instanceof View ? (View) parent : null;
        }
        return null;
    }

    private int scrollFor(View row) {
        rect.set(0, 0, row.getWidth(), row.getHeight());
        offsetDescendantRectToMyCoords(row, rect);
        return Math.max(0, Math.min(range(), rect.top - dp(12) - coverHeight()));
    }

    @Override
    protected int computeScrollDeltaToGetChildRectOnScreen(Rect target) {
        final View row = focusedRow();
        if (row == null) {
            return super.computeScrollDeltaToGetChildRectOnScreen(target);
        }
        return scrollFor(row) - getScrollY();
    }

    @Override
    public boolean requestChildRectangleOnScreen(View child, Rect rectangle, boolean immediate) {
        return super.requestChildRectangleOnScreen(child, rectangle, true);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        final int contentHeight = getChildCount() == 0 ? 0 : getChildAt(0).getHeight();
        if (lastHeight != getHeight() || lastContentHeight != contentHeight) {
            lastHeight = getHeight();
            lastContentHeight = contentHeight;
            final View row = focusedRow();
            if (row != null) {
                scrollTo(0, scrollFor(row));
            }
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (getScrollY() <= 0) {
            super.dispatchDraw(canvas);
            return;
        }
        canvas.save();
        canvas.clipRect(0, getScrollY() + coverHeight(), getWidth(), getScrollY() + getHeight());
        super.dispatchDraw(canvas);
        canvas.restore();
    }
}
