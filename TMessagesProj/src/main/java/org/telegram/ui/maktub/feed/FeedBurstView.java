package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.Random;

/** The heart of a double tap: it swells where the finger was, and small hearts fly out of it. */
final class FeedBurstView extends View {

    private static final int COUNT = 11;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFF5D7A, 0xFFFF8FA3, 0xFF9CC3FF};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private final float[] angle = new float[COUNT], distance = new float[COUNT], size = new float[COUNT], spin = new float[COUNT];
    private float x, y, tilt, progress = 1f;
    private ValueAnimator animator;

    FeedBurstView(Context context) {
        super(context);
        setVisibility(GONE);
    }

    void burst(float x, float y) {
        if (animator != null) animator.cancel();
        this.x = x;
        this.y = y;
        tilt = random.nextFloat() * 28f - 14f;
        for (int i = 0; i < COUNT; i++) {
            angle[i] = (float) (Math.PI * 2 * (i + random.nextFloat() * 0.6f) / COUNT);
            distance[i] = dp(80 + random.nextInt(70));
            size[i] = dp(12 + random.nextInt(14));
            spin[i] = random.nextFloat() * 90f - 45f;
        }
        setVisibility(VISIBLE);
        if (FeedStyle.reducedMotion()) {
            // Still, and only long enough to be seen.
            progress = 0.5f;
            tilt = 0;
            invalidate();
            removeCallbacks(hide);
            postDelayed(hide, 500);
            return;
        }
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(760);
        animator.setInterpolator(null);
        animator.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                setVisibility(GONE);
            }
        });
        animator.start();
    }

    private final Runnable hide = () -> setVisibility(GONE);

    private static float map(float value, float from, float to, float a, float b) {
        final float t = Math.max(0f, Math.min(1f, (value - from) / (to - from)));
        return a + (b - a) * (1f - (1f - t) * (1f - t));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // The design's keyframes: .4 to 1.15 by 30%, back to 1 by 60%, out at 1.1.
        final float scale, alpha;
        if (progress < 0.3f) {
            scale = map(progress, 0f, 0.3f, 0.4f, 1.15f);
            alpha = map(progress, 0f, 0.2f, 0f, 1f);
        } else if (progress < 0.6f) {
            scale = map(progress, 0.3f, 0.6f, 1.15f, 1f);
            alpha = 1f;
        } else {
            scale = map(progress, 0.6f, 1f, 1f, 1.1f);
            alpha = map(progress, 0.6f, 1f, 1f, 0f);
        }
        if (!FeedStyle.reducedMotion()) {
            final float fly = map(progress, 0.12f, 1f, 0f, 1f), fade = 1f - map(progress, 0.55f, 1f, 0f, 1f);
            for (int i = 0; i < COUNT && progress > 0.12f; i++) {
                final float px = x + (float) Math.cos(angle[i]) * distance[i] * fly;
                final float py = y + (float) Math.sin(angle[i]) * distance[i] * fly + dp(46) * fly * fly;
                heart(canvas, px, py, size[i] * (0.4f + 0.6f * fly), spin[i] * fly, COLORS[i % COLORS.length], fade * 0.95f);
            }
        }
        heart(canvas, x, y - map(progress, 0.6f, 1f, 0f, dp(26)), dp(120) * scale, tilt, 0xFFFFFFFF, alpha);
    }

    private void heart(Canvas canvas, float cx, float cy, float side, float rotation, int color, float alpha) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(rotation);
        canvas.scale(side / 24f, side / 24f);
        canvas.translate(-12f, -12.5f);
        paint.setColor(color);
        paint.setAlpha((int) (255 * alpha));
        canvas.drawPath(FeedStyle.path(FeedStyle.HEART), paint);
        canvas.restore();
    }
}
