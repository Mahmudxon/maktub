package org.telegram.ui.maktub.chat;

import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.graphics.Canvas;
import android.graphics.Paint;

/** The live wave of a voice recording: the latest levels of the microphone, the newest at the right. */
public final class MaktubRecordWave {

    private final float[] levels = new float[96];
    private int next, count;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void reset() {
        next = count = 0;
    }

    /** @param level from 0 to 1 */
    public void push(float level) {
        levels[next] = Math.max(0f, Math.min(1f, level));
        next = (next + 1) % levels.length;
        if (count < levels.length) count++;
    }

    public void draw(Canvas canvas, float left, float right, float centerY, int color, float alpha) {
        final float width = dpf2(3), step = dpf2(6);
        paint.setColor(color);
        paint.setAlpha((int) (paint.getAlpha() * alpha));
        float x = right - width;
        for (int i = 0; i < levels.length && x >= left; i++, x -= step) {
            final float level = i < count ? levels[(next - 1 - i + 2 * levels.length) % levels.length] : 0f;
            final float half = dpf2(1.5f) + dpf2(10.5f) * level;
            canvas.drawRoundRect(x, centerY - half, x + width, centerY + half, width / 2f, width / 2f, paint);
        }
    }
}
