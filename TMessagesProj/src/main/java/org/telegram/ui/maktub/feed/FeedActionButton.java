package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.OvershootInterpolator;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.Emoji;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.maktub.MaktubTokens;

/** A 56dp glass square of a page's right column: an icon and, under it, a number. */
final class FeedActionButton extends View {

    private final Paint background = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private String path;
    private Drawable emoji;
    private String label = "";
    private boolean dots, on, filled, loading;
    private float onProgress, pop = 1f;
    private ValueAnimator onAnimator, popAnimator;

    FeedActionButton(Context context, String path) {
        super(context);
        this.path = path;
        this.dots = path == null;
        text.setTextSize(dp(12));
        text.setTypeface(FeedStyle.semibold());
        text.setColor(FeedStyle.TEXT);
        text.setTextAlign(Paint.Align.CENTER);
        ScaleStateListAnimator.apply(this, 0.1f, 1.5f);
        setClickable(true);
    }

    void setIcon(String path) {
        this.path = path;
        emoji = null;
        invalidate();
    }

    void setEmoji(String value) {
        emoji = Emoji.getEmojiDrawable(value);
        if (emoji == null) path = FeedStyle.HEART;
        invalidate();
    }

    void setLabel(String label) {
        if (TextUtils.equals(this.label, label)) return;
        this.label = label;
        invalidate();
    }

    /** {@code fillBackground}: the chosen reaction turns blue; a saved post only fills its icon. */
    void setOn(boolean on, boolean fillBackground, boolean animated) {
        filled = on;
        final boolean value = on && fillBackground;
        if (this.on != value) {
            this.on = value;
            if (onAnimator != null) onAnimator.cancel();
            if (animated && !FeedStyle.reducedMotion()) {
                onAnimator = ValueAnimator.ofFloat(onProgress, value ? 1f : 0f);
                onAnimator.addUpdateListener(a -> {
                    onProgress = (float) a.getAnimatedValue();
                    invalidate();
                });
                onAnimator.setDuration(180);
                onAnimator.start();
            } else {
                onProgress = value ? 1f : 0f;
            }
        }
        invalidate();
    }

    /** A ring turns in place of the icon until what the tap asked for is there. */
    void setLoading(boolean loading) {
        if (this.loading == loading) return;
        this.loading = loading;
        invalidate();
    }

    void pop() {
        if (FeedStyle.reducedMotion()) return;
        if (popAnimator != null) popAnimator.cancel();
        popAnimator = ValueAnimator.ofFloat(0.5f, 1f);
        popAnimator.setInterpolator(new OvershootInterpolator(3.2f));
        popAnimator.setDuration(420);
        popAnimator.addUpdateListener(a -> {
            pop = (float) a.getAnimatedValue();
            invalidate();
        });
        popAnimator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(dp(56), dp(56));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float w = getWidth(), h = getHeight(), r = dp(FeedStyle.actionRadius());
        rect.set(0, 0, w, h);
        background.setStyle(Paint.Style.FILL);
        background.setColor(ColorUtils.blendARGB(FeedStyle.GLASS, MaktubTokens.color(MaktubTokens.FILL, false), onProgress));
        canvas.drawRoundRect(rect, r, r, background);
        if (FeedStyle.hasRim()) {
            final float half = dp(1) / 2f;
            rect.inset(half, half);
            background.setStyle(Paint.Style.STROKE);
            background.setStrokeWidth(dp(1));
            background.setColor(FeedStyle.GLASS_RIM);
            canvas.drawRoundRect(rect, r - half, r - half, background);
        }
        final boolean labelled = !TextUtils.isEmpty(label);
        final float size = dp(24), top = labelled ? dp(8) : (h - size) / 2f;
        canvas.save();
        canvas.scale(pop, pop, w / 2f, top + size / 2f);
        if (loading) {
            final float ring = size / 2f - dp(3), cy = top + size / 2f;
            icon.setStyle(Paint.Style.STROKE);
            icon.setStrokeWidth(dp(2));
            icon.setStrokeCap(Paint.Cap.ROUND);
            icon.setColor(FeedStyle.TEXT);
            rect.set(w / 2f - ring, cy - ring, w / 2f + ring, cy + ring);
            canvas.drawArc(rect, FeedStyle.reducedMotion() ? -90 : (android.os.SystemClock.uptimeMillis() % 1000) * 0.36f, 250, false, icon);
            if (!FeedStyle.reducedMotion()) postInvalidateOnAnimation();
        } else if (dots) {
            icon.setStyle(Paint.Style.FILL);
            icon.setColor(FeedStyle.TEXT);
            for (int i = -1; i <= 1; i++) canvas.drawCircle(w / 2f + i * dp(6.5f), h / 2f, dp(1.9f), icon);
        } else if (emoji != null) {
            emoji.setBounds((int) (w / 2f - dp(12)), (int) top, (int) (w / 2f + dp(12)), (int) (top + size));
            emoji.draw(canvas);
        } else {
            FeedStyle.drawIcon(canvas, path, (w - size) / 2f, top, size, FeedStyle.TEXT, filled && FeedStyle.fillable(path), 1.9f, icon);
        }
        canvas.restore();
        if (labelled) canvas.drawText(label, w / 2f, top + size + dp(13), text);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
        info.setSelected(filled);
    }
}
