package org.telegram.ui.maktub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;

/**
 * The art of the current {@link MaktubHoliday} in the header of the chat list: snow, a blossoming branch with a bee,
 * a lantern with a crescent, a sheep. It stands beside the large title and shrinks into the action bar, between the small
 * title and the buttons, as that folds. Everything is drawn in dp and depends only on the time.
 * Without animations (power saving) one still frame is drawn.
 */
public class MaktubHolidayView extends View {

    private static final float STILL_TIME = 6f;
    private static final int FLAKES = 54;

    private final Theme.ResourcesProvider resourcesProvider;
    /** A box of its own in the debug menu, not a header. */
    private final boolean preview;
    private final Runnable listener = this::update;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shaded = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final android.graphics.Rect visibleRect = new android.graphics.Rect();
    private final Path path = new Path();
    private final Path cut = new Path();
    private final Matrix matrix = new Matrix();
    private final float[] point = new float[2];
    private final long startTime = SystemClock.uptimeMillis();

    private Shader glow, glass;
    private MaktubHoliday holiday = MaktubHoliday.NONE;
    private int topInset;
    private float progress;
    private boolean compact;
    private boolean hidden;

    public MaktubHolidayView(Context context, Theme.ResourcesProvider resourcesProvider, boolean preview) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.preview = preview;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        update();
    }

    /** Takes the holiday of today or the one chosen in the debug menu. */
    public void update() {
        holiday = MaktubHoliday.current();
        updateVisibility();
        invalidate();
    }

    /** Something else takes the whole header. */
    public void setHidden(boolean value) {
        hidden = value;
        updateVisibility();
    }

    private void updateVisibility() {
        setVisibility(holiday == MaktubHoliday.NONE || hidden ? GONE : VISIBLE);
    }

    public void setTopInset(int inset) {
        topInset = inset;
        invalidate();
    }

    /** 0: beside the large title, 1: in the action bar. */
    public void setProgress(float progress, boolean compact) {
        if (this.progress != progress || this.compact != compact) {
            this.progress = progress;
            this.compact = compact;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        MaktubHoliday.addListener(listener);
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        MaktubHoliday.removeListener(listener);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final boolean animated = LiteMode.isEnabled(LiteMode.FLAG_PARTICLES) && SharedConfig.animationsEnabled();
        final float t = animated ? (SystemClock.uptimeMillis() - startTime) / 1000f : STILL_TIME;
        final float density = AndroidUtilities.density;
        final float w = getWidth() / density;
        final float status = preview ? 0 : topInset / density;
        final float bar = preview ? 0 : ActionBar.getCurrentActionBarHeight() / density;
        final boolean oneUi = preview || MaktubSkin.isOneUi();
        final int extra = preview ? 0 : MaktubHeaderView.EXPANDED_EXTRA;
        final float p = !preview && (extra == 0 || compact) ? 1f : progress;
        final float full = preview ? getHeight() / density : status + bar + (compact ? 0 : extra);

        canvas.save();
        canvas.scale(density, density);
        switch (holiday) {
            case NEW_YEAR:
                drawSnow(canvas, t, w, full, preview ? full : full - (compact ? 0 : extra) * p);
                break;
            case NAVROZ:
                drawNavroz(canvas, t, w, p,
                    w, oneUi ? status + 26 : status + 60, oneUi ? 32 : 14, oneUi ? 1f : 0.95f,
                    w * 0.735f, -3, 49, 0.86f);
                break;
            case RAMADAN: {
                final float s = lerp(oneUi ? 1.25f : 1f, 0.8f, p);
                drawCrescent(canvas, t,
                    lerp(oneUi ? 64 : w - 58, w * 0.47f, p), lerp(oneUi ? status + 72 : status + 92, status + bar / 2f, p),
                    lerp(oneUi ? 23 : 19, 12, p));
                drawLantern(canvas, t, lerp(oneUi ? w - 64 : w - 146, w * 0.64f, p), lerp(oneUi ? status + 34 : status + 50, status, p), s);
                break;
            }
            case QURBAN:
                drawSheep(canvas, t,
                    lerp(oneUi ? preview ? w / 2f : 68 : w - 78, w * 0.55f, p),
                    lerp(oneUi ? full - 16 : status + bar + 68, status + bar - 5, p),
                    lerp(oneUi ? 1.1f : 0.95f, 0.68f, p));
                break;
        }
        canvas.restore();
        if (animated && holiday != MaktubHoliday.NONE) {
            // every frame redraws the window with its glass: about 30 a second are enough for this, and spare the battery
            postInvalidateDelayed(isOnScreen() ? 24 : 700);
        }
    }

    /** Another main tab beside this one keeps the view attached. */
    private boolean isOnScreen() {
        return getGlobalVisibleRect(visibleRect);
    }

    // New Year

    private void drawSnow(Canvas canvas, float t, float w, float height, float bottom) {
        final boolean dark = isDark();
        final int color = dark ? 0xFFFFFFFF : 0xFF86B4EA; // white is not seen on the light page
        for (int i = 0; i < FLAKES; i++) {
            final float depth = hash(i, 1); // 0: far, 1: near
            final float size = 1.1f + depth * depth * 4.4f;
            final float speed = 11 + depth * 20;
            final float range = height + 24;
            final float y = (hash(i, 2) * range + speed * t) % range - 12;
            float x = hash(i, 3) * (w + 40) - 20 + (float) Math.sin(t * (0.5f + hash(i, 4) * 0.7f) + i) * (5 + depth * 7);
            final float alpha = (0.4f + 0.6f * depth) * clamp((bottom - y) / 34f) * (dark ? 0.9f : 1f);
            if (alpha <= 0) {
                continue;
            }
            if (size < 3.2f) {
                fill.setColor(alpha(color, alpha));
                canvas.drawCircle(x, y, size, fill);
                continue;
            }
            stroke.setColor(alpha(color, alpha));
            stroke.setStrokeWidth(1f);
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(t * (hash(i, 5) - 0.5f) * 70 + i * 40);
            for (int a = 0; a < 6; a++) {
                canvas.drawLine(0, 0, 0, -size, stroke);
                canvas.drawLine(0, -size * 0.6f, -size * 0.28f, -size * 0.9f, stroke);
                canvas.drawLine(0, -size * 0.6f, size * 0.28f, -size * 0.9f, stroke);
                canvas.rotate(60);
            }
            canvas.restore();
        }
    }

    // Navro'z

    /** On the branch: x, y, size, turn. The bee lands on the first one. */
    private static final float[][] BLOSSOMS = {
        {80, -7, 11, 10}, {38, -13, 9, 40}, {58, 15, 9.5f, 0}, {106, 14, 9, 25}, {24, 9, 7.5f, 60}, {98, -7, 7, 0}
    };
    private static final float[][] BUDS = {{121, 3}, {50, -18}, {70, 24}, {113, 24}};
    private static final float[][] LEAVES = {{14, -4, -50}, {47, 6, 60}, {66, -1, -65}, {92, 8, 70}, {30, -4, -30}, {112, 7, -25}};

    private static final float BEE_CYCLE = 13f, BEE_LANDS = 3.4f, BEE_LEAVES = 9f, BEE_GONE = 11.6f;

    private void drawNavroz(Canvas canvas, float t, float w, float p, float x0, float y0, float angle0, float scale0, float x1, float y1, float angle1, float scale1) {
        final float scale = lerp(scale0, scale1, p);
        // the branch dips a little under the bee
        final float beeTime = t % BEE_CYCLE;
        final float landed = clamp((beeTime - BEE_LANDS) / 0.25f) * clamp((BEE_LEAVES + 0.3f - beeTime) / 0.3f);
        final float dip = landed * (1.6f + 2.4f * (float) (Math.exp(-(beeTime - BEE_LANDS) * 2.2f) * Math.cos((beeTime - BEE_LANDS) * 9)));
        final float angle = lerp(angle0, angle1, p) + (float) Math.sin(t * 0.9f) * 1.3f + dip;
        matrix.reset();
        matrix.postRotate(angle);
        matrix.postScale(-scale, scale); // from the right edge to the left
        matrix.postTranslate(lerp(x0, x1, p), lerp(y0, y1, p));

        canvas.save();
        canvas.concat(matrix);
        final int bark = isDark() ? 0xFF9A7258 : 0xFF7A5540;
        branch(canvas, bark, 4.6f, -6, 0, 20, -4, 36, 6, 56, 1);
        branch(canvas, bark, 3.2f, 54, 1.5f, 74, -4, 84, 8, 120, 4);
        branch(canvas, bark, 2f, 30, 1, 36, -4, 40, -10, 50, -17);
        branch(canvas, bark, 2f, 48, 2, 54, 8, 60, 14, 70, 23);
        branch(canvas, bark, 1.8f, 90, 4, 98, 8, 104, 14, 113, 23);
        branch(canvas, bark, 1.8f, 72, 0, 78, -3, 80, -6, 82, -9);
        for (float[] leaf : LEAVES) {
            canvas.save();
            canvas.translate(leaf[0], leaf[1]);
            canvas.rotate(leaf[2] + (float) Math.sin(t * 1.4f + leaf[0]) * 5);
            path.rewind();
            path.moveTo(0, 0);
            path.quadTo(5, -4.5f, 12, 0);
            path.quadTo(5, 4.5f, 0, 0);
            fill.setColor(0xFF7DBB57);
            canvas.drawPath(path, fill);
            stroke.setColor(0xFF5C9A3C);
            stroke.setStrokeWidth(0.7f);
            canvas.drawLine(1, 0, 9, 0, stroke);
            canvas.restore();
        }
        for (float[] bud : BUDS) {
            fill.setColor(0xFFF08DB2);
            canvas.drawCircle(bud[0], bud[1], 3.1f, fill);
            fill.setColor(0xFFFBC4D7);
            canvas.drawCircle(bud[0] + 0.8f, bud[1] - 0.8f, 1.6f, fill);
        }
        for (float[] blossom : BLOSSOMS) {
            drawBlossom(canvas, blossom[0], blossom[1], blossom[2] * (1f + 0.03f * (float) Math.sin(t * 1.7f + blossom[0])), blossom[3]);
        }
        canvas.restore();

        // petals fall off now and then
        for (int i = 0; i < 4; i++) {
            final float life = (t / 7f + i / 4f) % 1f;
            point[0] = BLOSSOMS[i + 1][0];
            point[1] = BLOSSOMS[i + 1][1];
            matrix.mapPoints(point);
            canvas.save();
            canvas.translate(point[0] + (float) Math.sin(life * 9 + i) * 9 * scale - life * 16, point[1] + life * 84 * scale);
            canvas.rotate(life * 400 + i * 80);
            fill.setColor(alpha(0xFFF7A9C4, clamp(life * 8) * clamp((1f - life) * 3)));
            rect.set(-2.6f * scale, -1.6f * scale, 2.6f * scale, 1.6f * scale);
            canvas.drawOval(rect, fill);
            canvas.restore();
        }

        point[0] = BLOSSOMS[0][0];
        point[1] = BLOSSOMS[0][1] - 5;
        matrix.mapPoints(point);
        final float seatX = point[0], seatY = point[1] - 3 * scale;
        final float x, y, tilt;
        final boolean flying = beeTime < BEE_LANDS || beeTime > BEE_LEAVES;
        if (beeTime < BEE_LANDS) {
            final float k = ease(beeTime / BEE_LANDS), rest = 1f - k;
            final float startX = seatX - 210, startY = seatY + 26;
            // a curve that comes down on the flower from above
            x = rest * rest * startX + 2 * rest * k * (seatX - 52) + k * k * seatX;
            y = rest * rest * startY + 2 * rest * k * (seatY - 44 * scale) + k * k * seatY + (float) Math.sin(beeTime * 6) * 4 * rest;
            tilt = lerp(-14, 6, k);
        } else if (beeTime <= BEE_LEAVES) {
            x = seatX + (float) Math.sin(beeTime * 2.1f) * 1.2f * scale;
            y = seatY + dip * 0.3f;
            tilt = 6 + (float) Math.sin(beeTime * 3.3f) * 4;
        } else {
            final float k = clamp((beeTime - BEE_LEAVES) / (BEE_GONE - BEE_LEAVES));
            x = seatX + k * k * (w - seatX + 40);
            y = seatY - (float) Math.sin(k * Math.PI * 0.6f) * 34 * scale + (float) Math.sin(beeTime * 7) * 3 * k;
            tilt = -12;
        }
        if (x > -30 && x < w + 30) {
            drawBee(canvas, t, x, y, scale * 0.95f, tilt, flying);
        }
    }

    private void branch(Canvas canvas, int color, float width, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        path.rewind();
        path.moveTo(x0, y0);
        path.cubicTo(x1, y1, x2, y2, x3, y3);
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        canvas.drawPath(path, stroke);
    }

    private void drawBlossom(Canvas canvas, float x, float y, float size, float turn) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(turn);
        for (int layer = 0; layer < 2; layer++) {
            for (int i = 0; i < 5; i++) {
                final float r = layer == 0 ? size * 0.46f : size * 0.4f;
                fill.setColor(layer == 0 ? 0xFFEE8FB3 : 0xFFFFD3E1);
                canvas.drawCircle(0, -size * 0.52f, r, fill);
                canvas.rotate(72);
            }
        }
        fill.setColor(0xFFF48FB1);
        canvas.drawCircle(0, 0, size * 0.26f, fill);
        stroke.setColor(0xFFD9628F);
        stroke.setStrokeWidth(0.7f);
        for (int i = 0; i < 5; i++) {
            canvas.drawLine(0, 0, 0, -size * 0.42f, stroke);
            fill.setColor(0xFFFFC107);
            canvas.drawCircle(0, -size * 0.45f, size * 0.085f, fill);
            canvas.rotate(72);
        }
        canvas.restore();
    }

    private void drawBee(Canvas canvas, float t, float x, float y, float scale, float tilt, boolean flying) {
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        canvas.rotate(tilt);
        final int ink = 0xFF3A2A1C;
        stroke.setColor(ink);
        stroke.setStrokeWidth(0.9f);
        if (!flying) {
            for (int i = -1; i <= 1; i++) {
                canvas.drawLine(i * 3, 4, i * 3 - 1, 7.5f, stroke);
            }
        }
        // sting, body, stripes, head
        path.rewind();
        path.moveTo(-9, -1.4f);
        path.lineTo(-13, 0.4f);
        path.lineTo(-9, 1.8f);
        path.close();
        fill.setColor(ink);
        canvas.drawPath(path, fill);
        rect.set(-10, -5.6f, 7, 5.6f);
        fill.setColor(0xFFFFC52E);
        canvas.drawOval(rect, fill);
        cut.rewind();
        cut.addOval(rect, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(cut);
        fill.setColor(ink);
        canvas.drawRect(-7.4f, -6, -4.8f, 6, fill);
        canvas.drawRect(-2.4f, -6, 0.4f, 6, fill);
        canvas.restore();
        fill.setColor(ink);
        canvas.drawCircle(7.6f, -0.4f, 3.9f, fill);
        fill.setColor(0xFFFFFFFF);
        canvas.drawCircle(9, -1.4f, 1.1f, fill);
        path.rewind();
        path.moveTo(8.6f, -3.6f);
        path.quadTo(9.6f, -7, 12.4f, -7);
        path.moveTo(7, -4);
        path.quadTo(7.4f, -7.6f, 9.6f, -8.6f);
        stroke.setColor(isDark() ? 0xFF8A6A48 : ink);
        canvas.drawPath(path, stroke);
        // the wings blur in flight and rest folded on the flower
        final float beat = flying ? (float) Math.sin(t * 47) * 26 : (float) Math.sin(t * 2.4f) * 5 - 22;
        for (int i = 0; i < 2; i++) {
            canvas.save();
            canvas.translate(1 - i * 2.4f, -4.4f);
            canvas.rotate(-22 - i * 30 + beat * (i == 0 ? 1f : 0.8f));
            rect.set(-3.4f, -12.5f, 3.4f, 0.6f);
            fill.setColor(0xCCE3F2FF);
            canvas.drawOval(rect, fill);
            stroke.setColor(0xFF9DB9D3);
            stroke.setStrokeWidth(0.7f);
            canvas.drawOval(rect, stroke);
            canvas.restore();
        }
        canvas.restore();
    }

    // Ramazon hayit

    private void drawCrescent(Canvas canvas, float t, float x, float y, float r) {
        canvas.save();
        canvas.translate(x, y + (float) Math.sin(t * 0.8f) * 1.4f);
        canvas.scale(r / 20f, r / 20f);
        canvas.save();
        canvas.rotate(-22);
        path.rewind();
        path.addCircle(0, 0, 20, Path.Direction.CW);
        cut.rewind();
        cut.addCircle(8.5f, -1.5f, 16.4f, Path.Direction.CW);
        path.op(cut, Path.Op.DIFFERENCE);
        fill.setColor(0xFFF0B93A);
        canvas.drawPath(path, fill);
        stroke.setColor(0xFFD3931E);
        stroke.setStrokeWidth(0.9f);
        canvas.drawPath(path, stroke);
        canvas.restore();
        star(canvas, 9, -2, 6.4f, 0.75f + 0.25f * (float) Math.sin(t * 2.1f));
        star(canvas, 27, -16, 3.6f, 0.55f + 0.45f * (float) Math.sin(t * 2.9f + 1));
        star(canvas, 24, 14, 2.8f, 0.55f + 0.45f * (float) Math.sin(t * 2.4f + 3));
        canvas.restore();
    }

    private void star(Canvas canvas, float x, float y, float r, float light) {
        path.rewind();
        for (int i = 0; i < 10; i++) {
            final double a = Math.PI * i / 5 - Math.PI / 2;
            final float d = i % 2 == 0 ? r : r * 0.44f;
            final float px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
            if (i == 0) {
                path.moveTo(px, py);
            } else {
                path.lineTo(px, py);
            }
        }
        path.close();
        fill.setColor(alpha(0xFFF0B93A, light));
        canvas.drawPath(path, fill);
    }

    /** Hangs from the top of the screen; {@code top} is where its chain ends. 56 high, 34 wide. */
    private void drawLantern(Canvas canvas, float t, float x, float top, float scale) {
        final int gold = 0xFFD49A2C, darkGold = 0xFFA87118, lightGold = 0xFFF1C763;
        canvas.save();
        canvas.translate(x, -4);
        canvas.rotate((float) Math.sin(t * 1.25f) * 3.2f);
        stroke.setColor(gold);
        stroke.setStrokeWidth(1.2f);
        final float length = top + 4;
        for (float y = 0; y < length; y += 5.2f) {
            rect.set(-1.3f, y, 1.3f, Math.min(length, y + 4.4f));
            canvas.drawOval(rect, stroke);
        }
        canvas.translate(0, length);
        canvas.scale(scale, scale);

        if (glow == null) {
            glow = new RadialGradient(0, 27, 42, new int[]{0x99FFC658, 0x40FFB84A, 0x00FFB84A}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
            glass = new LinearGradient(0, 14, 0, 42, new int[]{0xFFFFE9A8, 0xFFFFC04D, 0xFFF48B2F}, null, Shader.TileMode.CLAMP);
        }
        final float light = 0.82f + 0.1f * (float) Math.sin(t * 3.1f) + 0.08f * (float) Math.sin(t * 7.7f);
        shaded.setShader(glow);
        shaded.setAlpha((int) (255 * light));
        canvas.drawCircle(0, 27, 42, shaded);

        // ring and dome
        stroke.setColor(gold);
        stroke.setStrokeWidth(1.6f);
        canvas.drawCircle(0, 2, 2.6f, stroke);
        path.rewind();
        path.moveTo(-13, 14);
        path.cubicTo(-12, 8, -3, 8.5f, 0, 3.6f);
        path.cubicTo(3, 8.5f, 12, 8, 13, 14);
        path.close();
        fill.setColor(gold);
        canvas.drawPath(path, fill);
        path.rewind();
        path.moveTo(-8, 12);
        path.quadTo(-6, 9.6f, -2, 8);
        stroke.setColor(lightGold);
        stroke.setStrokeWidth(1.1f);
        canvas.drawPath(path, stroke);
        // glass, wider in the middle
        path.rewind();
        path.moveTo(-11, 15.5f);
        path.lineTo(-16, 27);
        path.lineTo(-9.5f, 42);
        path.lineTo(9.5f, 42);
        path.lineTo(16, 27);
        path.lineTo(11, 15.5f);
        path.close();
        shaded.setShader(glass);
        shaded.setAlpha(255);
        canvas.drawPath(path, shaded);
        stroke.setColor(darkGold);
        stroke.setStrokeWidth(1.5f);
        canvas.drawPath(path, stroke);
        // the flame behind an arch, and the lattice
        final float flame = 1f + 0.12f * (float) Math.sin(t * 9.3f);
        fill.setColor(0xCCFFFBE6);
        rect.set(-2.6f, 33 - 9 * flame, 2.6f, 35);
        canvas.drawOval(rect, fill);
        stroke.setStrokeWidth(1f);
        path.rewind();
        path.moveTo(-5.4f, 42);
        path.lineTo(-5.4f, 27);
        path.quadTo(-5, 21.5f, 0, 18.4f);
        path.quadTo(5, 21.5f, 5.4f, 27);
        path.lineTo(5.4f, 42);
        path.moveTo(-16, 27);
        path.lineTo(-5.4f, 27);
        path.moveTo(5.4f, 27);
        path.lineTo(16, 27);
        path.moveTo(0, 18.4f);
        path.lineTo(0, 15.5f);
        path.moveTo(-5.4f, 27);
        path.lineTo(-11, 15.5f);
        path.moveTo(5.4f, 27);
        path.lineTo(11, 15.5f);
        canvas.drawPath(path, stroke);
        // rims, foot, tassel
        fill.setColor(darkGold);
        rect.set(-14, 13, 14, 16);
        canvas.drawRoundRect(rect, 1.5f, 1.5f, fill);
        rect.set(-11.5f, 41, 11.5f, 44.4f);
        canvas.drawRoundRect(rect, 1.7f, 1.7f, fill);
        path.rewind();
        path.moveTo(-6, 44.4f);
        path.quadTo(-3, 48.5f, 0, 48.5f);
        path.quadTo(3, 48.5f, 6, 44.4f);
        path.close();
        fill.setColor(gold);
        canvas.drawPath(path, fill);
        final float sway = (float) Math.sin(t * 1.25f - 0.7f) * 1.6f;
        stroke.setColor(0xFFC0392B);
        stroke.setStrokeWidth(0.9f);
        for (int i = -1; i <= 1; i++) {
            canvas.drawLine(0, 48.5f, i * 1.6f + sway, 57, stroke);
        }
        fill.setColor(lightGold);
        canvas.drawCircle(0, 49, 1.7f, fill);
        canvas.restore();
    }

    // Qurbon hayit

    private static final float[][] WOOL = {
        {-20, -31, 10}, {-9, -37, 11}, {4, -37, 11}, {15, -32, 10}, {-23, -22, 9}, {-12, -17, 10}, {1, -16, 10}, {13, -19, 10}, {0, -27, 14}, {-12, -27, 13}
    };

    /** {@code y} is the ground. 62 wide, 52 high, looks to the right. */
    private void drawSheep(Canvas canvas, float t, float x, float y, float scale) {
        final boolean dark = isDark();
        final int wool = dark ? 0xFFF1ECE2 : 0xFFFFFDF8, shade = dark ? 0xFFB9B1A3 : 0xFFCDC3B2;
        final int face = 0xFF5B473C, leg = 0xFF483830;
        canvas.save();
        canvas.translate(x, y);
        canvas.scale(scale, scale);

        // a small meadow
        path.rewind();
        path.moveTo(-54, 6);
        path.quadTo(-30, -5, 0, -4);
        path.quadTo(34, -5, 58, 6);
        path.close();
        fill.setColor(0xFF8CC463);
        canvas.drawPath(path, fill);
        for (int i = 0; i < 9; i++) {
            final float gx = -44 + i * 11.5f, gy = 1.5f - 4.5f * (1 - gx * gx / 2700f);
            final float wind = (float) Math.sin(t * 1.6f + i * 0.8f) * 1.3f;
            stroke.setColor(i % 2 == 0 ? 0xFF5E9E3B : 0xFF72B04C);
            stroke.setStrokeWidth(1.3f);
            canvas.drawLine(gx, gy + 2, gx - 2 + wind, gy - 4, stroke);
            canvas.drawLine(gx, gy + 2, gx + 1 + wind, gy - 6, stroke);
            canvas.drawLine(gx, gy + 2, gx + 4 + wind, gy - 3, stroke);
        }

        final float cycle = t % 11f;
        final float graze = smooth(clamp((cycle - 5.4f) / 0.9f)) * smooth(clamp((9.6f - cycle) / 0.9f));
        final float chew = graze > 0.95f ? (float) Math.sin(t * 9) * 1.1f : 0;
        final float breath = (float) Math.sin(t * 1.8f) * 0.35f;

        fill.setColor(leg);
        for (int i = 0; i < 4; i++) {
            final float lx = i == 0 ? -20 : i == 1 ? -12 : i == 2 ? 5 : 12;
            rect.set(lx, -15, lx + 4.4f, -1.5f);
            canvas.drawRoundRect(rect, 2, 2, fill);
        }
        // tail
        canvas.save();
        canvas.translate(-30, -26);
        canvas.rotate((float) Math.sin(t * 5) * (cycle < 2 ? 14 : 2));
        fill.setColor(shade);
        canvas.drawCircle(-1.5f, 2, 5.6f, fill);
        fill.setColor(wool);
        canvas.drawCircle(-1.5f, 2, 4.6f, fill);
        canvas.restore();
        // fleece: the same circles a little larger under it make an outline
        for (int layer = 0; layer < 2; layer++) {
            fill.setColor(layer == 0 ? shade : wool);
            for (float[] c : WOOL) {
                canvas.drawCircle(c[0], c[1] - breath, c[2] + (layer == 0 ? 1.1f : 0), fill);
            }
        }
        stroke.setColor(shade);
        stroke.setStrokeWidth(1.1f);
        for (int i = 0; i < 4; i++) {
            rect.set(-22 + i * 10, -33 + (i % 2) * 9, -14 + i * 10, -26 + (i % 2) * 9);
            canvas.drawArc(rect, 20, 140, false, stroke);
        }

        // head, turned around the neck
        canvas.save();
        canvas.translate(17, -33);
        canvas.rotate(graze * 62 + (float) Math.sin(t * 0.9f) * 3 * (1 - graze));
        canvas.translate(graze * 3, chew);
        fill.setColor(shade);
        canvas.drawCircle(0, 2, 8.6f, fill);
        fill.setColor(wool);
        canvas.drawCircle(0, 2, 7.6f, fill);
        canvas.save();
        canvas.translate(9, 0);
        canvas.rotate(28);
        rect.set(-8, -6.4f, 12, 6.4f);
        fill.setColor(face);
        canvas.drawRoundRect(rect, 6.4f, 6.4f, fill);
        fill.setColor(0xFF7A6254);
        rect.set(6, -4, 12, 4.6f);
        canvas.drawRoundRect(rect, 3.4f, 3.4f, fill);
        fill.setColor(leg);
        canvas.drawCircle(10.4f, -1.4f, 0.8f, fill);
        // eye, closed for a moment
        final boolean blink = t % 3.7f < 0.14f;
        fill.setColor(0xFFFFFFFF);
        if (blink) {
            stroke.setColor(0xFF2A1F19);
            canvas.drawLine(1.4f, -2.2f, 4.8f, -2.2f, stroke);
        } else {
            canvas.drawCircle(3, -2.4f, 2.1f, fill);
            fill.setColor(0xFF1E1511);
            canvas.drawCircle(3.6f, -2.3f, 1.2f, fill);
        }
        canvas.restore();
        // curled horn, ear, forelock
        stroke.setColor(0xFFB98B4E);
        stroke.setStrokeWidth(3.4f);
        rect.set(-6, -8, 5, 3.4f);
        canvas.drawArc(rect, 300, -250, false, stroke);
        stroke.setColor(0xFFDDB77C);
        stroke.setStrokeWidth(1);
        canvas.drawArc(rect, 285, -210, false, stroke);
        canvas.save();
        canvas.translate(1, 0);
        canvas.rotate(38 + (float) Math.sin(t * 6) * (cycle > 3 && cycle < 3.9f ? 16 : 1.5f));
        rect.set(-2.6f, -1, 2.6f, 9);
        fill.setColor(0xFF6E574A);
        canvas.drawOval(rect, fill);
        canvas.restore();
        fill.setColor(wool);
        canvas.drawCircle(3.4f, -7.4f, 3.8f, fill);
        canvas.drawCircle(7.6f, -6.2f, 3.2f, fill);
        canvas.restore();
        canvas.restore();
    }

    private boolean isDark() {
        return resourcesProvider != null ? resourcesProvider.isDark() : Theme.isCurrentThemeDark();
    }

    private static float hash(int i, int salt) {
        final double v = Math.sin(i * 127.1 + salt * 311.7) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static int alpha(int color, float alpha) {
        return Theme.multAlpha(color, clamp(alpha));
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    private static float smooth(float v) {
        return v * v * (3 - 2 * v);
    }

    /** Fast at first, slow at the flower. */
    private static float ease(float v) {
        return 1f - (1f - v) * (1f - v);
    }

    private static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }
}
