package org.telegram.ui.maktub.calls;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import org.telegram.ui.maktub.MaktubSkin;

/** The page behind a voice call: a plain colour, a slanted gradient (One UI) or four soft lights (HyperOS). */
public class CallBackground extends View {

    /** Centre x, y and radii of the lights as parts of the width and height; then their colours by day and night. */
    private static final float[][] LIGHTS = {{.04f, 0, 1.2f, .56f}, {1.04f, .22f, 1.1f, .52f}, {-.08f, .74f, 1.2f, .58f}, {.96f, 1.04f, 1.3f, .6f}};
    private static final int[] LIGHTS_DAY = {0xFFFFC4DB, 0xFFD9CBFF, 0xFFC6DBFF, 0xFFB4CCFF};
    private static final int[] LIGHTS_NIGHT = {0xFF5B2442, 0xFF33265F, 0xFF152C5C, 0xFF12306E};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private Shader[] shaders;
    private boolean shadersDark;
    private int shadersWidth, shadersHeight;

    public CallBackground(Context context) {
        super(context);
    }

    private Shader[] shaders(int w, int h, boolean dark) {
        if (MaktubSkin.isOneUi()) {
            final double angle = Math.toRadians(168);
            final float sin = (float) Math.sin(angle), cos = (float) -Math.cos(angle);
            final float half = (Math.abs(w * sin) + Math.abs(h * cos)) / 2f;
            return new Shader[] {new LinearGradient(w / 2f - sin * half, h / 2f - cos * half, w / 2f + sin * half, h / 2f + cos * half,
                dark ? new int[] {0xFF3A1B2B, 0xFF1E1A33, 0xFF0A1224} : new int[] {0xFFFBDDE9, 0xFFEBDDF2, 0xFFD6E1F8},
                new float[] {0, dark ? .44f : .42f, 1}, Shader.TileMode.CLAMP)};
        }
        final int[] colors = dark ? LIGHTS_NIGHT : LIGHTS_DAY;
        final Shader[] result = new Shader[LIGHTS.length];
        for (int i = 0; i < result.length; i++) {
            // the last one lies at the bottom, the first on top, as in the design
            final int k = result.length - 1 - i;
            final float[] light = LIGHTS[k];
            result[i] = new RadialGradient(0, 0, 1, colors[k], colors[k] & 0x00FFFFFF, Shader.TileMode.CLAMP);
            final Matrix matrix = new Matrix();
            matrix.setScale(light[2] * w, light[3] * h);
            matrix.postTranslate(light[0] * w, light[1] * h);
            result[i].setLocalMatrix(matrix);
        }
        return result;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth(), h = getHeight();
        canvas.drawColor(CallStyle.page());
        if (!CallStyle.isGrid() || w == 0 || h == 0) {
            return;
        }
        final boolean dark = CallStyle.dark();
        if (shaders == null || shadersDark != dark || shadersWidth != w || shadersHeight != h) {
            shaders = shaders(w, h, dark);
            shadersDark = dark;
            shadersWidth = w;
            shadersHeight = h;
        }
        for (Shader shader : shaders) {
            paint.setShader(shader);
            canvas.drawRect(0, 0, w, h, paint);
        }
    }
}
