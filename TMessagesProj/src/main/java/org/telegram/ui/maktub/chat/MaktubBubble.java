package org.telegram.ui.maktub.chat;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.MessageDrawable;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * Message bubble of the design. The bounds mean the same as for the stock one: 2 dp of padding, 8 dp on the tail side of
 * a text bubble. Only the default skin has a tail; One UI bubbles are round everywhere, HyperOS ones always have the
 * small corner at the bottom of their own side. Paths are built again only when the size or the corners change.
 */
public class MaktubBubble extends MessageDrawable {

    /** The radius set in the app until the user moves its slider. */
    private static final int STOCK_RADIUS = 17;

    /** Bubble radius, dp: the skin's one, or what the user picked in the settings. */
    public static int radius() {
        return SharedConfig.bubbleRadius == STOCK_RADIUS ? MaktubTokens.radiusBubble() : SharedConfig.bubbleRadius;
    }

    /** Radius of the corner next to a neighbour, dp. */
    public static int nearRadius() {
        return Math.min(MaktubTokens.radiusBubbleSmall(), radius());
    }

    /** Text bubbles of the design leave more room on the other side than the stock ones, px. */
    public static int extraTextGap(int parentWidth) {
        final int gap = MaktubSkin.isOneUi() ? 74 : 56;
        return Math.min(AndroidUtilities.dp(gap), (int) (parentWidth * gap / 412f));
    }

    /** Reply block: only the default skin has the line at its side. */
    public static boolean replyLine() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT;
    }

    public static float replyRadius() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? 6 : 14;
    }

    /** The cache of one cell; also knows for which corners the path was made. */
    public static class Params extends PathDrawParams {
        private int key = -1;
        private final Rect bounds = new Rect();
    }

    private final boolean out, media;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ownPath = new Path();
    private final RectF rect = new RectF();
    private final float[] radii = new float[8];

    private boolean topNear, bottomNear, buttonsBelow;
    private int alpha = 255;
    private int roundRadius;
    private float rounding;
    private PathDrawParams params;

    public MaktubBubble(int type, boolean out, boolean selected, Theme.ResourcesProvider resourcesProvider) {
        super(type, out, selected, resourcesProvider);
        this.out = out;
        this.media = type == TYPE_MEDIA;
    }

    @Override
    public void setTop(int top, int backgroundWidth, int backgroundHeight, int heightOffset, int blurredViewTopOffset, int blurredViewBottomOffset, boolean topNear, boolean bottomNear) {
        super.setTop(top, backgroundWidth, backgroundHeight, heightOffset, blurredViewTopOffset, blurredViewBottomOffset, topNear, bottomNear);
        this.topNear = topNear;
        this.bottomNear = bottomNear;
    }

    @Override
    public void setTopBottomNear(boolean topNear, boolean bottomNear) {
        super.setTopBottomNear(topNear, bottomNear);
        this.topNear = topNear;
        this.bottomNear = bottomNear;
    }

    @Override
    public void setBotButtonsBottom(boolean botButtonsBottom) {
        super.setBotButtonsBottom(botButtonsBottom);
        buttonsBelow = botButtonsBottom;
    }

    @Override
    public void setRoundRadius(int radius) {
        super.setRoundRadius(radius);
        roundRadius = radius;
    }

    @Override
    public void setRoundingRadius(float rounding) {
        super.setRoundingRadius(rounding);
        this.rounding = rounding;
    }

    @Override
    public void setAlpha(int alpha) {
        this.alpha = alpha;
        paint.setAlpha(alpha);
    }

    @Override
    public Drawable getShadowDrawable() {
        return null;
    }

    @Override
    public Drawable getBackgroundDrawable() {
        return this;
    }

    @Override
    public void drawCached(Canvas canvas, PathDrawParams params, Paint paintToUse) {
        this.params = params;
        if (crossfadeFromDrawable != null) {
            crossfadeFromDrawable.drawCached(canvas, params, paintToUse);
        }
        draw(canvas, paintToUse);
        this.params = null;
    }

    @Override
    public void draw(Canvas canvas, Paint paintToUse) {
        final Path path = path(params);
        if (paintToUse != null) {
            canvas.drawPath(path, paintToUse);
            return;
        }
        if (getGradientShader() != null) {
            getMatrix().reset();
            applyMatrixScale();
            getMatrix().postTranslate(0, -getTopY());
            getGradientShader().setLocalMatrix(getMatrix());
            paint.setAlpha(alpha);
            canvas.drawPath(path, paint);
            if (isSelected) {
                setFill(getColor(Theme.key_chat_outBubbleGradientSelectedOverlay));
                canvas.drawPath(path, fill);
            }
            return;
        }
        if (paint.getStyle() != Paint.Style.FILL) {
            canvas.drawPath(path, paint);
            return;
        }
        if (overrideColor != null) {
            setFill(overrideColor);
        } else if (out) {
            setFill(getColor(isSelected ? Theme.key_chat_outBubbleSelected : Theme.key_chat_outBubble));
        } else {
            setFill(getColor(isSelected ? Theme.key_chat_inBubbleSelected : Theme.key_chat_inBubble));
        }
        canvas.drawPath(path, fill);
    }

    private void setFill(int color) {
        fill.setColor(ColorUtils.setAlphaComponent(color, Color.alpha(color) * alpha / 255));
    }

    @Override
    public Path makePath() {
        return path(params);
    }

    @Override
    public Path makePath(PathDrawParams params) {
        return path(params);
    }

    private Path path(PathDrawParams params) {
        final Rect b = getBounds();
        if (!(params instanceof Params)) {
            final Path path = params != null ? params.getPath() : ownPath;
            build(path, b);
            return path;
        }
        final Params p = (Params) params;
        final int key = (topNear ? 1 : 0) | (bottomNear ? 2 : 0) | (buttonsBelow ? 4 : 0) | (media ? 8 : 0) | (out ? 16 : 0) | radius() << 5;
        final boolean plain = roundRadius == 0 && rounding == 0;
        if (!plain || p.key != key || !p.bounds.equals(b)) {
            build(p.getPath(), b);
            p.key = plain ? key : -1;
            p.bounds.set(b);
        }
        return p.getPath();
    }

    private void build(Path path, Rect b) {
        final int padding = AndroidUtilities.dp(2);
        final int side = media ? padding : AndroidUtilities.dp(8);
        rect.set(b.left + (out ? padding : side), b.top + padding, b.right - (out ? side : padding), b.bottom - padding);
        path.rewind();

        final float max = Math.max(0, Math.min(rect.width(), rect.height()) / 2f);
        float far = Math.min(max, AndroidUtilities.dp(radius()));
        float near = Math.min(max, AndroidUtilities.dp(nearRadius()));
        if (roundRadius != 0) {
            far = near = Math.min(max, roundRadius);
        } else if (rounding > 0) {
            far = AndroidUtilities.lerp(far, max, rounding);
            near = AndroidUtilities.lerp(near, max, rounding);
        }
        final boolean tail = !media && !buttonsBelow && roundRadius == 0 && rounding == 0 && MaktubSkin.current() == MaktubSkin.DEFAULT;
        final float ownTop = topNear ? near : far;
        final float ownBottom = tail ? 0 : bottomNear || buttonsBelow || MaktubSkin.isHyperOs() ? near : far;
        final float otherBottom = buttonsBelow ? near : far;
        corner(0, out ? far : ownTop);
        corner(1, out ? ownTop : far);
        corner(2, out ? ownBottom : otherBottom);
        corner(3, out ? otherBottom : ownBottom);

        if (!tail) {
            path.addRoundRect(rect, radii, Path.Direction.CW);
            return;
        }
        // the design's tail, 5 x 17 dp, grows out of the straight corner
        final float s = out ? 1 : -1, x = out ? rect.right : rect.left, y = rect.bottom, d = AndroidUtilities.density;
        final float l = rect.left, t = rect.top, r = rect.right;
        final float o = out ? l : r;
        path.moveTo(x, y - Math.min(16 * d, Math.max(0, rect.height() - ownTop)));
        path.cubicTo(x, y - 8 * d, x + s * d, y - 3 * d, x + s * 5 * d, y);
        path.lineTo(o + s * otherBottom, y);
        arc(path, out ? l : r - 2 * otherBottom, y - 2 * otherBottom, otherBottom, 90, out ? 90 : -90);
        path.lineTo(o, t + far);
        arc(path, out ? l : r - 2 * far, t, far, out ? 180 : 0, out ? 90 : -90);
        path.lineTo(x - s * ownTop, t);
        arc(path, out ? r - 2 * ownTop : l, t, ownTop, 270, out ? 90 : -90);
        path.close();
    }

    private void corner(int i, float radius) {
        radii[i * 2] = radii[i * 2 + 1] = radius;
    }

    private void arc(Path path, float left, float top, float radius, float start, float sweep) {
        if (radius > 0) {
            path.arcTo(left, top, left + 2 * radius, top + 2 * radius, start, sweep, false);
        }
    }
}
