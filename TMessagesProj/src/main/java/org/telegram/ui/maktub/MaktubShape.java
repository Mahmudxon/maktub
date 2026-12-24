package org.telegram.ui.maktub;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.messenger.R;

/**
 * Backgrounds of sheets, menus and dialogs with the skin's corners. They stand in for Telegram's nine-patches: white,
 * tinted by a MULTIPLY color filter, with the same padding around the shape for its shadow, so no layout moves.
 */
public final class MaktubShape extends Drawable {

    private final float topRadius, bottomRadius;
    private final Rect padding;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    private MaktubShape(float topRadius, float bottomRadius, Rect padding, float shadowRadius, int shadowColor) {
        this.topRadius = topRadius;
        this.bottomRadius = bottomRadius;
        this.padding = padding;
        paint.setColor(0xFFFFFFFF);
        shadowPaint.setColor(0xFFFFFFFF);
        if (shadowRadius > 0) {
            shadowPaint.setShadowLayer(shadowRadius, 0, shadowRadius / 4f, shadowColor);
        }
    }

    private Paint handlePaint;

    /** The short bar at the top of a sheet. */
    public void setHandle(int color) {
        handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        handlePaint.setColor(color);
        invalidateSelf();
    }

    private static Rect paddingOf(Context context, int resId) {
        final Rect padding = new Rect();
        context.getResources().getDrawable(resId).getPadding(padding);
        return padding;
    }

    /** Instead of {@code R.drawable.sheet_shadow_round}: round at the top only. */
    public static Drawable sheet(Context context) {
        return new MaktubShape(dp(MaktubTokens.radiusSheet()), 0, paddingOf(context, R.drawable.sheet_shadow_round), 0, 0);
    }

    /** A sheet that stands apart from the edges of the screen (One UI): round on all sides. */
    public static Drawable floatingSheet(Context context) {
        return new MaktubShape(dp(MaktubTokens.radiusSheet()), dp(MaktubTokens.radiusSheet()), paddingOf(context, R.drawable.sheet_shadow_round), 0, 0);
    }

    /** Instead of {@code R.drawable.popup_fixed_alert2}. */
    public static Drawable popup(Context context) {
        final float radius = dp(MaktubTokens.radiusMenu());
        return new MaktubShape(radius, radius, paddingOf(context, R.drawable.popup_fixed_alert2), dp(6), 0x38000A14);
    }

    /** Instead of {@code R.drawable.popup_fixed_alert4}. */
    public static Drawable dialog(Context context) {
        final float radius = dp(MaktubTokens.radiusDialog());
        return new MaktubShape(radius, radius, paddingOf(context, R.drawable.popup_fixed_alert4), dp(6), 0x30000A14);
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        rect.set(bounds.left + padding.left, bounds.top + padding.top, bounds.right - padding.right, bounds.bottom - padding.bottom);
        path.rewind();
        if (rect.width() <= 0 || rect.height() <= 0) {
            return;
        }
        final float max = Math.min(rect.width(), rect.height()) / 2f;
        final float t = Math.min(topRadius, bottomRadius > 0 ? max : Math.min(rect.width() / 2f, rect.height())), b = Math.min(bottomRadius, max);
        path.addRoundRect(rect, new float[] {t, t, t, t, b, b, b, b}, Path.Direction.CW);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (path.isEmpty()) {
            return;
        }
        if (shadowPaint.getShadowLayerRadius() > 0 && paint.getAlpha() == 0xFF) {
            canvas.drawPath(path, shadowPaint);
        }
        canvas.drawPath(path, paint);
        if (handlePaint != null) {
            final float half = dp(MaktubSkin.isOneUi() ? 18 : MaktubSkin.isHyperOs() ? 20 : 16), top = rect.top + dp(10);
            canvas.drawRoundRect(rect.centerX() - half, top, rect.centerX() + half, top + dp(4), dp(2), dp(2), handlePaint);
        }
    }

    @Override
    public boolean getPadding(@NonNull Rect padding) {
        padding.set(this.padding);
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return paint.getAlpha();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public ColorFilter getColorFilter() {
        return paint.getColorFilter();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
