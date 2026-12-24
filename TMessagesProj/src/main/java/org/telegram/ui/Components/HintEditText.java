/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.TextPaint;
import android.util.TypedValue;

import org.telegram.ui.ActionBar.Theme;

public class HintEditText extends EditTextBoldCursor {
    protected TextPaint hintPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private String hintText;

    public HintEditText(Context context) {
        super(context);
        hintPaint.setColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText));
    }

    @Override
    public void setTextSize(int unit, float size) {
        super.setTextSize(unit, size);

        hintPaint.setTextSize(TypedValue.applyDimension(unit, size, getResources().getDisplayMetrics()));
    }

    public String getHintText() {
        return hintText;
    }

    public void setHintText(String value) {
        hintText = value;
        onTextChange();
        setText(getText());
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        onTextChange();
    }

    public void onTextChange() {
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final Layout layout = getLayout();
        if (hintText != null && layout != null && length() < hintText.length()) {
            final int color = hintPaint.getColor();
            // the same typeface, size and spacing as the text it continues
            hintPaint.set(getPaint());
            hintPaint.setColor(color);

            final int typed = length();
            final int line = layout.getLineForOffset(typed);
            final float left = getCompoundPaddingLeft();
            final float baseline = getBaseline() + layout.getLineBaseline(line) - layout.getLineBaseline(0);
            for (int a = 0; a < hintText.length(); a++) {
                if (a < typed && !shouldDrawBehindText(a)) {
                    continue;
                }
                final float x = characterX(a, typed, left, layout::getPrimaryHorizontal, (start, end) -> hintPaint.measureText(hintText, start, end));
                canvas.save();
                onPreDrawHintCharacter(a, canvas, x, baseline);
                canvas.drawText(hintText, a, a + 1, x, baseline, hintPaint);
                canvas.restore();
                hintPaint.setColor(color);
            }
        }
        super.onDraw(canvas);
    }

    interface CaretPosition {
        float at(int offset);
    }

    interface HintWidth {
        float between(int start, int end);
    }

    /**
     * Left edge of a character of the hint: under the typed characters where the text has them, after them in a row that begins
     * exactly where the text ends.
     */
    static float characterX(int index, int typed, float textLeft, CaretPosition caret, HintWidth hint) {
        if (index <= typed) {
            return textLeft + caret.at(index);
        }
        return textLeft + caret.at(typed) + hint.between(typed, index);
    }

    protected boolean shouldDrawBehindText(int index) {
        return false;
    }

    protected void onPreDrawHintCharacter(int index, Canvas canvas, float pivotX, float pivotY) {}
}
