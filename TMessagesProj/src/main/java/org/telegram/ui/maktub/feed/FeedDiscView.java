package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.Components.ScaleStateListAnimator;

/** A record with the file's cover, or a drawn label, in its centre. It turns while its music plays; a tap plays and pauses. */
@SuppressLint("ViewConstructor")
final class FeedDiscView extends View {

    private static final float LABEL = 0.43f;
    private static final float TURN_MS = 5200f, SPIN_UP_MS = 420f;
    private static final String NOTE = "M9.500 17.500V6l9-2v11.500M9.500 17.500a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0zM18.500 15.500a2.500 2.500 0 1 1-5 0 2.500 2.500 0 0 1 5 0z";
    private static final String MIC = "M12 3.500a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0v-5a3 3 0 0 1 3-3zM5.500 11.500a6.500 6.500 0 0 0 13 0M12 18v3";

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final ImageReceiver cover = new ImageReceiver(this);
    private FeedAudio audio;
    private Bitmap embedded;
    private boolean shown, loadedCover;
    private int tone;
    /** 0 at rest, 1 at full speed. */
    private float speed;
    /** The play sign over the label: 1 when paused. */
    private float badge = 1f;
    private long lastFrame;

    FeedDiscView(Context context, int account) {
        super(context);
        line.setStyle(Paint.Style.STROKE);
        shine.setStyle(Paint.Style.STROKE);
        setOnClickListener(v -> {
            if (audio == null) return;
            audio.toggle();
            refresh();
        });
        ScaleStateListAnimator.apply(this, 0.03f, 1.2f);
        FeedAudio.listen(this, account, this::refresh);
        NotificationCenter.getInstance(account).listen(this, NotificationCenter.fileLoadFailed, args -> {
            // The player itself would wait for the file for ever.
            if (audio != null && audio.isLoading() && FileLoader.getAttachFileName(audio.message.getDocument()).equals(args[0])) audio.stopLoading();
        });
    }

    void bind(FeedAudio audio, int tone) {
        if (this.audio == audio) return;
        this.audio = audio;
        this.tone = tone;
        embedded = null;
        loadedCover = false;
        cover.clearImage();
        speed = 0f;
        badge = audio != null && audio.isPlaying() ? 0f : 1f;
        updateLabel();
        refresh();
    }

    /** False while the page is away: the music may go on, the disc does not need to. */
    void setShown(boolean shown) {
        if (this.shown == shown) return;
        this.shown = shown;
        lastFrame = 0;
        invalidate();
    }

    private void refresh() {
        if (audio == null) return;
        loadCover();
        final String name = audio.performer.isEmpty() ? audio.title : audio.title + ", " + audio.performer;
        final String description = getString(audio.isPlaying() ? R.string.MaktubFeedPause : R.string.MaktubFeedListen) + ": " + name;
        if (!description.contentEquals(getContentDescription() == null ? "" : getContentDescription())) setContentDescription(description);
        invalidate();
    }

    private void loadCover() {
        if (getWidth() == 0) return;
        if (audio.cover != null) {
            if (loadedCover) return;
            loadedCover = true;
            cover.setImage(audio.cover, "160_160", null, null, null, 0, "jpg", audio.message, 1);
            return;
        }
        final Bitmap found = audio.embeddedCover();
        if (found == null || found == embedded) return;
        embedded = found;
        cover.setImageBitmap(found);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        cover.onAttachedToWindow();
        // The player may have moved on while nobody listened.
        if (audio != null) badge = audio.isPlaying() ? 0f : 1f;
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cover.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float cx = w / 2f, cy = h / 2f, r = radius();
        if (r <= 0) return;
        body.setShader(new RadialGradient(cx, cy, r, new int[] {0xFF262A33, 0xFF15171D, 0xFF0A0B0F}, new float[] {0.3f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        // Two soft beams of light across the grooves. They stay where the lamp is: the disc turns under them.
        shine.setShader(new SweepGradient(cx, cy, new int[] {0, 0x30FFFFFF, 0, 0, 0x22FFFFFF, 0, 0}, new float[] {0.05f, 0.13f, 0.22f, 0.54f, 0.63f, 0.71f, 1f}));
        shine.setStrokeWidth(r * (0.97f - LABEL));
        cover.setRoundRadius(Math.round(r * LABEL));
        cover.setImageCoords(cx - r * LABEL, cy - r * LABEL, r * LABEL * 2, r * LABEL * 2);
        updateLabel();
        if (audio != null) loadCover();
    }

    private void updateLabel() {
        final float r = radius() * LABEL;
        if (r <= 0) return;
        final int[] colors = FeedMediaView.ground(tone);
        final float cx = getWidth() / 2f, cy = getHeight() / 2f;
        label.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r, androidx.core.graphics.ColorUtils.blendARGB(colors[0], 0xFFFFFFFF, 0.28f), colors[0], Shader.TileMode.CLAMP));
    }

    private float radius() {
        // Room for the loading ring.
        return Math.min(getWidth(), getHeight()) / 2f - dp(6);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (audio == null) return;
        final boolean still = FeedStyle.reducedMotion(), playing = audio.isPlaying(), loading = audio.isLoading();
        final long now = SystemClock.uptimeMillis();
        final float dt = lastFrame == 0 ? 0 : Math.min(48, now - lastFrame);
        lastFrame = now;
        final float wantedSpeed = playing && !loading && shown && !still ? 1f : 0f, wantedBadge = playing || loading ? 0f : 1f;
        speed = approach(speed, wantedSpeed, shown ? dt / SPIN_UP_MS : 1f);
        badge = approach(badge, wantedBadge, still ? 1f : dt / 180f);
        audio.angle = (audio.angle + speed * dt * 360f / TURN_MS) % 360f;

        final float cx = getWidth() / 2f, cy = getHeight() / 2f, r = radius();
        canvas.drawCircle(cx, cy, r, body);
        line.setStrokeWidth(Math.max(1f, dp(0.75f)));
        final int grooves = 15;
        for (int i = 0; i < grooves; i++) {
            final float at = LABEL + 0.05f + (0.95f - LABEL - 0.05f) * i / (grooves - 1);
            // Every fifth is the gap between two songs.
            line.setColor(i % 5 == 4 ? 0x2EFFFFFF : 0x12FFFFFF);
            canvas.drawCircle(cx, cy, r * at, line);
        }
        canvas.drawCircle(cx, cy, r * (LABEL + 0.97f) / 2f, shine);
        line.setColor(0x33FFFFFF);
        canvas.drawCircle(cx, cy, r - line.getStrokeWidth() / 2f, line);

        canvas.save();
        canvas.rotate(audio.angle, cx, cy);
        // Two marks in the grooves, or the turning of a plain disc could not be seen.
        line.setColor(0x30FFFFFF);
        line.setStrokeCap(Paint.Cap.ROUND);
        rect.set(cx - r * 0.83f, cy - r * 0.83f, cx + r * 0.83f, cy + r * 0.83f);
        canvas.drawArc(rect, 20, 34, false, line);
        rect.inset(r * 0.17f, r * 0.17f);
        canvas.drawArc(rect, 196, 48, false, line);
        final float lr = r * LABEL;
        canvas.drawCircle(cx, cy, lr, label);
        if (cover.hasImageLoaded()) {
            cover.draw(canvas);
        } else {
            line.setColor(0x3DFFFFFF);
            canvas.drawCircle(cx, cy, lr * 0.86f, line);
            final float icon = lr * 0.62f;
            // Off the centre, as print on a label is: the hole and the play sign sit there.
            FeedStyle.drawIcon(canvas, audio.voice ? MIC : NOTE, cx - icon / 2f, cy - lr * 0.8f, icon, 0xE6FFFFFF, false, 2f, fill);
        }
        canvas.restore();
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xFF0B0D12);
        canvas.drawCircle(cx, cy, Math.max(dp(2), r * 0.035f), fill);

        if (badge > 0f) {
            final float br = Math.min(dp(32), lr * 0.72f), size = br * 0.95f;
            final float scale = 0.8f + 0.2f * badge;
            canvas.save();
            canvas.scale(scale, scale, cx, cy);
            fill.setStyle(Paint.Style.FILL);
            fill.setColor(0xB312161E);
            fill.setAlpha((int) (0xB3 * badge));
            canvas.drawCircle(cx, cy, br, fill);
            if (FeedStyle.hasRim()) {
                line.setColor(FeedStyle.GLASS_RIM);
                canvas.drawCircle(cx, cy, br, line);
            }
            final int white = (int) (255 * badge) << 24 | 0xFFFFFF;
            FeedStyle.drawIcon(canvas, FeedStyle.PLAY, cx - size / 2f, cy - size / 2f, size, white, true, 1.6f, fill);
            canvas.restore();
        }
        if (loading) {
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(dp(3));
            final float inset = line.getStrokeWidth() / 2f, half = Math.min(getWidth(), getHeight()) / 2f - inset;
            rect.set(cx - half, cy - half, cx + half, cy + half);
            canvas.drawArc(rect, still ? -90 : (now % 1100) * 360f / 1100f, 90, false, line);
        }
        final boolean moving = speed > 0f || speed != wantedSpeed || badge != wantedBadge || loading && !still;
        if (moving && shown) postInvalidateOnAnimation();
        else lastFrame = 0;
    }

    private static float approach(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Button");
    }
}
