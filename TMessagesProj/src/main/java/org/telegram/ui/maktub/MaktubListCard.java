package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.ui.ActionBar.Theme;

/**
 * The surface under the rows of the chat list: a sheet with rounded top corners that goes down to the end
 * of the screen in the default skin, a card as high as its rows in the others.
 */
public class MaktubListCard extends RecyclerView.ItemDecoration {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Theme.ResourcesProvider resourcesProvider;

    public MaktubListCard(Theme.ResourcesProvider resourcesProvider) {
        this.resourcesProvider = resourcesProvider;
    }

    /** Screen edge to card, dp: half of the other cards' margin, as the rows need all the width they can get. */
    public static int margin() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? 0 : 6;
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        outRect.set(dp(margin()), 0, dp(margin()), 0);
    }

    /** Draws the surface from top to bottom, px, and leaves the canvas clipped to it. */
    public void drawAndClip(Canvas canvas, float top, float bottom, int width) {
        final boolean sheet = MaktubSkin.current() == MaktubSkin.DEFAULT;
        final float radius = dp(sheet ? 28 : MaktubTokens.radiusCard());
        path.rewind();
        path.addRoundRect(dp(margin()), top, width - dp(margin()), sheet ? bottom + radius : bottom, radius, radius, Path.Direction.CW);
        paint.setColor(MaktubTokens.color(MaktubTokens.SHEET, resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark()));
        canvas.drawPath(path, paint);
        canvas.clipPath(path);
    }
}
