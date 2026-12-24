package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LiteMode;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.MaktubSkin;

/**
 * The other person's picture. The default skin puts a scalloped shape behind it that turns while the phone rings; the
 * other two a ring that spreads out. During the call both follow the voice.
 */
public class CallAvatarView extends FrameLayout {

    /** Side of the view in dp; the picture is in its middle. */
    public static final int SIZE = 260;
    private static final String SCALLOP = "M100.0 0.0L103.5 0.3L106.9 1.3L110.2 2.8L113.4 4.8L116.4 7.0L119.3 9.4L122.0 11.6L124.8 13.6L127.5 15.3L130.4 16.6L133.4 17.4L136.6 17.9L139.9 18.1L143.5 18.2L147.2 18.2L150.9 18.5L154.6 19.0L158.1 20.0L161.4 21.4L164.3 23.4L166.7 25.9L168.7 28.8L170.3 32.1L171.4 35.7L172.3 39.3L173.0 42.9L173.7 46.4L174.5 49.7L175.5 52.8L176.9 55.6L178.6 58.2L180.8 60.6L183.2 62.9L185.9 65.3L188.7 67.7L191.4 70.3L193.9 73.1L196.0 76.1L197.5 79.3L198.5 82.6L198.8 86.1L198.4 89.7L197.5 93.2L196.1 96.6L194.4 100.0L192.6 103.2L190.9 106.4L189.4 109.4L188.2 112.4L187.5 115.4L187.1 118.5L187.2 121.7L187.6 125.1L188.1 128.6L188.7 132.3L189.1 136.0L189.2 139.7L188.9 143.4L188.1 146.8L186.6 150.0L184.6 152.8L182.0 155.3L179.0 157.4L175.8 159.2L172.3 160.7L168.9 162.0L165.5 163.3L162.4 164.6L159.6 166.2L157.1 168.0L154.8 170.2L152.8 172.7L150.9 175.5L149.1 178.6L147.2 181.8L145.1 184.9L142.8 187.8L140.2 190.4L137.4 192.5L134.2 194.0L130.8 194.8L127.3 195.1L123.6 194.8L120.0 194.0L116.4 193.0L112.9 191.8L109.5 190.6L106.3 189.7L103.1 189.0L100.0 188.8L96.9 189.0L93.7 189.7L90.5 190.6L87.1 191.8L83.6 193.0L80.0 194.0L76.4 194.8L72.7 195.1L69.2 194.8L65.8 194.0L62.6 192.5L59.8 190.4L57.2 187.8L54.9 184.9L52.8 181.8L50.9 178.6L49.1 175.5L47.2 172.7L45.2 170.2L42.9 168.0L40.4 166.2L37.6 164.6L34.5 163.3L31.1 162.0L27.7 160.7L24.2 159.2L21.0 157.4L18.0 155.3L15.4 152.8L13.4 150.0L11.9 146.8L11.1 143.4L10.8 139.7L10.9 136.0L11.3 132.3L11.9 128.6L12.4 125.1L12.8 121.7L12.9 118.5L12.5 115.4L11.8 112.4L10.6 109.4L9.1 106.4L7.4 103.2L5.6 100.0L3.9 96.6L2.5 93.2L1.6 89.7L1.2 86.1L1.5 82.6L2.5 79.3L4.0 76.1L6.1 73.1L8.6 70.3L11.3 67.7L14.1 65.3L16.8 62.9L19.2 60.6L21.4 58.2L23.1 55.6L24.5 52.8L25.5 49.7L26.3 46.4L27.0 42.9L27.7 39.3L28.6 35.7L29.7 32.1L31.3 28.8L33.3 25.9L35.7 23.4L38.6 21.4L41.9 20.0L45.4 19.0L49.1 18.5L52.8 18.2L56.5 18.2L60.1 18.1L63.4 17.9L66.6 17.4L69.6 16.6L72.5 15.3L75.2 13.6L78.0 11.6L80.7 9.4L83.6 7.0L86.6 4.8L89.8 2.8L93.1 1.3L96.5 0.3Z";
    private static final long TURN = 40_000, PULSE = 2_400;

    private final BackupImageView imageView;
    private final Path scallop = MaktubIcons.path(SCALLOP);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AnimatedFloat amplitudeAnimated = new AnimatedFloat(this, 0, 180, CubicBezierInterpolator.DEFAULT);
    private final boolean animate = LiteMode.isEnabled(LiteMode.FLAG_CALLS_ANIMATIONS);

    private float amplitude, factor = 1f;
    private boolean incoming, ringing = true, video, muted;
    private float phase;
    private long lastTime;

    public CallAvatarView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClipChildren(false);
        imageView = new BackupImageView(context);
        addView(imageView, new LayoutParams(0, 0, Gravity.CENTER));
        updateSize();
    }

    private int imageSize() {
        return MaktubSkin.isOneUi() ? 136 : MaktubSkin.isHyperOs() ? 144 : incoming ? 172 : 156;
    }

    private void updateSize() {
        final int size = dp(imageSize() * factor);
        if (imageView.getLayoutParams().width != size) {
            imageView.getLayoutParams().width = imageView.getLayoutParams().height = size;
            imageView.setRoundRadius(size / 2);
            imageView.requestLayout();
        }
        invalidate();
    }

    /** {@code factor} below 1 makes everything smaller on short screens. */
    public void setLook(boolean incoming, boolean ringing, boolean video, float factor) {
        if (this.incoming == incoming && this.ringing == ringing && this.video == video && this.factor == factor) {
            return;
        }
        this.incoming = incoming;
        this.ringing = ringing;
        this.video = video;
        this.factor = factor;
        updateSize();
    }

    public void setImage(ImageLocation imageLocation, String imageFilter, Drawable thumb, Object parentObject) {
        imageView.setImage(imageLocation, imageFilter, thumb, parentObject);
    }

    public void setMute(boolean muted, boolean fast) {
        if (this.muted != muted) {
            this.muted = muted;
            amplitude = 0;
            invalidate();
        }
    }

    public void setAmplitude(double value) {
        if (!muted && animate) {
            amplitude = value > 1.5 ? Math.min(1f, (float) value / 60f) : 0;
            invalidate();
        }
    }

    public void onNeedRating() {
        ringing = false;
        muted = true;
        amplitude = 0;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final long now = System.currentTimeMillis();
        final boolean moving = animate && ringing;
        if (moving && lastTime != 0) {
            phase += Math.min(now - lastTime, 50);
        }
        lastTime = moving ? now : 0;
        final float voice = amplitudeAnimated.set(amplitude);
        final float cx = getWidth() / 2f, cy = getHeight() / 2f;
        if (CallStyle.isGrid()) {
            final float radius = dpf2(MaktubSkin.isOneUi() ? 84 : 88) * factor;
            if (moving) {
                for (int i = 0; i < 2; i++) {
                    final float t = (phase / PULSE + i / 2f) % 1f;
                    ring(canvas, cx, cy, radius * (.82f + .55f * CubicBezierInterpolator.EASE_OUT.getInterpolation(t)), 1f - t);
                }
            } else {
                if (voice > 0) {
                    ring(canvas, cx, cy, radius * (1f + .3f * voice), .5f);
                }
                ring(canvas, cx, cy, radius, 1f);
            }
        } else {
            scallop(canvas, cx, cy, dpf2(SIZE) * factor * (1f + .08f * voice), CallStyle.halo(video));
            if (!incoming) {
                scallop(canvas, cx, cy, dpf2(212) * factor * (1f + .05f * voice), CallStyle.halo2());
            }
        }
        if (moving) {
            postInvalidateOnAnimation();
        }
    }

    private void ring(Canvas canvas, float cx, float cy, float radius, float alpha) {
        final int color = CallStyle.halo(video);
        paint.setColor(color);
        paint.setAlpha((int) ((color >>> 24) * alpha));
        canvas.drawCircle(cx, cy, radius, paint);
    }

    private void scallop(Canvas canvas, float cx, float cy, float size, int color) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(phase / TURN * 360f % 360f);
        canvas.scale(size / 200f, size / 200f);
        canvas.translate(-100, -100);
        paint.setColor(color);
        canvas.drawPath(scallop, paint);
        canvas.restore();
    }
}
