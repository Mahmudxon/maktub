package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ToggleButton;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;

/** One button of the call screen. One UI writes its name below. */
public class CallButton extends View {

    public enum Type { SPEAKER, BLUETOOTH, VIDEO, CAMERA, MICRO, ADD, MINIMIZE, END }

    public int animationDelay;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AnimatedFloat activeAnimated = new AnimatedFloat(this, 0, 200, CubicBezierInterpolator.DEFAULT);
    private final AnimatedFloat enabledAnimated = new AnimatedFloat(this, 0, 200, CubicBezierInterpolator.DEFAULT);

    private Type type;
    private boolean selected, active, video, plain;
    private final float size;
    private Drawable icon;
    private String label;

    /** {@code size}: diameter in dp. */
    public CallButton(Context context, float size) {
        super(context);
        this.size = size;
        textPaint.setTypeface(MaktubFonts.weight(500));
        textPaint.setTextSize(dp(14));
        textPaint.setTextAlign(Paint.Align.CENTER);
        ScaleStateListAnimator.apply(this, .06f, 1.2f);
        setClickable(true);
    }

    public boolean hasLabel() {
        return MaktubSkin.isOneUi() && type != Type.END && size > 60;
    }

    /** Without a background: over a plain page. */
    public void setPlain(boolean plain) {
        if (this.plain != plain) {
            this.plain = plain;
            invalidate();
        }
    }

    /** Over a camera picture. */
    public void setVideo(boolean video) {
        this.video = video;
        invalidate();
    }

    public void setType(Type type, boolean selected) {
        setType(type, selected, false);
    }

    /** {@code selected} as in Telegram: the microphone is off, the camera is off, the speaker is on. */
    public void setType(Type type, boolean selected, boolean fast) {
        if (getVisibility() != VISIBLE) {
            setVisibility(VISIBLE);
        }
        if (this.type == type && this.selected == selected) {
            return;
        }
        final boolean first = this.type == null;
        this.type = type;
        this.selected = selected;
        final String path;
        final int name;
        int description = 0;
        active = false;
        switch (type) {
            case SPEAKER:
                path = CallStyle.ICON_SPEAKER;
                name = R.string.VoipSpeaker;
                active = selected;
                break;
            case BLUETOOTH:
                path = CallStyle.ICON_BLUETOOTH;
                name = R.string.VoipAudioRoutingBluetooth;
                active = true;
                break;
            case VIDEO:
                path = CallStyle.ICON_VIDEO;
                name = R.string.MaktubCallVideo;
                description = selected ? R.string.VoipStartVideo : R.string.VoipStopVideo;
                active = !selected;
                break;
            case CAMERA:
                path = CallStyle.ICON_FLIP;
                name = R.string.VoipFlip;
                break;
            case MICRO:
                path = selected ? CallStyle.ICON_MIC_OFF : CallStyle.ICON_MIC;
                name = R.string.VoipMute;
                description = selected ? R.string.VoipUnmute : R.string.VoipMute;
                active = selected;
                break;
            case ADD:
                path = CallStyle.ICON_ADD;
                name = R.string.MaktubCallAdd;
                break;
            case MINIMIZE:
                path = CallStyle.ICON_MINIMIZE;
                name = R.string.MaktubCallMinimize;
                break;
            default:
                path = CallStyle.ICON_END;
                name = R.string.VoipEndCall2;
                break;
        }
        final float iconSize = type == Type.END ? size * .475f : size < 60 ? 24 : 28;
        icon = MaktubIcons.create(path, iconSize, type == Type.END ? 0 : 1.9f, 0xFFFFFFFF);
        label = LocaleController.getString(name);
        setContentDescription(description == 0 ? label : LocaleController.getString(description));
        if (first || fast) {
            activeAnimated.set(active, true);
        }
        requestLayout();
        invalidate();
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final boolean label = hasLabel();
        setMeasuredDimension(dp(label ? 104 : size), dp(size + (label ? 26 : 0)));
        setPivotX(getMeasuredWidth() / 2f);
        setPivotY(dpf2(size) / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (icon == null) {
            return;
        }
        final float alpha = .4f + .6f * enabledAnimated.set(isEnabled());
        final float on = activeAnimated.set(active);
        final float s = dpf2(size), left = (getWidth() - s) / 2f;
        final boolean end = type == Type.END;
        rect.set(left, 0, left + s, s);
        final float radius = MaktubSkin.isOneUi() && !end && size > 60 ? dp(26) : s / 2f;
        int background = end ? CallStyle.end() : ColorUtils.blendARGB(CallStyle.tile(video), CallStyle.active(), on);
        if (plain && !end) {
            background = ColorUtils.setAlphaComponent(background, (int) ((background >>> 24) * on));
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(background);
        paint.setAlpha((int) (paint.getAlpha() * alpha));
        if (!CallStyle.isGrid() && !plain) {
            paint.setShadowLayer(dp(6), 0, dp(3), 0x1A001428);
        }
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.clearShadowLayer();
        final int rim = end && MaktubSkin.isHyperOs() ? 0x38FFFFFF : CallStyle.rim(video);
        if (rim != 0 && !plain && (end || on < 1f)) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(rim);
            paint.setAlpha((int) (paint.getAlpha() * alpha * (end ? 1f : 1f - on)));
            canvas.drawCircle(rect.centerX(), rect.centerY(), s / 2f - dp(1) / 2f, paint);
        }
        final int color = end ? 0xFFFFFFFF : ColorUtils.blendARGB(CallStyle.on(video), CallStyle.onActive(), on);
        final int half = icon.getIntrinsicWidth() / 2, cx = (int) rect.centerX(), cy = (int) rect.centerY();
        icon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        icon.setAlpha((int) (255 * alpha));
        icon.setBounds(cx - half, cy - half, cx + half, cy + half);
        icon.draw(canvas);
        if (hasLabel()) {
            textPaint.setColor(CallStyle.on(video));
            textPaint.setAlpha((int) (255 * alpha));
            canvas.drawText(TextUtils.ellipsize(label, textPaint, getWidth(), TextUtils.TruncateAt.END).toString(), getWidth() / 2f, s + dp(22), textPaint);
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        final boolean toggle = type == Type.SPEAKER || type == Type.BLUETOOTH;
        info.setClassName((toggle ? ToggleButton.class : Button.class).getName());
        info.setCheckable(toggle);
        info.setChecked(toggle && active);
    }
}
