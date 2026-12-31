package org.telegram.ui.maktub.feed;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.net.Uri;
import android.view.TextureView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.ui.Components.VideoPlayer;

import java.io.File;

/** The video of one page: loaded and played only while the page is settled. */
final class FeedVideo extends TextureView {

    interface Listener {
        default void onProgress(float progress) {
        }

        default void onBuffering(boolean buffering) {
        }

        default void onFailed() {
        }

        /** Music or a voice message plays: the video must go on without its sound. */
        void onSilenced();
    }

    private final int account;
    private VideoPlayer player;
    private FeedItem.Media media;
    private Listener listener;
    private boolean playing, firstFrame, muted = true;
    private int videoWidth, videoHeight;
    private boolean fit;

    private final Runnable progress = new Runnable() {
        @Override
        public void run() {
            if (player == null || !playing) return;
            final long duration = player.getDuration();
            if (duration > 0 && listener != null) listener.onProgress(Math.min(1f, player.getCurrentPosition() / (float) duration));
            postOnAnimationDelayed(this, 33);
        }
    };

    FeedVideo(Context context, int account) {
        super(context);
        this.account = account;
        setOpaque(false);
        setAlpha(0f);
        FeedAudio.listen(this, account, this::giveWay);
    }

    /** Never two sounds at once: whatever was started last is heard. */
    private void giveWay() {
        if (playing && !muted && listener != null && FeedAudio.isAnythingPlaying()) listener.onSilenced();
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    /** {@code fit}: the whole picture, not cropped to the page. */
    void setMedia(FeedItem.Media media, boolean fit) {
        if (this.media == media) {
            this.fit = fit;
            applyMatrix();
            return;
        }
        release();
        this.media = media;
        this.fit = fit;
        videoWidth = media == null ? 0 : media.width;
        videoHeight = media == null ? 0 : media.height;
        applyMatrix();
    }

    private Uri uri() throws Exception {
        if (media.localVideo != null) return media.localVideo;
        final File file = FileLoader.getInstance(account).getPathToAttach(media.video);
        if (file != null && file.exists() && file.length() >= media.video.size) return Uri.fromFile(file);
        return VideoPlayer.VideoUri.getUri(account, media.video, FileLoader.getInstance(account).getFileReference(media.parent));
    }

    private void prepare() {
        if (player != null || media == null) return;
        try {
            final Uri uri = uri();
            player = new VideoPlayer(false, false);
            player.setDelegate(new VideoPlayer.VideoPlayerDelegate() {
                @Override
                public void onStateChanged(boolean playWhenReady, int playbackState) {
                    // The second try starts to play by itself, even on a page that was left meanwhile.
                    if (playWhenReady && !playing && player != null) player.setPlayWhenReady(false);
                    // Not the player's own repeat: at its seam a trimmed clip's decoders start anew while the sound already runs,
                    // and the late pictures are all skipped, in a short clip on every round. A seek starts both together.
                    if (playbackState == 4 && firstFrame && player != null) player.seekTo(0);
                    if (listener != null) listener.onBuffering(playbackState == 2);
                }

                @Override
                public void onError(VideoPlayer failed, Exception e) {
                    FileLog.e(e);
                    if (failed != player) return;
                    release();
                    if (listener != null) listener.onFailed();
                }

                @Override
                public void onVideoSizeChanged(int width, int height, int rotation, float ratio) {
                    if (width <= 0 || height <= 0) return;
                    final boolean turned = rotation == 90 || rotation == 270;
                    videoWidth = turned ? height : Math.round(width * ratio);
                    videoHeight = turned ? width : height;
                    applyMatrix();
                }

                @Override
                public void onRenderedFirstFrame() {
                    if (firstFrame) return;
                    firstFrame = true;
                    animate().alpha(1f).setDuration(160).start();
                }

                @Override
                public boolean onSurfaceDestroyed(SurfaceTexture surfaceTexture) {
                    return false;
                }
            });
            player.setTextureView(this);
            player.preparePlayer(uri, "other");
            // The player exists only from here on.
            player.setMute(muted);
            player.handleAudioFocus(!muted);
            player.setPlayWhenReady(false);
        } catch (Exception e) {
            FileLog.e(e);
            release();
            if (listener != null) listener.onFailed();
        }
    }

    void play() {
        prepare();
        if (player == null || playing) return;
        playing = true;
        giveWay();
        player.setPlayWhenReady(true);
        setKeepScreenOn(true);
        postOnAnimation(progress);
    }

    void pause() {
        if (!playing) return;
        playing = false;
        removeCallbacks(progress);
        setKeepScreenOn(false);
        if (player != null) player.setPlayWhenReady(false);
    }

    boolean isPlaying() {
        return playing;
    }

    void setMuted(boolean muted) {
        this.muted = muted;
        if (player == null) return;
        // Sound takes the audio focus, so music in another app stops; a silent video leaves it alone.
        player.handleAudioFocus(!muted);
        player.setMute(muted);
    }

    void release() {
        pause();
        if (player != null) {
            player.releasePlayer(true);
            player = null;
        }
        firstFrame = false;
        animate().cancel();
        setAlpha(0f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        applyMatrix();
    }

    private void applyMatrix() {
        final int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || videoWidth <= 0 || videoHeight <= 0) return;
        final float sx = w / (float) videoWidth, sy = h / (float) videoHeight;
        final float scale = fit ? Math.min(sx, sy) : Math.max(sx, sy);
        final Matrix matrix = new Matrix();
        matrix.setScale(scale / sx, scale / sy, w / 2f, h / 2f);
        setTransform(matrix);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        // After a failed decoder the player takes the view out and puts it back for a second try: only a view that stays out lets go.
        AndroidUtilities.runOnUIThread(() -> {
            if (!isAttachedToWindow()) release();
        });
    }
}
