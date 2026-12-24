package org.telegram.ui.maktub.chat;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.utils.glass.source.GlassSourceColor;

/**
 * The chat header of the design. One UI keeps the three separate glass pieces of the action bar. The default skin has a
 * flat band, with the messages in a sheet with round top corners below it; HyperOS has one glass pill for everything.
 */
public final class MaktubChatHeader {

    private MaktubChatHeader() {}

    /** Side margin of the HyperOS pill, dp. */
    private static final int PILL_MARGIN = 8;

    public static void setup(ActionBar actionBar, BlurredBackgroundDrawableViewFactory factory,
                             BlurredBackgroundColorProvider colors, boolean isForum, Theme.ResourcesProvider resourcesProvider) {
        if (MaktubSkin.isOneUi()) {
            actionBar.setupGlass(factory, colors, isForum);
            return;
        }
        actionBar.setupGlass(new HiddenOnOwner(factory, actionBar), colors, isForum);
        if (MaktubSkin.isHyperOs()) {
            final BlurredBackgroundDrawable pill = factory.create(actionBar).setColorProvider(colors);
            pill.setRadius(dp(26)).setPadding(dp(6));
            actionBar.setBackground(new Pill(actionBar, pill));
        } else {
            actionBar.setBackground(new Band(resourcesProvider));
        }
    }

    /** Hides the pieces that the action bar makes for itself; the menus it opens still get their glass. */
    private static final class HiddenOnOwner extends BlurredBackgroundDrawableViewFactory {
        private final BlurredBackgroundDrawableViewFactory factory;
        private final View owner;

        HiddenOnOwner(BlurredBackgroundDrawableViewFactory factory, View owner) {
            super(factory.getSource(), factory.getFrostedSource(), factory.getStaticSource());
            this.factory = factory;
            this.owner = owner;
        }

        @Override
        public BlurredBackgroundDrawable create(View view, BlurredBackgroundColorProvider provider, boolean multiwindow) {
            if (view == owner) {
                return new BlurredBackgroundDrawable(new GlassSourceColor()) {
                    @Override
                    public void draw(@NonNull Canvas canvas) {}
                };
            }
            return factory.create(view, provider, multiwindow);
        }
    }

    private abstract static class Background extends Drawable {
        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class Band extends Background {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Theme.ResourcesProvider resourcesProvider;

        Band(Theme.ResourcesProvider resourcesProvider) {
            this.resourcesProvider = resourcesProvider;
        }

        @Override
        protected void onBoundsChange(@NonNull android.graphics.Rect bounds) {
            // the band down to the edge of the sheet, plus what is left outside of the sheet's round corners
            final float r = dp(28), l = bounds.left, e = bounds.right, b = bounds.bottom;
            path.rewind();
            path.moveTo(l, bounds.top);
            path.lineTo(e, bounds.top);
            path.lineTo(e, b + r);
            path.arcTo(e - 2 * r, b, e, b + 2 * r, 0, -90, false);
            path.lineTo(l + r, b);
            path.arcTo(l, b, l + 2 * r, b + 2 * r, 270, -90, false);
            path.close();
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            paint.setColor(MaktubTokens.color(MaktubTokens.PAGE, resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark()));
            canvas.drawPath(path, paint);
        }
    }

    private static final class Pill extends Background {
        private final ActionBar actionBar;
        private final BlurredBackgroundDrawable glass;

        Pill(ActionBar actionBar, BlurredBackgroundDrawable glass) {
            this.actionBar = actionBar;
            this.glass = glass;
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            final int p = dp(6), h = dp(52), side = dp(PILL_MARGIN) - p;
            final int center = getBounds().bottom - ActionBar.getCurrentActionBarHeight() / 2;
            glass.setBounds(getBounds().left + side, center - h / 2 - p, getBounds().right - side, center + h / 2 + p);
            glass.draw(canvas);
        }
    }
}
