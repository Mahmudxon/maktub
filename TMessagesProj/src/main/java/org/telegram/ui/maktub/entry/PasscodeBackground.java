package org.telegram.ui.maktub.entry;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/** Behind the lock: a plain sheet, the page in One UI, soft spots of colour over the page gradient in HyperOS. */
public class PasscodeBackground extends Drawable {

    // colour, then centre x, y and radius x, y as shares of the page
    private static final int[] COLORS = {0x575B8CFF, 0x42A78BFA, 0x4238BDF8};
    private static final float[][] SPOTS = {{.08f, .04f, .75f, .46f}, {1f, .34f, .70f, .42f}, {.30f, 1.04f, .90f, .44f}};

    private final Drawable page = EntryStyle.page();
    private final Paint[] spots = new Paint[COLORS.length];
    private final Matrix matrix = new Matrix();

    public PasscodeBackground() {
        for (int i = 0; i < spots.length; i++) {
            spots[i] = new Paint(Paint.ANTI_ALIAS_FLAG);
            spots[i].setShader(new RadialGradient(0, 0, 1, COLORS[i], COLORS[i] & 0x00FFFFFF, Shader.TileMode.CLAMP));
        }
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (!MaktubSkin.isOneUi() && !MaktubSkin.isHyperOs()) {
            canvas.drawColor(MaktubTokens.color(MaktubTokens.SHEET));
            return;
        }
        page.setBounds(getBounds());
        page.draw(canvas);
        if (!MaktubSkin.isHyperOs()) {
            return;
        }
        final int w = getBounds().width(), h = getBounds().height();
        for (int i = spots.length - 1; i >= 0; i--) {
            final float[] s = SPOTS[i];
            matrix.setScale(w * s[2], h * s[3]);
            matrix.postTranslate(w * s[0], h * s[1]);
            spots[i].getShader().setLocalMatrix(matrix);
            canvas.drawRect(getBounds(), spots[i]);
        }
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(@Nullable ColorFilter colorFilter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
