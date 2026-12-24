package org.telegram.ui.maktub.group;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** The link sign: big over the explanation of invite links and small in their rows. */
public class MaktubLinkIcon extends View {

    public static final String LINK = "M10 14a4 4 0 0 0 5.7 0l3 -3A4 4 0 0 0 13 5.3l-1 1M14 10a4 4 0 0 0 -5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1 -1";
    public static final String LINK_OFF = LINK + "M4 4l16 16";

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Drawable icon;
    private int iconColor;

    public MaktubLinkIcon(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int size = dp(MaktubSkin.isOneUi() ? 60 : MaktubSkin.isHyperOs() ? 64 : 96);
        setMeasuredDimension(size, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final boolean dark = Theme.isCurrentThemeDark();
        final int color;
        final float iconSize;
        if (MaktubSkin.isOneUi()) {
            color = MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark);
            iconSize = 60;
        } else if (MaktubSkin.isHyperOs()) {
            if (paint.getShader() == null) {
                paint.setShader(new LinearGradient(getWidth() * .3f, 0, getWidth() * .7f, getHeight() * .85f, 0xFF4C93FF, MaktubTokens.color(MaktubTokens.FILL, false), Shader.TileMode.CLAMP));
            }
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), dpf2(19), dpf2(19), paint);
            color = 0xFFFFFFFF;
            iconSize = 30;
        } else {
            paint.setColor(MaktubTokens.color(MaktubTokens.PRIMARY_CONTAINER, dark));
            canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, getWidth() / 2f, paint);
            color = MaktubTokens.color(MaktubTokens.ON_PRIMARY_CONTAINER, dark);
            iconSize = 44;
        }
        if (icon == null || iconColor != color) {
            iconColor = color;
            icon = MaktubIcons.create(LINK, iconSize, MaktubSkin.isOneUi() ? 3.2f : MaktubSkin.isHyperOs() ? 2.2f : 3.3f, color);
        }
        final int half = dp(iconSize) / 2;
        icon.setBounds(getWidth() / 2 - half, getHeight() / 2 - half, getWidth() / 2 + half, getHeight() / 2 + half);
        icon.draw(canvas);
    }
}
