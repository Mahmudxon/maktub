package org.telegram.ui.maktub.group;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.SlideChooseView;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** One of a few short options in a card: a track with a thumb under the chosen one. Has the calls of {@link SlideChooseView}. */
public class MaktubSegmentsView extends View implements Theme.Colorable {

    private static final int INSET = 12, THUMB_INSET = 4;

    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AnimatedFloat position = new AnimatedFloat(this, 0, 220, CubicBezierInterpolator.EASE_OUT_QUINT);
    private CharSequence[] options = {};
    private int selected;
    private boolean jump = true;
    private SlideChooseView.Callback callback;

    public MaktubSegmentsView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        textPaint.setTextSize(dp(MaktubSkin.current() == MaktubSkin.DEFAULT ? 14 : 15));
        textPaint.setTypeface(MaktubFonts.weight(MaktubSkin.isHyperOs() ? 500 : 600));
        setFocusable(true);
    }

    public void setCallback(SlideChooseView.Callback callback) {
        this.callback = callback;
    }

    public void setOptions(int selected, CharSequence... options) {
        jump = this.options.length != options.length;
        this.options = options;
        this.selected = Math.max(0, Math.min(options.length - 1, selected));
        invalidate();
    }

    public int getSelectedIndex() {
        return selected;
    }

    private static int trackHeight() {
        return MaktubSkin.current() == MaktubSkin.DEFAULT ? 52 : 48;
    }

    private void choose(int index) {
        if (index < 0 || index >= options.length || index == selected) {
            return;
        }
        selected = index;
        try {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        } catch (Exception ignore) {
        }
        invalidate();
        if (callback != null) {
            callback.onOptionSelected(index);
        }
    }

    private int indexAt(float x) {
        final float width = getWidth() - dp(INSET + THUMB_INSET) * 2;
        final int index = Math.max(0, Math.min(options.length - 1, (int) ((x - dp(INSET + THUMB_INSET)) / width * options.length)));
        return LocaleController.isRTL ? options.length - 1 - index : index;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (options.length == 0) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return true;
            case MotionEvent.ACTION_MOVE:
                return true;
            case MotionEvent.ACTION_UP:
                choose(indexAt(event.getX()));
                return true;
        }
        return true;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), dp(trackHeight() + INSET * 2));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (options.length == 0) {
            return;
        }
        final boolean dark = MaktubRows.isDark(resourcesProvider);
        final boolean filled = MaktubSkin.current() == MaktubSkin.DEFAULT;
        final float trackRadius = dpf2(MaktubSkin.isHyperOs() ? 15 : trackHeight() / 2f);
        final float thumbRadius = dpf2(MaktubSkin.isHyperOs() ? 11 : trackHeight() / 2f - THUMB_INSET);
        rect.set(dp(INSET), dp(INSET), getWidth() - dp(INSET), getHeight() - dp(INSET));
        paint.setColor(MaktubTokens.color(MaktubTokens.FIELD, dark));
        canvas.drawRoundRect(rect, trackRadius, trackRadius, paint);

        rect.inset(dp(THUMB_INSET), dp(THUMB_INSET));
        final float left = rect.left, step = rect.width() / options.length;
        final float at = position.set(LocaleController.isRTL ? options.length - 1 - selected : selected, jump);
        jump = false;
        rect.left = left + step * at;
        rect.right = rect.left + step;
        paint.setColor(MaktubTokens.color(filled ? MaktubTokens.FILL : MaktubTokens.THUMB, dark));
        paint.setShadowLayer(dpf2(1.5f), 0, dpf2(1), filled ? 0x4D000C1E : 0x24000C1E);
        canvas.drawRoundRect(rect, thumbRadius, thumbRadius, paint);
        paint.clearShadowLayer();

        final float baseline = getHeight() / 2f - (textPaint.ascent() + textPaint.descent()) / 2f;
        for (int i = 0; i < options.length; i++) {
            final int place = LocaleController.isRTL ? options.length - 1 - i : i;
            final float on = Math.max(0, 1 - Math.abs(place - at));
            textPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(
                MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT, dark),
                MaktubTokens.color(filled ? MaktubTokens.ON_FILL : MaktubTokens.ON_SURFACE, dark), on));
            final CharSequence text = TextUtils.ellipsize(options[i], textPaint, step - dp(6), TextUtils.TruncateAt.END);
            canvas.drawText(text, 0, text.length(), left + step * (place + .5f) - textPaint.measureText(text, 0, text.length()) / 2f, baseline, textPaint);
        }
    }

    @Override
    public void updateColors() {
        invalidate();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(SeekBar.class.getName());
        if (selected < options.length) {
            info.setText(options[selected]);
        }
        if (selected > 0) {
            info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        }
        if (selected < options.length - 1) {
            info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD || action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            choose(selected + (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1));
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }
}
