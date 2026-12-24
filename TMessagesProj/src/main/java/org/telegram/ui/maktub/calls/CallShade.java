package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Darkens the top or the bottom of a video under white controls (One UI, HyperOS); the default skin uses pills instead. */
public class CallShade extends Drawable {

    public static final int TOP_HEIGHT = 370, BOTTOM_HEIGHT = 422;
    private static final int COLOR = 0x0C1422;

    private final boolean top;
    private final Paint paint = new Paint();

    public CallShade(boolean top) {
        this.top = top;
    }

    private static int shade(float alpha) {
        return (Math.round(alpha * 255) << 24) | COLOR;
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        if (top) {
            final float h = dp(TOP_HEIGHT);
            final float max = CallStyle.dark() ? .52f : .62f;
            paint.setShader(new LinearGradient(0, bounds.top, 0, bounds.top + h,
                new int[] {shade(max), shade(max - .05f), shade(.42f), shade(.18f), shade(.05f), shade(0)},
                new float[] {0, 170 / 370f, 215 / 370f, 275 / 370f, 330 / 370f, 1}, Shader.TileMode.CLAMP));
        } else {
            paint.setShader(new LinearGradient(0, bounds.bottom - dp(BOTTOM_HEIGHT), 0, bounds.bottom - dp(192), shade(0), shade(.62f), Shader.TileMode.CLAMP));
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (CallStyle.isGrid()) {
            canvas.drawRect(getBounds(), paint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
