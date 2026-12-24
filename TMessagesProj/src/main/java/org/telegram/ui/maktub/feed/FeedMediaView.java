package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Outline;
import android.graphics.Path;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.LocaleController;

import java.util.ArrayList;

/**
 * The picture behind a page: one photo or video, an album whose pictures lie side by side, or a coloured ground for a text post.
 * A picture that would lose too much when cropped to the page is shown whole over its own blur.
 * The pager moves an album: this view only shows the position it is given.
 */
final class FeedMediaView extends FrameLayout {

    interface Listener {
        void onMediaChanged(int index);
    }

    private static final float MIN_VISIBLE = 0.6f;
    /** How far a moving picture stays behind its card. */
    static final float LAG = 0.26f;
    // The design's blue ground and its relatives in the other avatar tones: blue, teal, green, amber, orange, pink, violet.
    private static final int[][] GROUNDS = {
        {0xFF0A62EE, 0xFF07245C}, {0xFF0B8A82, 0xFF053A3C}, {0xFF2F8A3C, 0xFF0C3A24}, {0xFFB37A00, 0xFF4B2A06},
        {0xFFD2571B, 0xFF541B12}, {0xFFC2347C, 0xFF4C0F3C}, {0xFF6A4DE0, 0xFF22155C}
    };

    private static final class Slot {
        final ImageReceiver image, blur;
        FeedItem.Media media;
        boolean fit;

        Slot(FeedMediaView parent) {
            image = new ImageReceiver(parent);
            blur = new ImageReceiver(parent);
            image.setAllowLoadingOnAttachedOnly(true);
            blur.setAllowLoadingOnAttachedOnly(true);
        }
    }

    final FeedVideo video;
    private final ArrayList<Slot> slots = new ArrayList<>();
    private ArrayList<FeedItem.Media> media = new ArrayList<>();
    private final Paint ground = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rings = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint();
    private int tone;
    private boolean attached;
    private Listener listener;

    /** Holds the video, and moves and rounds it as a picture. */
    private final FrameLayout frame;
    private final Path clip = new Path();
    private float position, frameRadius;
    private int current;

    FeedMediaView(Context context, int account) {
        super(context);
        setWillNotDraw(false);
        rings.setStyle(Paint.Style.STROKE);
        rings.setStrokeWidth(dp(1.5f));
        rings.setColor(0x17FFFFFF);
        shade.setColor(0x66060A12);
        video = new FeedVideo(context, account);
        frame = new FrameLayout(context);
        frame.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), frameRadius);
            }
        });
        frame.addView(video, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        addView(frame, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    static int toneOf(FeedItem item) {
        return Math.floorMod(item.tone != 0 || item.peer == null ? item.tone : (int) (item.dialogId % 7), GROUNDS.length);
    }

    static int[] ground(int tone) {
        return GROUNDS[tone];
    }

    void bind(FeedItem item) {
        final ArrayList<FeedItem.Media> pictures = item.media;
        tone = toneOf(item);
        if (media != pictures || slots.size() != pictures.size()) {
            unbind();
            media = pictures;
            for (int i = 0; i < media.size(); i++) {
                final Slot slot = new Slot(this);
                slot.media = media.get(i);
                slots.add(slot);
                if (attached) {
                    slot.image.onAttachedToWindow();
                    slot.blur.onAttachedToWindow();
                }
            }
        }
        updateGround();
        layoutSlots();
        updateVideo();
        invalidate();
    }

    void unbind() {
        video.setMedia(null, false);
        for (Slot slot : slots) {
            slot.image.onDetachedFromWindow();
            slot.blur.onDetachedFromWindow();
            slot.image.cancelLoadImage();
            slot.image.clearImage();
            slot.blur.clearImage();
        }
        slots.clear();
        media = new ArrayList<>();
        position = 0f;
        current = 0;
        placeVideo();
    }

    FeedItem.Media getCurrentMedia() {
        return current < media.size() ? media.get(current) : null;
    }

    private void updateVideo() {
        final FeedItem.Media now = getCurrentMedia();
        final boolean isVideo = now != null && now.isVideo() && !now.spoiler;
        video.setMedia(isVideo ? now : null, isVideo && slots.get(current).fit);
        video.setVisibility(isVideo ? VISIBLE : GONE);
    }

    private void updateGround() {
        if (getHeight() == 0) return;
        final int[] colors = GROUNDS[tone];
        ground.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), colors[0], colors[1], Shader.TileMode.CLAMP));
    }

    private void layoutSlots() {
        final int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        for (int i = 0; i < slots.size(); i++) {
            final Slot slot = slots.get(i);
            final float aspect = slot.media.aspect(), page = w / (float) h;
            final float visible = Math.min(aspect / page, page / aspect);
            slot.fit = visible < MIN_VISIBLE;
            slot.image.setAspectFit(slot.fit);
            slot.image.setImageCoords(0, 0, w, h);
            slot.blur.setImageCoords(0, 0, w, h);
        }
        loadSlots();
    }

    /** Loads the shown picture and its neighbours; the rest of an album waits until it is near. */
    private void loadSlots() {
        for (int i = 0; i < slots.size(); i++) {
            final Slot slot = slots.get(i);
            if (Math.abs(i - current) > 1 || slot.image.hasImageSet() || slot.blur.hasImageSet()) continue;
            final FeedItem.Media item = slot.media;
            final String filter = Math.max(1, Math.round(getWidth() / AndroidUtilities.density)) + "_" + Math.max(1, Math.round(getHeight() / AndroidUtilities.density));
            if (slot.fit || item.spoiler) {
                slot.blur.setImage(item.blur, "40_80_b2", null, null, item.stripped, 0, "jpg", item.parent, 0);
            }
            if (item.spoiler) continue;
            slot.image.setCrossfadeWithOldImage(true);
            // ImageLoader drops the picture itself when its preview is the same location object.
            final ImageLocation preview = item.thumb != null ? item.thumb : item.blur != item.image ? item.blur : null;
            slot.image.setImage(item.image, filter, preview, preview == null || item.thumb != null ? null : "40_80_b", item.stripped, 0, "jpg", item.parent, 0);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateGround();
        layoutSlots();
        updateVideo();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int w = getWidth(), h = getHeight();
        if (slots.isEmpty()) {
            canvas.drawRect(0, 0, w, h, ground);
            final int step = dp(40), radius = dp(11);
            for (int y = step / 2; y < h + step; y += step) {
                for (int x = step / 2; x < w + step; x += step) canvas.drawCircle(x, y, radius, rings);
            }
            return;
        }
        canvas.drawColor(FeedStyle.BACKGROUND);
        final boolean still = FeedStyle.reducedMotion();
        for (int i = 0; i < slots.size(); i++) {
            final float offset = i - position, lift = FeedPage.lift(offset);
            if (Math.abs(offset) >= 1f) continue;
            final Slot slot = slots.get(i);
            canvas.save();
            // The same movement as between two pages: a rounded card, and a picture that lags behind it.
            canvas.translate(offset * across(), 0);
            if (lift > 0) {
                final float scale = 1f - 0.045f * lift, radius = dp(30) * lift;
                canvas.scale(scale, scale, w / 2f, h / 2f);
                clip.rewind();
                clip.addRoundRect(0, 0, w, h, radius, radius, Path.Direction.CW);
                canvas.clipPath(clip);
            } else {
                canvas.clipRect(0, 0, w, h);
            }
            if (!still && offset != 0) {
                canvas.translate(-offset * across() * LAG, 0);
                canvas.scale(1f + Math.abs(offset) * 0.1f, 1f + Math.abs(offset) * 0.1f, w / 2f, h / 2f);
            }
            if (slot.fit || slot.media.spoiler) {
                slot.blur.draw(canvas);
                canvas.drawRect(0, 0, w, h, shade);
            }
            if (!slot.media.spoiler) slot.image.draw(canvas);
            canvas.restore();
        }
    }

    /** The picture on screen; between two of them a fraction. */
    void setPosition(float at) {
        if (position == at || media.isEmpty()) return;
        position = at;
        final int nearest = Math.max(0, Math.min(media.size() - 1, Math.round(at)));
        if (nearest != current) {
            current = nearest;
            loadSlots();
            updateVideo();
            if (listener != null) listener.onMediaChanged(current);
        }
        placeVideo();
        invalidate();
    }

    /** From one picture to the next one: to the right, or to the left where one reads that way. */
    private float across() {
        return LocaleController.isRTL ? -getWidth() : getWidth();
    }

    private void placeVideo() {
        final float offset = current - position, lift = FeedPage.lift(offset), away = Math.abs(offset);
        final boolean still = FeedStyle.reducedMotion();
        frame.setTranslationX(offset * across());
        frame.setScaleX(1f - 0.045f * lift);
        frame.setScaleY(1f - 0.045f * lift);
        video.setTranslationX(still ? 0 : -offset * across() * LAG);
        video.setScaleX(still ? 1f : 1f + away * 0.1f);
        video.setScaleY(still ? 1f : 1f + away * 0.1f);
        final float radius = dp(30) * lift;
        if (radius == frameRadius) return;
        frameRadius = radius;
        frame.setClipToOutline(radius > 0);
        frame.invalidateOutline();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        for (Slot slot : slots) {
            slot.image.onAttachedToWindow();
            slot.blur.onAttachedToWindow();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        attached = false;
        for (Slot slot : slots) {
            slot.image.onDetachedFromWindow();
            slot.blur.onDetachedFromWindow();
        }
    }
}
