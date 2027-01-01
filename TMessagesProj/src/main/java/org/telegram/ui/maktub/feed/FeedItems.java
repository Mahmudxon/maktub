package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.LocaleController.getString;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.Components.poll.PollUtils;

import java.util.ArrayList;

/** Builds pages from Telegram's posts and stories. */
final class FeedItems {

    /** True for a message that can be a page at all. */
    static boolean isShowable(int account, TLRPC.Message message) {
        if (message == null || message.id <= 0 || message instanceof TLRPC.TL_messageService || message instanceof TLRPC.TL_messageEmpty) return false;
        if (message.ttl != 0 || message.media != null && message.media.ttl_seconds != 0) return false;
        final MessagesController controller = MessagesController.getInstance(account);
        if (message.restriction_reason != null && !message.restriction_reason.isEmpty()
            && (controller.getRestrictionReason(message.restriction_reason) != null || controller.isSensitive(message.restriction_reason))) return false;
        return true;
    }

    /** True for a channel whose posts the Feed may show. */
    static boolean isShowable(int account, TLRPC.Chat chat) {
        if (!ChatObject.isChannelAndNotMegaGroup(chat) || chat instanceof TLRPC.TL_channelForbidden || chat.kicked) return false;
        final MessagesController controller = MessagesController.getInstance(account);
        return controller.getRestrictionReason(chat.restriction_reason) == null && !controller.isSensitive(chat.restriction_reason);
    }

    /** True for a channel the Feed may offer to somebody who has not joined it. */
    static boolean isRecommendable(int account, TLRPC.Chat chat) {
        return isShowable(account, chat) && ChatObject.isNotInChat(chat) && ChatObject.isPublic(chat) && !chat.scam && !chat.fake && !chat.restricted;
    }

    /** The post these messages are a copy of, when the header of the forward tells it, or their own key. */
    static String originOf(ArrayList<TLRPC.Message> messages) {
        final TLRPC.Message first = messages.get(0);
        final TLRPC.MessageFwdHeader from = first.fwd_from;
        final boolean isCopy = from != null && from.from_id != null && from.from_id.channel_id != 0 && from.channel_post != 0;
        return isCopy ? FeedItem.keyOf(-from.from_id.channel_id, from.channel_post) : FeedItem.keyOf(-first.peer_id.channel_id, first.id);
    }

    /** The whole of the item's rich message has come: its pictures and words take the place of the first part's. */
    static void completeRich(FeedItem item) {
        final FeedRich rich = FeedRich.of(item.message.messageOwner.rich_message);
        item.media.clear();
        addPictures(item, item.message, rich);
        item.text = rich.text();
        item.entities = rich.entities;
        if (!item.media.isEmpty() || !TextUtils.isEmpty(item.text)) item.fallbackLabel = null;
    }

    /** What the planner tells posts apart by. */
    static int kindOf(ArrayList<TLRPC.Message> messages) {
        final TLRPC.Message first = messages.get(0);
        if (first.rich_message != null) {
            final ArrayList<FeedRich.Picture> pictures = FeedRich.of(first.rich_message).pictures;
            return pictures.isEmpty() ? FeedPlanner.TEXT : pictures.size() > 1 ? FeedPlanner.ALBUM : pictures.get(0).video ? FeedPlanner.VIDEO : FeedPlanner.PHOTO;
        }
        if (MessageObject.isMusicMessage(first) || MessageObject.isVoiceMessage(first)) return FeedPlanner.AUDIO;
        if (messages.size() > 1) return FeedPlanner.ALBUM;
        if (MessageObject.isVideoMessage(first) || MessageObject.isGifMessage(first) || MessageObject.isRoundVideoMessage(first)) return FeedPlanner.VIDEO;
        return first.media != null && (first.media.photo != null || first.media.webpage != null && first.media.webpage.photo != null) ? FeedPlanner.PHOTO : FeedPlanner.TEXT;
    }

    /** {@code messages}: one post, or an album's messages by id. */
    static FeedItem post(int account, ArrayList<TLRPC.Message> messages) {
        final ArrayList<MessageObject> objects = new ArrayList<>();
        for (int i = 0; i < messages.size(); i++) {
            objects.add(new MessageObject(account, messages.get(i), false, true));
        }
        final MessageObject first = objects.get(0);
        final FeedItem item = new FeedItem(FeedItem.POST, FeedItem.keyOf(first.getDialogId(), first.getId()));
        item.message = first;
        item.album = objects.size() > 1 ? objects : null;
        item.dialogId = first.getDialogId();
        item.id = first.getId();
        item.date = first.messageOwner.date;

        final MessagesController controller = MessagesController.getInstance(account);
        final TLRPC.Chat chat = controller.getChat(-item.dialogId);
        if (chat != null) {
            item.peer = chat;
            item.author = chat.title;
            item.joined = !ChatObject.isNotInChat(chat);
        }
        item.noforwards = controller.isPeerNoForwards(item.dialogId);
        for (int i = 0; i < objects.size(); i++) {
            final MessageObject object = objects.get(i);
            final TLRPC.Message owner = object.messageOwner;
            item.noforwards |= owner.noforwards;
            if (owner.rich_message != null) {
                final FeedRich rich = FeedRich.of(owner.rich_message);
                if (TextUtils.isEmpty(item.text)) {
                    item.text = rich.text();
                    item.entities = rich.entities;
                }
                addPictures(item, object, rich);
                if (item.reply == null) item.reply = FeedReply.of(account, object);
                continue;
            }
            if (TextUtils.isEmpty(item.text) && !TextUtils.isEmpty(owner.message)) {
                item.text = owner.message;
                item.entities = owner.entities;
            }
            if (item.reply == null) item.reply = FeedReply.of(account, object);
            if (object.isMusic() || object.isVoice()) item.audio.add(new FeedAudio(object));
            else addMedia(item, object);
        }
        updatePoll(item);
        final TLRPC.MessageMedia media = first.messageOwner.media;
        if (media != null && media.webpage instanceof TLRPC.TL_webPage) {
            final TLRPC.WebPage page = media.webpage;
            item.linkSite = !TextUtils.isEmpty(page.site_name) ? page.site_name : AndroidUtilities.getHostAuthority(page.url);
            item.linkTitle = !TextUtils.isEmpty(page.title) ? page.title : page.author;
            item.linkDescription = page.description;
            item.linkUrl = page.url;
        }
        if (item.poll == null && item.media.isEmpty() && !item.hasAudio() && TextUtils.isEmpty(item.text)) {
            // A file, a place: the app's own words for it, and a tap shows it in the channel.
            item.fallbackLabel = first.messageOwner.rich_message != null || TextUtils.isEmpty(first.messageText) ? getString(R.string.MaktubFeedPost) : first.messageText.toString();
        }
        updateCounters(item);
        return item;
    }

    /** The poll as the message has it now, with the ticks the user has made. */
    static void updatePoll(FeedItem item) {
        final MessageObject message = item.message;
        if (!(message.messageOwner.media instanceof TLRPC.TL_messageMediaPoll)) return;
        final int restricted = PollUtils.getVoteRestrictedFlags(message) & ~PollUtils.VOTE_RESTRICTED_BY_POLL_CLOSED_FLAG;
        item.poll = FeedPoll.of(message.messageOwner, UserConfig.getInstance(message.currentAccount).getClientUserId(), restricted != 0,
            SendMessagesHelper.getInstance(message.currentAccount).isSendingVote(message), item.poll);
        final TLRPC.MessageMedia attached = ((TLRPC.TL_messageMediaPoll) message.messageOwner.media).attached_media;
        if (item.poll != null) item.poll.attachment = attached != null && !(attached instanceof TLRPC.TL_messageMediaEmpty) && item.media.isEmpty();
    }

    /** The message's picture or video, or null. */
    static FeedItem.Media pictureOf(MessageObject message) {
        final FeedItem holder = new FeedItem(FeedItem.POST, "");
        if (message.messageOwner.rich_message != null) addPictures(holder, message, FeedRich.of(message.messageOwner.rich_message));
        else addMedia(holder, message);
        return holder.media.isEmpty() ? null : holder.media.get(0);
    }

    /** The pictures and videos of a rich message, wherever in it they stand: an album like any other. */
    private static void addPictures(FeedItem item, MessageObject message, FeedRich rich) {
        final TL_iv.RichMessage source = message.messageOwner.rich_message;
        for (FeedRich.Picture picture : rich.pictures) {
            final TLRPC.Document video = picture.video ? AndroidUtilities.findDocument(source.documents, picture.id) : null;
            final TLRPC.Photo photo = picture.video ? null : AndroidUtilities.findPhoto(source.photos, picture.id);
            final FeedItem.Media media = photo(photo, video);
            if (media == null) continue;
            media.message = message;
            media.parent = message;
            media.spoiler = picture.spoiler;
            item.media.add(media);
        }
    }

    private static void addMedia(FeedItem item, MessageObject message) {
        if (message.isSticker() || message.isAnimatedSticker()) return;
        final TLRPC.MessageMedia media = message.messageOwner.media;
        if (media == null) return;
        if (media instanceof TLRPC.TL_messageMediaPoll) {
            addAttached(item, message, ((TLRPC.TL_messageMediaPoll) media).attached_media);
            return;
        }
        TLRPC.Photo photo = media.photo;
        TLRPC.Document document = message.isVideo() || message.isGif() || message.isRoundVideo() ? message.getDocument() : null;
        if (media.webpage != null) {
            photo = media.webpage.photo;
            document = null;
        } else if (photo == null && document == null && media.document != null && media.document.mime_type != null && media.document.mime_type.startsWith("image/")) {
            // A picture sent as a file: its thumbnail is all a page needs.
            final FeedItem.Media picture = new FeedItem.Media();
            fillThumbs(picture, media.document.thumbs, media.document);
            if (picture.image == null) return;
            finish(item, picture, message);
            return;
        }
        final FeedItem.Media result = photo(photo, document);
        if (result != null) finish(item, result, message);
    }

    /** The picture or video that comes with a poll. */
    private static void addAttached(FeedItem item, MessageObject message, TLRPC.MessageMedia attached) {
        if (attached == null) return;
        final TLRPC.Document document = attached.document;
        final boolean video = MessageObject.isVideoDocument(document) || MessageObject.isGifDocument(document);
        FeedItem.Media media = photo(attached.photo, video ? document : null);
        if (media == null && document != null && document.mime_type != null && document.mime_type.startsWith("image/") && !MessageObject.isStickerDocument(document)) {
            media = new FeedItem.Media();
            fillThumbs(media, document.thumbs, document);
            if (media.image == null) return;
        }
        if (media == null) return;
        finish(item, media, message);
        media.spoiler = attached.spoiler;
    }

    private static void finish(FeedItem item, FeedItem.Media media, MessageObject message) {
        media.message = message;
        media.parent = message;
        media.stripped = message.strippedThumb;
        media.spoiler = message.hasMediaSpoilers();
        item.media.add(media);
    }

    private static FeedItem.Media photo(TLRPC.Photo photo, TLRPC.Document document) {
        final FeedItem.Media media = new FeedItem.Media();
        if (document != null) {
            media.video = document;
            fillThumbs(media, document.thumbs, document);
            for (int i = 0; i < document.attributes.size(); i++) {
                final TLRPC.DocumentAttribute attribute = document.attributes.get(i);
                if (attribute instanceof TLRPC.TL_documentAttributeVideo) {
                    media.width = attribute.w;
                    media.height = attribute.h;
                    media.duration = attribute.duration;
                }
            }
            return media;
        }
        if (photo == null || photo.sizes == null || photo.sizes.isEmpty()) return null;
        final TLRPC.PhotoSize large = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, AndroidUtilities.getPhotoSize());
        if (large == null) return null;
        final TLRPC.PhotoSize small = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, 320, false, large, true);
        final TLRPC.PhotoSize tiny = FileLoader.getClosestPhotoSizeWithSize(photo.sizes, 90);
        media.image = ImageLocation.getForPhoto(large, photo);
        media.thumb = small == null || small == large ? null : ImageLocation.getForPhoto(small, photo);
        media.blur = ImageLocation.getForPhoto(tiny != null ? tiny : large, photo);
        media.width = large.w;
        media.height = large.h;
        return media;
    }

    private static void fillThumbs(FeedItem.Media media, ArrayList<TLRPC.PhotoSize> thumbs, TLRPC.Document document) {
        final TLRPC.PhotoSize large = FileLoader.getClosestPhotoSizeWithSize(thumbs, AndroidUtilities.getPhotoSize(), false, null, true);
        if (large == null) return;
        final TLRPC.PhotoSize tiny = FileLoader.getClosestPhotoSizeWithSize(thumbs, 90);
        media.image = ImageLocation.getForDocument(large, document);
        media.blur = ImageLocation.getForDocument(tiny != null ? tiny : large, document);
        media.width = large.w;
        media.height = large.h;
    }

    /** Reactions, comments, shares and views as the message has them now. */
    static void updateCounters(FeedItem item) {
        if (item.message == null) return;
        final TLRPC.Message owner = item.message.messageOwner;
        item.views = owner.views;
        item.shares = owner.forwards;
        item.comments = owner.replies != null && owner.replies.comments ? owner.replies.replies : 0;
        item.canComment = owner.replies != null && owner.replies.comments;
        setReactions(item, owner.reactions);
    }

    static void setReactions(FeedItem item, TLRPC.MessageReactions reactions) {
        item.reactions = 0;
        item.reactionCounts.clear();
        item.myReaction = null;
        if (reactions == null) return;
        for (int i = 0; i < reactions.results.size(); i++) {
            final TLRPC.ReactionCount count = reactions.results.get(i);
            if (count.reaction instanceof TLRPC.TL_reactionPaid) continue;
            item.reactions += count.count;
            item.reactionCounts.add(count);
            if ((count.chosen || (count.flags & 1) != 0) && count.reaction instanceof TLRPC.TL_reactionEmoji) {
                item.myReaction = ((TLRPC.TL_reactionEmoji) count.reaction).emoticon;
            }
        }
    }

    static FeedItem story(int account, TLRPC.User user, TL_stories.PeerStories peerStories, TL_stories.StoryItem story) {
        final FeedItem item = new FeedItem(FeedItem.STORY, "story_" + FeedItem.keyOf(user.id, story.id));
        item.peerStories = peerStories;
        item.story = story;
        story.dialogId = user.id;
        item.dialogId = user.id;
        item.id = story.id;
        item.date = story.date;
        item.peer = user;
        item.author = UserObject.getUserName(user);
        item.joined = true;
        item.text = story.caption == null ? "" : story.caption;
        item.entities = story.entities;
        item.noforwards = story.noforwards;
        item.segments = peerStories.stories.size();
        item.segment = Math.max(0, peerStories.stories.indexOf(story));
        final TLRPC.Document document = story.media.getDocument();
        final FeedItem.Media media = photo(story.media.photo, document);
        if (media != null) {
            media.parent = story;
            item.media.add(media);
        }
        if (story.sent_reaction instanceof TLRPC.TL_reactionEmoji) {
            item.myReaction = ((TLRPC.TL_reactionEmoji) story.sent_reaction).emoticon;
        }
        return item;
    }

    private FeedItems() {}
}
