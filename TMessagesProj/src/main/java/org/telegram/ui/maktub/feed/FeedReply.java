package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.LocaleController.getString;

import android.text.TextUtils;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

/** The post another post answers, as much of it as its small card shows. */
final class FeedReply {

    /** Known to exist, on its way: the card keeps its place. */
    static final int WAITING = 0;
    static final int READY = 1;
    /** Deleted, or not for this user: no card. */
    static final int GONE = 2;

    static final int TEXT = 0, PHOTO = 1, VIDEO = 2, MUSIC = 3, VOICE = 4;

    /** Where a tap leads; 0 when the message does not say. */
    long dialogId;
    int id;
    int state = WAITING;
    String name = "";
    String text = "";
    ArrayList<TLRPC.MessageEntity> entities;
    /** The author chose this part of the original. */
    boolean quote;
    int kind = TEXT;
    ImageLocation thumb;
    Object parent;
    /** The original must not be copied: neither may a picture of the page that shows it. */
    boolean isProtected;

    /** The original of this message, or null when it answers nothing. */
    static FeedReply of(int account, MessageObject message) {
        final TLRPC.MessageReplyHeader header = message.messageOwner.reply_to;
        if (header == null) return null;
        final TLRPC.MessageFwdHeader from = header.reply_from;
        final FeedRich part = TextUtils.isEmpty(header.quote_text) && header.quote_rich != null ? FeedRich.ofTexts(header.quote_rich) : null;
        final String quote = part != null ? part.text() : header.quote_text;
        final boolean quoted = !TextUtils.isEmpty(quote);
        final boolean media = header.reply_media != null && !(header.reply_media instanceof TLRPC.TL_messageMediaEmpty);
        if (!FeedReplyRules.isReply(header.reply_to_msg_id, header.reply_to_top_id, header.forum_topic, header.story_id, header.reply_to_scheduled || header.reply_to_ephemeral, from != null || quoted || media)) return null;

        final MessagesController controller = MessagesController.getInstance(account);
        final FeedReply reply = new FeedReply();
        reply.id = header.reply_to_msg_id;
        reply.dialogId = header.reply_to_peer_id != null ? MessageObject.getPeerId(header.reply_to_peer_id) : reply.id != 0 ? message.getDialogId() : 0;
        if (reply.id == 0 && from != null && from.from_id instanceof TLRPC.TL_peerChannel) {
            reply.dialogId = MessageObject.getPeerId(from.from_id);
            reply.id = from.channel_post;
        }
        final TLRPC.Chat chat = reply.dialogId < 0 ? controller.getChat(-reply.dialogId) : null;
        if (chat != null && (controller.getRestrictionReason(chat.restriction_reason) != null || controller.isSensitive(chat.restriction_reason))) {
            reply.state = GONE;
            return reply;
        }
        reply.isProtected = reply.dialogId != 0 && controller.isPeerNoForwards(reply.dialogId);
        if (media) {
            final TLRPC.TL_message carried = new TLRPC.TL_message();
            carried.id = reply.id;
            carried.message = "";
            carried.peer_id = header.reply_to_peer_id != null ? header.reply_to_peer_id : message.messageOwner.peer_id;
            carried.media = header.reply_media;
            carried.date = message.messageOwner.date;
            reply.show(new MessageObject(account, carried, false, false));
        }
        if (quoted) {
            reply.quote = true;
            reply.text = quote;
            reply.entities = part != null ? part.entities : header.quote_entities;
        }
        if (from != null && from.from_id != null) reply.name = nameOf(controller, MessageObject.getPeerId(from.from_id));
        if (TextUtils.isEmpty(reply.name) && from != null && from.from_name != null) reply.name = from.from_name;
        if (TextUtils.isEmpty(reply.name) && chat != null) reply.name = chat.title;

        // A post from elsewhere brings its author and its picture along; one of this channel is only a number.
        final boolean complete = from != null && (quoted || media);
        if (complete || !canLoad(chat) || reply.id <= 0) reply.state = complete || quoted || media ? READY : GONE;
        return reply;
    }

    private static boolean canLoad(TLRPC.Chat chat) {
        return ChatObject.isChannel(chat) && !(chat instanceof TLRPC.TL_channelForbidden) && !chat.min && chat.access_hash != 0
            && (!ChatObject.isNotInChat(chat) || ChatObject.isPublic(chat));
    }

    private static String nameOf(MessagesController controller, long dialogId) {
        final String name = DialogObject.isUserDialog(dialogId) && controller.getUser(dialogId) == null ? null : controller.getPeerName(dialogId);
        return name == null ? "" : name;
    }

    /** The original has been loaded; null when there is none any more. */
    void loaded(int account, TLRPC.Message original) {
        if (!FeedItems.isShowable(account, original)) {
            state = GONE;
            return;
        }
        final MessagesController controller = MessagesController.getInstance(account);
        final MessageObject object = new MessageObject(account, original, false, true);
        final TLRPC.Chat chat = controller.getChat(-dialogId);
        final String author = ChatObject.isChannelAndNotMegaGroup(chat) ? chat.title : nameOf(controller, object.getFromChatId());
        if (!TextUtils.isEmpty(author)) name = author;
        isProtected |= original.noforwards;
        final String chosen = quote ? text : null;
        final ArrayList<TLRPC.MessageEntity> chosenEntities = entities;
        final FeedRich rich = original.rich_message == null ? null : FeedRich.of(original.rich_message);
        show(object);
        if (chosen != null) {
            text = chosen;
            entities = chosenEntities;
        } else if (rich != null) {
            if (!rich.text().isEmpty()) {
                text = rich.text();
                entities = rich.entities;
            }
        } else if (!TextUtils.isEmpty(original.message)) {
            text = original.message;
            entities = original.entities;
        }
        state = READY;
    }

    /** Takes the picture and, until there is a text, the words for what it is. */
    private void show(MessageObject object) {
        entities = null;
        final boolean rich = object.messageOwner.rich_message != null;
        if (!rich && (object.isMusic() || object.isVoice())) {
            final FeedAudio audio = new FeedAudio(object);
            kind = audio.voice ? VOICE : MUSIC;
            thumb = audio.cover;
            parent = object;
            text = audio.performer.isEmpty() ? audio.title : audio.title + " – " + audio.performer;
            return;
        }
        final FeedItem.Media picture = FeedItems.pictureOf(object);
        if (picture == null) {
            text = rich ? getString(R.string.MaktubFeedPost) : object.messageText == null ? "" : object.messageText.toString();
            return;
        }
        kind = picture.isVideo() ? VIDEO : PHOTO;
        text = getString(kind == VIDEO ? R.string.AttachVideo : R.string.AttachPhoto);
        // Under a spoiler: only that there is a picture, not what is on it.
        if (picture.spoiler) return;
        thumb = picture.thumb != null ? picture.thumb : picture.blur != null ? picture.blur : picture.image;
        parent = picture.parent;
    }
}
