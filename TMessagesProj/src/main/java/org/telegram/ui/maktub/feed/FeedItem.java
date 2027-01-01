package org.telegram.ui.maktub.feed;

import android.graphics.drawable.BitmapDrawable;
import android.net.Uri;

import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.ads.FeedAd;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_stories;

import java.util.ArrayList;

/** One page of the Feed. */
final class FeedItem {

    static final int POST = 0;
    static final int STORY = 1;
    static final int AD = 2;
    static final int END = 3;

    /** A picture or a video of a page. */
    static final class Media {
        ImageLocation image, thumb, blur;
        BitmapDrawable stripped;
        TLRPC.Document video;
        /** A video that needs no Telegram file (sample data). */
        Uri localVideo;
        int width, height;
        double duration;
        /** Hidden until the user taps it. */
        boolean spoiler;
        Object parent;
        MessageObject message;

        boolean isVideo() {
            return video != null || localVideo != null;
        }

        float aspect() {
            return width > 0 && height > 0 ? width / (float) height : 1f;
        }
    }

    final int type;
    final String key;
    long dialogId;
    int id, date;

    /** The post, or the first message of an album. */
    MessageObject message;
    ArrayList<MessageObject> album;
    TL_stories.PeerStories peerStories;
    TL_stories.StoryItem story;
    FeedAd ad;

    String author = "";
    /** User or chat for the avatar; null in sample data, which has only a tone and initials. */
    TLObject peer;
    int tone;

    /** The whole text and its entities; the page styles it. */
    String text = "";
    ArrayList<TLRPC.MessageEntity> entities;
    final ArrayList<Media> media = new ArrayList<>();
    /** Music files or a voice message: each is a disc. */
    final ArrayList<FeedAudio> audio = new ArrayList<>();
    /** The picture or disc last looked at. */
    int shown;
    /** The poll of the post, or null. {@link #text} is what comes with it. */
    FeedPoll poll;
    /** What a post is when it has neither text nor pictures: "File", "Location" and the like. */
    CharSequence fallbackLabel;
    String linkSite, linkTitle, linkDescription, linkUrl;

    /** The post this one answers, or null. */
    FeedReply reply;

    boolean recommended, joined, joinPending;
    String similarTo;
    /** Whose profile the channel is on, when it is a contact's. */
    String contactName;

    boolean noforwards, canComment, saved;
    int reactions, comments, shares, views;
    /** The user's own reaction emoji, or null. */
    String myReaction;
    /** Counts by emoji. */
    final ArrayList<TLRPC.ReactionCount> reactionCounts = new ArrayList<>();

    int segments, segment;

    FeedItem(int type, String key) {
        this.type = type;
        this.key = key;
    }

    static String keyOf(long dialogId, long id) {
        return dialogId + "_" + id;
    }

    boolean hasAudio() {
        return !audio.isEmpty();
    }

    /** How many pictures or discs lie side by side on this page. */
    int stops() {
        return Math.max(1, Math.max(media.size(), audio.size()));
    }

    /** The message of the picture or disc on screen; an album has several. */
    int shownId() {
        final MessageObject object = shown < media.size() ? media.get(shown).message : shown < audio.size() ? audio.get(shown).message : null;
        return object == null ? id : object.getId();
    }

    /** The page must not be captured: the post, or the one it shows in its card, is protected. */
    boolean isProtected() {
        return noforwards || reply != null && reply.state == FeedReply.READY && reply.isProtected;
    }

    boolean isTextOnly() {
        return media.isEmpty();
    }

    boolean hasVideo() {
        for (int i = 0; i < media.size(); i++) {
            if (media.get(i).isVideo()) return true;
        }
        return false;
    }

    /** Organic pages are the ones that count towards the distance between two ads. */
    boolean isOrganic() {
        return type == POST || type == STORY;
    }

    ArrayList<MessageObject> messages() {
        if (album != null) return album;
        ArrayList<MessageObject> list = new ArrayList<>(1);
        if (message != null) list.add(message);
        return list;
    }
}
