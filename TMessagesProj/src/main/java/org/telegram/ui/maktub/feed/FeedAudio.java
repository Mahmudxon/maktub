package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.text.TextUtils;
import android.view.View;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.audioinfo.AudioInfo;
import org.telegram.messenger.voip.VoIPService;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/**
 * A music file or a voice message of a post. The app's own player plays it, so the
 * notification and the audio focus work as they do for a chat.
 */
final class FeedAudio {

    private static final int[] EVENTS = {
        NotificationCenter.messagePlayingDidStart, NotificationCenter.messagePlayingDidReset, NotificationCenter.messagePlayingPlayStateChanged,
        NotificationCenter.messagePlayingProgressDidChanged, NotificationCenter.messagePlayingDidSeek
    };

    final MessageObject message;
    final boolean voice;
    final String title, performer;
    final int duration;
    /** The file's own cover, or null. */
    ImageLocation cover;
    /** The cover found inside the file once it has been opened for playing. */
    private Bitmap embedded;
    /** How far the disc has turned: it stops where it is, also while its page is away. */
    float angle;

    FeedAudio(MessageObject message) {
        this.message = message;
        voice = message.isVoice();
        final String name = voice ? null : message.getMusicTitle(false), author = voice ? null : message.getMusicAuthor(false);
        title = voice ? getString(R.string.MaktubFeedVoice) : TextUtils.isEmpty(name) ? getString(R.string.MaktubFeedAudio) : name;
        performer = author == null ? "" : author;
        duration = (int) Math.round(message.getDuration());
        final TLRPC.Document document = message.getDocument();
        final TLRPC.PhotoSize thumb = document == null || voice ? null : FileLoader.getClosestPhotoSizeWithSize(document.thumbs, 320);
        if (thumb != null && !(thumb instanceof TLRPC.TL_photoSizeEmpty)) cover = ImageLocation.getForDocument(thumb, document);
    }

    /** True while the player holds this file: playing, paused or still loading it. */
    boolean isCurrent() {
        final MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        return playing != null && playing.currentAccount == message.currentAccount && playing.getId() == message.getId() && playing.getDialogId() == message.getDialogId();
    }

    boolean isPlaying() {
        return isCurrent() && !MediaController.getInstance().isMessagePaused();
    }

    boolean isLoading() {
        if (!isCurrent()) return false;
        final MediaController controller = MediaController.getInstance();
        return controller.isDownloadingCurrentMessage() || !controller.isMessagePaused() && controller.isBuffering();
    }

    float progress() {
        return isCurrent() ? Math.max(0f, Math.min(1f, MediaController.getInstance().getPlayingMessageObject().audioProgress)) : 0f;
    }

    Bitmap embeddedCover() {
        if (embedded == null && !voice && isCurrent()) {
            final AudioInfo info = MediaController.getInstance().getAudioInfo();
            final Bitmap bitmap = info == null ? null : info.getCover();
            if (bitmap != null && !bitmap.isRecycled()) {
                final float scale = Math.min(1f, 360f / Math.max(bitmap.getWidth(), bitmap.getHeight()));
                embedded = Bitmap.createScaledBitmap(bitmap, Math.max(1, Math.round(bitmap.getWidth() * scale)), Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
            }
        }
        return embedded;
    }

    /** The Feed itself started this playback; the same file played from a chat has a message object of its own. */
    boolean isOurs() {
        return MediaController.getInstance().getPlayingMessageObject() == message;
    }

    /** It has just been played to its end: the player says so before it goes on to anything else. */
    boolean hasEnded() {
        return isOurs() && message.audioProgress >= 1f;
    }

    /** Play, pause, or give up a download. */
    void toggle() {
        final MediaController controller = MediaController.getInstance();
        if (!isCurrent()) play();
        else if (controller.isDownloadingCurrentMessage()) stopLoading();
        else if (controller.isMessagePaused()) controller.playMessage(controller.getPlayingMessageObject());
        else controller.pauseMessage(controller.getPlayingMessageObject());
    }

    /** Plays this file alone. The page goes on to the post's next one itself, and nothing follows the last. */
    void play() {
        final ArrayList<MessageObject> list = new ArrayList<>();
        list.add(message);
        final MediaController.PlaylistGlobalSearchParams alone = new MediaController.PlaylistGlobalSearchParams("", message.getDialogId(), 0, 0, null);
        alone.endReached = true;
        MediaController.getInstance().setPlaylist(list, message, 0, true, alone);
    }

    void stop() {
        if (isOurs()) MediaController.getInstance().cleanupPlayer(true, true);
    }

    /** A call, or something the user plays in this app: music must not start by itself over it. */
    static boolean isBusy() {
        return isAnythingPlaying() || VoIPService.getSharedInstance() != null || VoIPService.callIShouldHavePutIntoIntent != null
            || system().getMode() != AudioManager.MODE_NORMAL;
    }

    private static AudioManager system() {
        return (AudioManager) ApplicationLoader.applicationContext.getSystemService(Context.AUDIO_SERVICE);
    }

    /** Also true for a moment after the Feed's own last sound. */
    static boolean isOtherAppPlaying() {
        return system().isMusicActive();
    }

    void stopLoading() {
        FileLoader.getInstance(message.currentAccount).cancelLoadFile(message.getDocument());
        MediaController.getInstance().cleanupPlayer(true, true);
    }

    void seek(float progress) {
        if (isCurrent()) MediaController.getInstance().seekToProgress(MediaController.getInstance().getPlayingMessageObject(), progress);
    }

    /** Anything the app's player is playing now, also from a chat. */
    static boolean isAnythingPlaying() {
        final MediaController controller = MediaController.getInstance();
        return controller.getPlayingMessageObject() != null && !controller.isMessagePaused();
    }

    /** The user turned a video's sound on: it takes the place of the music. */
    static void pauseAnything() {
        final MediaController controller = MediaController.getInstance();
        if (isAnythingPlaying()) controller.pauseMessage(controller.getPlayingMessageObject(), false);
    }

    /** Calls back on every change of the player, for as long as the view is attached. */
    static void listen(View view, int account, Runnable changed) {
        for (int event : EVENTS) NotificationCenter.getInstance(account).listen(view, event, args -> changed.run());
    }
}
