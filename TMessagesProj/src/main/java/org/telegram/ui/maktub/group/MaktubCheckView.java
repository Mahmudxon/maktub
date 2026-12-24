package org.telegram.ui.maktub.group;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** The mark of a row in a list where people are chosen: a rounded square in the default skin, a circle in the others. */
public class MaktubCheckView extends View {

    public static final int SIZE = 24;

    private final Theme.ResourcesProvider resourcesProvider;
    private final AnimatedFloat animated = new AnimatedFloat(this, 0, 180, CubicBezierInterpolator.EASE_OUT);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private boolean checked;

    public MaktubCheckView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        tick.setStyle(Paint.Style.STROKE);
        tick.setStrokeCap(Paint.Cap.ROUND);
        tick.setStrokeJoin(Paint.Join.ROUND);
        tick.setStrokeWidth(dpf2(2));
        path.moveTo(dpf2(7), dpf2(12.4f));
        path.lineTo(dpf2(10.5f), dpf2(15.7f));
        path.lineTo(dpf2(17), dpf2(8.8f));
    }

    public void setChecked(boolean value, boolean animate) {
        checked = value;
        if (!animate) {
            animated.set(value ? 1 : 0, true);
        }
        invalidate();
    }

    public boolean isChecked() {
        return checked;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : .4f);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(dp(SIZE), dp(SIZE));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float t = animated.set(checked ? 1 : 0);
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        final float inset = dpf2(1.5f);
        final float radius = MaktubSkin.current() == MaktubSkin.DEFAULT ? dpf2(7) : dpf2(11);
        if (t < 1) {
            if (MaktubSkin.isHyperOs()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(MaktubTokens.color(MaktubTokens.FIELD, dark));
            } else {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dpf2(2));
                paint.setColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark));
            }
            canvas.drawRoundRect(inset + dpf2(.5f), inset + dpf2(.5f), getWidth() - inset - dpf2(.5f), getHeight() - inset - dpf2(.5f), radius, radius, paint);
        }
        if (t > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Theme.multAlpha(MaktubTokens.color(MaktubTokens.FILL, dark), t));
            canvas.drawRoundRect(inset, inset, getWidth() - inset, getHeight() - inset, radius, radius, paint);
            tick.setColor(Theme.multAlpha(MaktubTokens.color(MaktubTokens.ON_FILL, dark), t));
            canvas.save();
            canvas.scale(.5f + .5f * t, .5f + .5f * t, getWidth() / 2f, getHeight() / 2f);
            canvas.drawPath(path, tick);
            canvas.restore();
        }
    }
}
