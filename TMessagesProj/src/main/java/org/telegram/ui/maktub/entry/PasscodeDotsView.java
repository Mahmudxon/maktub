package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.HapticFeedbackConstants;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubTokens;

/** Four rings that fill up as the PIN is typed. The last digit shows for a moment in place of its ring, as in Telegram. */
public class PasscodeDotsView extends View {

    private static final int COUNT = 4;
    private static final long DIGIT_TIME = 1500;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final StringBuilder text = new StringBuilder(COUNT);
    private final AnimatedFloat[] filled = new AnimatedFloat[COUNT];
    private final AnimatedFloat[] shown = new AnimatedFloat[COUNT];
    private final String[] digits = new String[COUNT];
    private int digitAt = -1;
    private final Runnable hideDigit = () -> {
        digitAt = -1;
        invalidate();
    };

    public PasscodeDotsView(Context context) {
        super(context);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(24));
        textPaint.setTypeface(MaktubFonts.weight(600));
        for (int i = 0; i < COUNT; i++) {
            filled[i] = new AnimatedFloat(this, 0, 150, CubicBezierInterpolator.EASE_OUT);
            shown[i] = new AnimatedFloat(this, 0, 150, CubicBezierInterpolator.EASE_OUT);
        }
    }

    public static int heightDp() {
        return 32;
    }

    public void appendCharacter(String c) {
        if (text.length() == COUNT) {
            return;
        }
        haptic();
        digitAt = text.length();
        digits[digitAt] = c;
        text.append(c);
        AndroidUtilities.cancelRunOnUIThread(hideDigit);
        AndroidUtilities.runOnUIThread(hideDigit, DIGIT_TIME);
        invalidate();
    }

    public boolean eraseLastCharacter() {
        if (text.length() == 0) {
            return false;
        }
        haptic();
        text.setLength(text.length() - 1);
        AndroidUtilities.cancelRunOnUIThread(hideDigit);
        hideDigit.run();
        return true;
    }

    public void eraseAllCharacters(boolean animated) {
        text.setLength(0);
        AndroidUtilities.cancelRunOnUIThread(hideDigit);
        hideDigit.run();
        if (!animated) {
            for (int i = 0; i < COUNT; i++) {
                filled[i].set(0, true);
                shown[i].set(0, true);
            }
        }
    }

    public String getString() {
        return text.toString();
    }

    public int length() {
        return text.length();
    }

    private void haptic() {
        try {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        } catch (Exception ignore) {}
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        AndroidUtilities.cancelRunOnUIThread(hideDigit);
        digitAt = -1;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float size = dpf2(EntryStyle.pick(14, 14, 13)), step = size + dp(EntryStyle.pick(16, 16, 22)), stroke = dpf2(EntryStyle.pick(2f, 2f, 1.5f));
        final int ring = MaktubTokens.color(EntryStyle.pick(MaktubTokens.ON_SURFACE_VARIANT, MaktubTokens.ON_SURFACE_VARIANT, MaktubTokens.ON_SURFACE));
        final int fill = MaktubTokens.color(EntryStyle.pick(MaktubTokens.FILL, MaktubTokens.FILL, MaktubTokens.ON_SURFACE));
        final float cy = getHeight() / 2f;
        for (int i = 0; i < COUNT; i++) {
            final float cx = getWidth() / 2f + (i - (COUNT - 1) / 2f) * step;
            final float digit = shown[i].set(i == digitAt ? 1 : 0), full = filled[i].set(i < text.length() ? 1 : 0);
            if (digit < 1) {
                final float scale = 1f - digit;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(ring, fill, full));
                canvas.drawCircle(cx, cy, (size - stroke) / 2f * scale, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fill);
                canvas.drawCircle(cx, cy, size / 2f * full * scale, paint);
            }
            if (digit > 0 && digits[i] != null) {
                textPaint.setColor(MaktubTokens.color(MaktubTokens.ON_SURFACE));
                textPaint.setAlpha((int) (textPaint.getAlpha() * digit));
                canvas.save();
                canvas.scale(.6f + .4f * digit, .6f + .4f * digit, cx, cy);
                canvas.drawText(digits[i], cx, cy - (textPaint.ascent() + textPaint.descent()) / 2f, textPaint);
                canvas.restore();
            }
        }
    }
}
