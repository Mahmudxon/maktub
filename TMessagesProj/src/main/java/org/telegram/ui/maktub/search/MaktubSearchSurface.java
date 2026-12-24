package org.telegram.ui.maktub.search;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.maktub.MaktubListCard;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The surface under the results of the search. The default skin has one sheet down to the end of the screen. The others
 * have a card for every section with its header on the page, or one card where the headers stick to the top.
 */
public final class MaktubSearchSurface extends RecyclerView.ItemDecoration {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Theme.ResourcesProvider resourcesProvider;

    private MaktubSearchSurface(Theme.ResourcesProvider resourcesProvider) {
        this.resourcesProvider = resourcesProvider;
    }

    public static boolean isSheet() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT;
    }

    /** The results are parted into sections by gray headers. */
    public static void sections(RecyclerListView listView, Theme.ResourcesProvider resourcesProvider) {
        if (isSheet()) {
            listView.addItemDecoration(new MaktubSearchSurface(resourcesProvider));
        } else {
            listView.setSections();
        }
    }

    /** The results lie on one surface together with their headers. */
    public static void single(RecyclerListView listView, Theme.ResourcesProvider resourcesProvider) {
        listView.addItemDecoration(new MaktubSearchSurface(resourcesProvider));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        outRect.left = outRect.right = dp(MaktubListCard.margin());
    }

    @Override
    public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (parent.getChildCount() == 0) {
            return;
        }
        final float radius = dp(isSheet() ? 28 : MaktubTokens.radiusCard());
        float top = -radius, bottom = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            final View child = parent.getChildAt(i);
            if (parent.getChildAdapterPosition(child) == 0) {
                top = child.getY();
            }
            bottom = Math.max(bottom, child.getY() + child.getHeight());
        }
        if (isSheet()) {
            bottom = Math.max(bottom, parent.getHeight()) + radius;
        }
        path.rewind();
        path.addRoundRect(dp(MaktubListCard.margin()), top, parent.getWidth() - dp(MaktubListCard.margin()), bottom, radius, radius, Path.Direction.CW);
        paint.setColor(MaktubTokens.color(MaktubTokens.SHEET, MaktubRows.isDark(resourcesProvider)));
        canvas.drawPath(path, paint);
    }
}
