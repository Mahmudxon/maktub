package org.telegram.ui.maktub.chat;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** The attach icon that turns into the arrow of a folded input bar. */
public final class MaktubFoldIcon extends Drawable {

    private final Drawable attach, arrow;
    private float progress;
    private int alpha = 255;

    public MaktubFoldIcon(Drawable attach, Drawable arrow) {
        this.attach = attach;
        this.arrow = arrow;
    }

    public void setProgress(float progress) {
        if (this.progress != progress) {
            this.progress = progress;
            invalidateSelf();
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        draw(canvas, attach, 1f - progress, 90 * progress);
        draw(canvas, arrow, progress, 0);
    }

    private void draw(Canvas canvas, Drawable icon, float visible, float degrees) {
        if (visible <= 0) return;
        final Rect b = getBounds();
        final float scale = 0.6f + 0.4f * visible;
        canvas.save();
        canvas.rotate(degrees, b.exactCenterX(), b.exactCenterY());
        canvas.scale(scale, scale, b.exactCenterX(), b.exactCenterY());
        icon.setAlpha(Math.round(alpha * visible));
        icon.draw(canvas);
        canvas.restore();
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        attach.setBounds(bounds);
        arrow.setBounds(bounds);
    }

    @Override
    public int getIntrinsicWidth() {
        return attach.getIntrinsicWidth();
    }

    @Override
    public int getIntrinsicHeight() {
        return attach.getIntrinsicHeight();
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        attach.setColorFilter(colorFilter);
        arrow.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
