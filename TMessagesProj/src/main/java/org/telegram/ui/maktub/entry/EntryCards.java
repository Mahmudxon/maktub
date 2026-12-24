package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * Surfaces behind the rows of a list with letter or day headers. In the default skin the whole list lies on one sheet
 * ({@link #sheet}); in the others every group of rows is a card, with lines between the rows in One UI.
 */
public class EntryCards extends RecyclerView.ItemDecoration {

    public interface Groups {
        /** Rows with the same number share a card; -1 for headers and other views that stand on the page itself. */
        int groupOf(int position);
    }

    private final Groups groups;
    private final int dividerInset;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint();

    public EntryCards(Groups groups, int dividerInsetDp) {
        this.groups = groups;
        this.dividerInset = dp(dividerInsetDp);
    }

    public static boolean cards() {
        return MaktubSkin.current() != MaktubSkin.DEFAULT;
    }

    /** Default skin: rounded top corners on the list itself, rows scroll under them. */
    public static void sheet(View list) {
        if (cards()) {
            return;
        }
        final int radius = dp(MaktubTokens.radiusSheet());
        list.setBackground(new EntryStyle.Fill(MaktubTokens.SHEET, 0));
        list.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight() + radius, radius);
            }
        });
        list.setClipToOutline(true);
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        final int margin = cards() ? dp(MaktubTokens.pageMargin()) : 0;
        outRect.set(margin, 0, margin, 0);
    }

    @Override
    public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!cards()) {
            return;
        }
        paint.setColor(MaktubTokens.color(MaktubTokens.SHEET));
        dividerPaint.setColor(MaktubTokens.color(MaktubTokens.OUTLINE_VARIANT));
        final int radius = dp(MaktubTokens.radiusCard());
        final int count = state.getItemCount();
        int group = -1, left = 0, right = 0;
        float top = 0, bottom = 0;
        for (int i = 0; i <= parent.getChildCount(); i++) {
            final View child = i < parent.getChildCount() ? parent.getChildAt(i) : null;
            final int position = child == null ? -1 : parent.getChildAdapterPosition(child);
            final int next = position < 0 ? -1 : groups.groupOf(position);
            if (next != group && group >= 0) {
                canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
            }
            if (child != null && next >= 0) {
                final float y = child.getY();
                if (next != group) {
                    left = child.getLeft();
                    right = child.getRight();
                    top = position > 0 && groups.groupOf(position - 1) == next ? Math.min(y, 0) - radius : y;
                }
                bottom = y + child.getHeight();
                if (position + 1 < count && groups.groupOf(position + 1) == next && i == parent.getChildCount() - 1) {
                    bottom += radius;
                }
            }
            group = next;
        }
    }

    @Override
    public void onDrawOver(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!MaktubTokens.rowDividers()) {
            return;
        }
        dividerPaint.setColor(MaktubTokens.color(MaktubTokens.OUTLINE_VARIANT));
        final int end = dp(20);
        for (int i = 0; i < parent.getChildCount(); i++) {
            final View child = parent.getChildAt(i);
            final int position = parent.getChildAdapterPosition(child);
            if (position <= 0 || groups.groupOf(position) < 0 || groups.groupOf(position - 1) != groups.groupOf(position)) {
                continue;
            }
            final float y = child.getY();
            canvas.drawRect(child.getLeft() + (LocaleController.isRTL ? end : dividerInset), y, child.getRight() - (LocaleController.isRTL ? dividerInset : end), y + Math.max(1, dp(1) / 2f), dividerPaint);
        }
    }
}
