package org.telegram.ui.maktub.chat;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** The tile behind one kind of attachment (photo, file, location...) in the attach sheet. */
public final class MaktubAttachTile {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AnimatedFloat selectedT = new AnimatedFloat(320, CubicBezierInterpolator.EASE_OUT_QUINT);
    private boolean selected;

    public void setSelected(View view, boolean selected, boolean animate) {
        selectedT.setParent(view);
        this.selected = selected;
        if (!animate) {
            selectedT.force(selected);
        }
        view.invalidate();
    }

    public void draw(Canvas canvas, float left, float top, float right, float bottom, boolean dark) {
        paint.setColor(ColorUtils.blendARGB(
            MaktubTokens.color(MaktubTokens.FIELD, dark), MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER, dark), selectedT.set(selected)));
        final float r = MaktubSkin.isOneUi() || MaktubSkin.isHyperOs() ? dp(MaktubTokens.radiusTile()) : (bottom - top) / 2f;
        canvas.drawRoundRect(left, top, right, bottom, r, r, paint);
    }
}
