package org.telegram.ui.maktub.profile;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundProvider;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The track of the segmented tabs in place of the glass: a solid color, no stroke and no shadow. Over the colors of a
 * profile it gives way to their glass.
 */
public class MaktubTrackColors implements BlurredBackgroundProvider {

    /** 0 for the solid track, 1 for the glass over the colors of a profile. */
    protected float getColoredProgress() {
        return 0f;
    }

    @Override
    public int getShadowColor() {
        return 0;
    }

    @Override
    public int getBackgroundColor() {
        final int token = MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.FIELD : MaktubTokens.SEG;
        return Theme.multAlpha(MaktubTokens.color(token, Theme.isCurrentThemeDark()), 1f - getColoredProgress());
    }

    @Override
    public int getStrokeColorTop() {
        return Theme.multAlpha(0x20FFFFFF, getColoredProgress());
    }

    @Override
    public int getStrokeColorBottom() {
        return Theme.multAlpha(0x14FFFFFF, getColoredProgress());
    }

    @Override
    public float getStrokeWidthTop() {
        return getColoredProgress() > 0f ? 1f : 0f;
    }

    @Override
    public float getStrokeWidthBottom() {
        return getStrokeWidthTop();
    }

    @Override
    public float getShadowRadius() {
        return 0;
    }

    @Override
    public float getShadowDx() {
        return 0;
    }

    @Override
    public float getShadowDy() {
        return 0;
    }
}
