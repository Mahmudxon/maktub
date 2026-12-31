package org.telegram.ui.maktub.chat;

import android.os.Bundle;

import androidx.collection.LongSparseArray;
import org.telegram.messenger.AndroidUtilities;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.DialogObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_bots;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.ContactsActivity;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.IdenticonActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

/** Debug builds only: the made-up messages of {@link ChatSampleActivity}. */
final class ChatSamples {

    private static final String[] PICTURES = {"registon", "tog", "qahva", "qor", "fold"};
    private static final int SECRET_ID = 501, SECRET_START_ID = 502;
    private static final int COMMENTS_ROOT = 2000;

    private final int account;
    private final long self;
    private final int now;
    private int nextFile = 1;

    ChatSamples(int account) {
        this.account = account;
        self = UserConfig.getInstance(account).getClientUserId();
        now = ConnectionsManager.getInstance(account).getCurrentTime();
    }

    void write() {
        put(personal(3, 1002), 0);
        put(media(2, 1001), 0);
        put(group(1, 1000), 0);
        put(channel(8, 1007), 0);
        put(scheduled(3), ChatActivity.MODE_SCHEDULED);
        final MessagesController controller = MessagesController.getInstance(account);
        for (int id : new int[] {SECRET_ID, SECRET_START_ID}) {
            final TLRPC.EncryptedChat chat = id == SECRET_ID ? new TLRPC.TL_encryptedChat() : new TLRPC.TL_encryptedChatWaiting();
            chat.id = id;
            chat.date = now - 4000;
            chat.admin_id = self;
            chat.participant_id = chat.user_id = self + 2;
            chat.ttl = id == SECRET_ID ? 60 : 0;
            chat.layer = 151;
            chat.key_hash = new byte[36];
            chat.auth_key = new byte[256];
            for (int i = 0; i < 36; i++) chat.key_hash[i] = (byte) (i * 73 + 41 ^ i * i * 5);
            controller.putEncryptedChat(chat, false);
        }
        put(secret(), 0);
    }

    void open(BaseFragment from, String screen) {
        final Bundle args = new Bundle();
        final TLRPC.Chat group = MessagesController.getInstance(account).getChat(8000001L);
        if (group != null) group.default_banned_rights = null;
        // secret chats forbid screenshots; these are made up and are here to be looked at
        final android.app.Activity activity = from.getParentActivity();
        for (int i = 1; i < 8; i++) {
            AndroidUtilities.runOnUIThread(() -> activity.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE), i * 400L);
        }
        switch (screen) {
            case "media":
                args.putLong("user_id", self + 2);
                break;
            case "group":
                args.putLong("chat_id", 8000001L);
                break;
            case "channel":
                args.putLong("chat_id", 8000008L);
                break;
            case "scheduled":
                args.putLong("user_id", self + 3);
                args.putInt("chatMode", ChatActivity.MODE_SCHEDULED);
                break;
            case "secret":
                args.putInt("enc_id", SECRET_ID);
                break;
            case "secretstart":
                args.putInt("enc_id", SECRET_START_ID);
                break;
            case "key":
                args.putInt("chat_id", SECRET_ID);
                from.presentFragment(new IdenticonActivity(args));
                return;
            case "contacts":
                args.putBoolean("onlyUsers", true);
                args.putBoolean("destroyAfterSelect", true);
                args.putBoolean("createSecretChat", true);
                args.putBoolean("allowBots", false);
                from.presentFragment(new ContactsActivity(args));
                return;
            case "forward":
                args.putBoolean("onlySelect", true);
                args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
                args.putInt("messagesCount", 1);
                from.presentFragment(new DialogsActivity(args));
                return;
            case "share": {
                final ArrayList<MessageObject> messages = new ArrayList<>();
                messages.add(new MessageObject(account, personal(3, 1002).get(0), false, false));
                from.showDialog(new ShareAlert(from.getParentActivity(), messages, null, false, null, false));
                return;
            }
            case "thread": {
                final ArrayList<TLRPC.Message> list = comments();
                put(list, 0);
                args.putLong("chat_id", 8000001L);
                args.putInt("message_id", 1);
                final ChatActivity chat = new ChatActivity(args);
                final ArrayList<MessageObject> root = new ArrayList<>();
                list.get(0).isThreadMessage = true;
                root.add(new MessageObject(account, list.get(0), true, true));
                chat.setThreadMessages(root, MessagesController.getInstance(account).getChat(8000008L), 1007, COMMENTS_ROOT + 20, COMMENTS_ROOT + 20, null);
                from.presentFragment(chat);
                AndroidUtilities.runOnUIThread(() -> comments(chat, list), 900);
                return;
            }
            case "mychannel": { // one to write in: the button of silent posts
                args.putLong("chat_id", 8000008L);
                final TLRPC.Chat channel = MessagesController.getInstance(account).getChat(8000008L);
                if (channel != null) channel.creator = true;
                break;
            }
            case "sendas": {
                args.putLong("chat_id", 8000001L);
                if (group != null) group.default_banned_rights = new TLRPC.TL_chatBannedRights(); // nothing is banned
                final TLRPC.ChatFull full = new TLRPC.TL_channelFull();
                full.id = 8000001L;
                full.default_send_as = user(self);
                MessagesController.getInstance(account).putChatFull(full);
                break;
            }
            default:
                args.putLong("user_id", self + 3);
        }
        final ChatActivity chat = new ChatActivity(args);
        from.presentFragment(chat);
        if ("bot".equals(screen)) AndroidUtilities.runOnUIThread(() -> botMenu(chat), 900);
    }

    /** The menu button of a bot in the input bar. */
    private void botMenu(ChatActivity chat) {
        final TL_bots.BotInfo info = new TL_bots.TL_botInfo();
        info.user_id = self + 3;
        final TLRPC.TL_botCommand command = new TLRPC.TL_botCommand();
        command.command = "start";
        command.description = "Boshlash";
        info.commands.add(command);
        final LongSparseArray<TL_bots.BotInfo> infos = new LongSparseArray<>();
        infos.put(info.user_id, info);
        chat.getChatActivityEnterView().setBotsCount(1, true, false, false);
        chat.getChatActivityEnterView().setBotInfo(infos, false);
    }

    /** Comments always come from the server: this gives the chat its answer. */
    private void comments(ChatActivity chat, ArrayList<TLRPC.Message> list) {
        try {
            final java.lang.reflect.Field waiting = ChatActivity.class.getDeclaredField("waitingForLoad");
            waiting.setAccessible(true);
            final ArrayList<?> indexes = (ArrayList<?>) waiting.get(chat);
            if (indexes == null || indexes.isEmpty()) return;
            final ArrayList<MessageObject> objects = new ArrayList<>();
            for (int i = list.size() - 1; i > 0; i--) objects.add(new MessageObject(account, list.get(i), true, true));
            org.telegram.messenger.NotificationCenter.getInstance(account).postNotificationName(org.telegram.messenger.NotificationCenter.messagesDidLoad,
                -8000001L, 30, objects, false, 0, 0, 0, 0, 2, true, chat.getClassGuid(), indexes.get(0), 0, 0, 0);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private void put(ArrayList<TLRPC.Message> messages, int mode) {
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.putMessages(messages, true, true, false, 0, mode, 0);
        if (messages.isEmpty()) return;
        // the made-up dialogs start with a hole up to their only message: without this the chat waits for the server
        final long dialogId = MessageObject.getDialogId(messages.get(0));
        // everything is read, or the chat asks the server for the first unread message
        final MessagesController controller = MessagesController.getInstance(account);
        final int lastId = messages.get(messages.size() - 1).id;
        final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        if (dialog != null && mode == 0) {
            dialog.unread_count = 0;
            dialog.read_inbox_max_id = lastId;
            controller.dialogs_read_inbox_max.put(dialogId, lastId);
        }
        final TLRPC.Chat chat = controller.getChat(-dialogId);
        if (chat != null) chat.default_banned_rights = null;
        storage.getStorageQueue().postRunnable(() -> {
            try {
                if (mode == 0) storage.getDatabase().executeFast("UPDATE dialogs SET unread_count = 0, inbox_max = " + lastId + " WHERE did = " + dialogId).stepThis().dispose();
                for (String table : new String[] {"messages_holes", "messages_holes_topics", "media_holes_v2"}) {
                    storage.getDatabase().executeFast("DELETE FROM " + table + " WHERE uid = " + dialogId).stepThis().dispose();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    // The chats

    /** The conversation of the design's Chat board. */
    private ArrayList<TLRPC.Message> personal(int index, int lastId) {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = user(self + index);
        final int start = now - 3000;
        int id = lastId - 9;
        list.add(text(peer, false, id++, start, "Salom! Yangi pastki panel eskizini ko'rib chiqdingizmi?"));
        list.add(photo(text(peer, false, id++, start + 5, ""), 4));
        list.add(file(text(peer, false, id++, start + 10, "")));
        list.add(apk(text(peer, false, id++, start + 12, ""), "rasmlar.apk", true));
        list.add(apk(text(peer, false, id++, start + 14, ""), "yangi-ilova.apk", false));
        final TLRPC.Message seen = text(peer, true, id++, start + 240, "Ha, ko'rdim. Suzuvchi panel ancha yengil ko'rinadi");
        list.add(seen);
        list.add(react(voice(text(peer, true, id++, start + 300, "")), "\u2764", 1, false));
        list.add(reply(text(peer, false, id++, start + 660, "Zo'r! Unda shuni barcha ekranlarga qo'llaymiz"), seen));
        list.add(text(peer, true, id++, start + 1000, "Kelishdik, bugun kechgacha tayyorlayman"));
        final TLRPC.Message last = text(peer, true, id, start + 1010, "Rahmat, ertaga gaplashamiz");
        list.add(last);
        return list;
    }

    /** The remaining kinds: album, video, music, link, poll, contact, place, forwarded, failed. */
    private ArrayList<TLRPC.Message> media(int index, int lastId) {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = user(self + index);
        final int start = now - 90000;
        int id = lastId - 13;
        for (int i = 0; i < 3; i++) {
            final TLRPC.Message part = photo(text(peer, false, id++, start, i == 0 ? "Sayohatdan uch rasm" : ""), i);
            part.grouped_id = 77001;
            part.flags |= 131072;
            list.add(part);
        }
        list.add(photo(text(peer, true, id++, start + 100, "Bu yerni juda yaxshi ko'raman"), 1));
        list.add(music(text(peer, false, id++, start + 200, "")));
        list.add(voice(text(peer, false, id++, start + 210, "")));
        list.add(file(text(peer, true, id++, start + 220, "Shartnoma ilova qilindi")));
        list.add(link(text(peer, false, id++, start + 300, "https://example.org/panel")));
        list.add(react(poll(text(peer, false, id++, start + 400, "")), "\uD83D\uDC4D", 3, true));
        list.add(contact(text(peer, true, id++, start + 500, "")));
        list.add(forwarded(text(peer, false, id++, start + 600, "Ertaga poytaxtda qor kutilmoqda"), 8000004L));
        list.add(text(peer, true, id++, now - 400, "\uD83D\uDC4D"));
        list.add(forwarded(text(peer, true, id++, now - 300, "Yig'ilish soat 18:00 da"), 8000011L));
        list.add(text(peer, false, id, now - 180, "Kechqurun qo'ng'iroq qilaman"));
        return list;
    }

    private ArrayList<TLRPC.Message> group(int index, int lastId) {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = channel(8000000L + index);
        final int start = now - 5000;
        int id = lastId - 6;
        list.add(from(text(peer, false, id++, start, "Assalomu alaykum hammaga"), self + 2));
        list.add(from(text(peer, false, id++, start + 5, "Bugungi vazifalarni yozib qo'ydim"), self + 2));
        list.add(react(from(photo(text(peer, false, id++, start + 60, ""), 3), self + 3), "\u2764", 4, true));
        list.add(from(voice(text(peer, false, id++, start + 90, "")), self + 3));
        list.add(from(text(peer, true, id++, start + 400, "Rahmat! Ko'rib chiqaman"), self));
        list.add(from(text(peer, true, id++, start + 405, "Kechgacha javob beraman"), self));
        list.add(from(text(peer, false, id, now - 60, "Yangi panelni ko'rdingizmi?"), self + 2));
        return list;
    }

    private ArrayList<TLRPC.Message> channel(int index, int lastId) {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = channel(8000000L + index);
        for (int i = 0; i < 3; i++) {
            final TLRPC.Message post = text(peer, false, lastId - 2 + i, now - 100000 + i * 2000, i == 1 ? "Katlanma telefonlar uchun yangi ko'rinish" : "Yangi suzuvchi pastki panel bugun hamma uchun chiqdi. Fikringizni izohlarda qoldiring.");
            post.post = true;
            post.views = 1240 + i * 311;
            post.forwards = 12;
            post.flags |= 1024;
            post.replies = new TLRPC.TL_messageReplies();
            post.replies.comments = true;
            post.replies.replies = 5;
            post.replies.channel_id = 8000001L;
            post.flags |= 8388608;
            list.add(react(i == 1 ? photo(post, 4) : post, "\uD83D\uDD25", 18, false));
        }
        return list;
    }

    private ArrayList<TLRPC.Message> comments() {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = channel(8000001L);
        final int start = now - 6000;
        final TLRPC.Message root = from(text(peer, false, COMMENTS_ROOT, start, "Yangi suzuvchi pastki panel bugun hamma uchun chiqdi. Chatlar, kontaktlar va qo'ng'iroqlar endi bir bosishda. Fikringizni izohlarda qoldiring."), 0);
        root.from_id = channel(8000008L);
        root.fwd_from = new TLRPC.TL_messageFwdHeader();
        root.fwd_from.flags = 1 | 4 | 16;
        root.fwd_from.from_id = root.fwd_from.saved_from_peer = channel(8000008L);
        root.fwd_from.channel_post = root.fwd_from.saved_from_msg_id = 1007;
        root.fwd_from.date = start;
        root.flags |= 4;
        root.replies = new TLRPC.TL_messageReplies();
        root.replies.replies = 5;
        root.flags |= 8388608;
        list.add(root);
        final String[] texts = {"Yangi pastki panel juda qulay bo'libdi", "Ayniqsa tungi rejimda chiroyli ko'rinadi", "Rahmat! Fikrlaringizni kutamiz", "Belgilar biroz kattaroq bo'lsa yaxshi edi", "Keyingi yangilanishda kattalashtiramiz"};
        final long[] authors = {self + 2, self + 2, self, self + 3, self};
        for (int i = 0; i < texts.length; i++) {
            list.add(from(reply(text(peer, authors[i] == self, COMMENTS_ROOT + 1 + i, start + 600 + (i < 2 ? i : i * 500), texts[i]), root), authors[i]));
        }
        return list;
    }

    private ArrayList<TLRPC.Message> scheduled(int index) {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final TLRPC.Peer peer = user(self + index);
        list.add(text(peer, true, 1, now + 3600, "Ertalabki uchrashuv 10:00 da, kechikmang"));
        list.add(photo(text(peer, true, 2, now + 7200, "Loyiha rasmlari"), 0));
        list.add(text(peer, true, 3, now + 90000, "Hisobotni ko'rib chiqing, kechgacha kutaman"));
        list.add(text(peer, true, 4, 0x7ffffffe, "Salom! Bo'sh bo'lganingizda yozing"));
        for (TLRPC.Message message : list) message.from_scheduled = true;
        return list;
    }

    private ArrayList<TLRPC.Message> secret() {
        final ArrayList<TLRPC.Message> list = new ArrayList<>();
        final long dialog = DialogObject.makeEncryptedDialogId(SECRET_ID);
        final String[] texts = {null, "Salom! Shartnoma raqamini shu yerga yuboraman", "Rahmat, oldim. Bir daqiqadan keyin o'chadi", "Ha, shuning uchun maxfiy chatda yubordim", "Tushunarli, kechqurun qo'ng'iroq qilaman"};
        for (int i = 0; i < texts.length; i++) {
            final boolean out = i == 0 || i == 2 || i == 4;
            final TLRPC.Message message;
            if (i == 0) {
                message = new TLRPC.TL_messageService();
                message.action = new TLRPC.TL_messageEncryptedAction();
                final TLRPC.TL_decryptedMessageActionSetMessageTTL ttl = new TLRPC.TL_decryptedMessageActionSetMessageTTL();
                ttl.ttl_seconds = 60;
                message.action.encryptedAction = ttl;
            } else {
                message = new TLRPC.TL_message_secret();
                message.message = texts[i];
                message.media = new TLRPC.TL_messageMediaEmpty();
                message.ttl = 60;
            }
            message.id = -210001 - i;
            message.random_id = 990000 + i;
            message.dialog_id = dialog;
            message.out = out;
            message.from_id = user(out ? self : self + 2);
            message.peer_id = user(out ? self + 2 : self);
            message.date = now - 900 + i * 60;
            message.flags = 256 | (out ? 2 : 0);
            list.add(message);
        }
        return list;
    }

    // One message

    private TLRPC.Message text(TLRPC.Peer peer, boolean out, int id, int date, String text) {
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = id;
        message.peer_id = peer;
        message.dialog_id = peer.user_id != 0 ? peer.user_id : -peer.channel_id;
        message.from_id = out ? user(self) : peer;
        message.message = text;
        message.date = date;
        message.out = out;
        message.unread = false;
        message.media = new TLRPC.TL_messageMediaEmpty();
        message.flags = 256 | 512 | (out ? 2 : 0);
        return message;
    }

    private TLRPC.Message from(TLRPC.Message message, long author) {
        message.from_id = user(author);
        return message;
    }

    private TLRPC.Message reply(TLRPC.Message message, TLRPC.Message to) {
        message.reply_to = new TLRPC.TL_messageReplyHeader();
        message.reply_to.reply_to_msg_id = to.id;
        message.reply_to.flags = 16;
        message.flags |= 8;
        message.replyMessage = to;
        return message;
    }

    private TLRPC.Message forwarded(TLRPC.Message message, long channel) {
        message.fwd_from = new TLRPC.TL_messageFwdHeader();
        message.fwd_from.from_id = channel(channel);
        message.fwd_from.channel_post = 5;
        message.fwd_from.date = message.date - 500;
        message.fwd_from.flags = 1 | 4;
        message.flags |= 4;
        return message;
    }

    private TLRPC.Message react(TLRPC.Message message, String emoji, int count, boolean chosen) {
        final TLRPC.TL_reactionCount reaction = new TLRPC.TL_reactionCount();
        final TLRPC.TL_reactionEmoji value = new TLRPC.TL_reactionEmoji();
        value.emoticon = emoji;
        reaction.reaction = value;
        reaction.count = count;
        reaction.chosen = chosen;
        message.reactions = new TLRPC.TL_messageReactions();
        message.reactions.results.add(reaction);
        message.flags |= 1048576;
        return message;
    }

    private TLRPC.Message photo(TLRPC.Message message, int picture) {
        final TLRPC.TL_messageMediaPhoto media = new TLRPC.TL_messageMediaPhoto();
        media.photo = picture(picture);
        media.flags = 1;
        message.media = media;
        return message;
    }

    private TLRPC.Photo picture(int picture) {
        final int file = nextFile++;
        final TLRPC.TL_photo photo = new TLRPC.TL_photo();
        photo.id = 880000 + file;
        photo.dc_id = 2;
        photo.date = now;
        photo.file_reference = new byte[0];
        final android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        final String asset = "maktub_feed_sample/" + PICTURES[picture] + ".webp";
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open(asset)) {
            android.graphics.BitmapFactory.decodeStream(in, null, options);
        } catch (Exception e) {
            FileLog.e(e);
        }
        for (String type : new String[] {"m", "y"}) {
            final TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
            size.type = type;
            size.w = type.equals("m") ? 320 : 1280;
            size.h = Math.max(1, size.w * options.outHeight / Math.max(1, options.outWidth));
            size.size = 1000;
            size.location = new TLRPC.TL_fileLocationToBeDeprecated();
            size.location.volume_id = -photo.id;
            size.location.local_id = type.charAt(0);
            size.location.dc_id = 2;
            photo.sizes.add(size);
            copy(size, asset);
        }
        return photo;
    }

    private void copy(TLObject attach, String asset) {
        final File file = FileLoader.getInstance(account).getPathToAttach(attach, null, false, false);
        if (file.exists()) return;
        try (FileOutputStream out = new FileOutputStream(file)) {
            if (asset == null) {
                out.write(new byte[64]);
                return;
            }
            try (InputStream in = ApplicationLoader.applicationContext.getAssets().open(asset)) {
                final byte[] buffer = new byte[16384];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private TLRPC.Message document(TLRPC.Message message, String mime, long size, TLRPC.DocumentAttribute attribute) {
        final TLRPC.TL_document document = new TLRPC.TL_document();
        document.id = 870000 + nextFile++;
        document.dc_id = 2;
        document.date = now;
        document.file_reference = new byte[0];
        document.mime_type = mime;
        document.size = size;
        document.attributes.add(attribute);
        final TLRPC.TL_messageMediaDocument media = new TLRPC.TL_messageMediaDocument();
        media.document = document;
        media.flags = 1;
        message.media = media;
        copy(document, null);
        return message;
    }

    /** For ApkGuard: one already on the phone, one still to download. */
    private TLRPC.Message apk(TLRPC.Message message, String fileName, boolean loaded) {
        final TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
        name.file_name = fileName;
        document(message, "application/vnd.android.package-archive", 4_800_000, name);
        if (!loaded) FileLoader.getInstance(account).getPathToAttach(message.media.document, null, false, false).delete();
        return message;
    }

    private TLRPC.Message file(TLRPC.Message message) {
        final TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
        name.file_name = "pastki-panel.pdf";
        return document(message, "application/pdf", 2_500_000, name);
    }

    private TLRPC.Message voice(TLRPC.Message message) {
        final TLRPC.TL_documentAttributeAudio audio = new TLRPC.TL_documentAttributeAudio();
        audio.voice = true;
        audio.duration = 24;
        audio.waveform = new byte[63];
        // 100 samples of 5 bits
        final int[] heights = {6, 10, 16, 22, 14, 8, 12, 20, 24, 18, 10, 6, 12, 18, 14, 22, 16, 8, 10, 18, 24, 14, 8, 12, 16, 10, 6, 8};
        for (int i = 0; i < 100; i++) {
            final int value = Math.min(31, heights[i * heights.length / 100] * 31 / 24);
            for (int bit = 0; bit < 5; bit++) {
                final int position = i * 5 + bit;
                if ((value >> bit & 1) != 0) audio.waveform[position / 8] |= (byte) (1 << position % 8);
            }
        }
        audio.flags = 4 | 1024;
        document(message, "audio/ogg", 96_000, audio);
        message.media.voice = true;
        message.media.flags |= 256;
        return message;
    }

    private TLRPC.Message music(TLRPC.Message message) {
        final TLRPC.TL_documentAttributeAudio audio = new TLRPC.TL_documentAttributeAudio();
        audio.duration = 214;
        audio.title = "Tong shamoli";
        audio.performer = "Namuna guruhi";
        audio.flags = 3;
        return document(message, "audio/mpeg", 5_200_000, audio);
    }

    private TLRPC.Message link(TLRPC.Message message) {
        final TLRPC.TL_messageEntityUrl url = new TLRPC.TL_messageEntityUrl();
        url.offset = 0;
        url.length = message.message.length();
        message.entities.add(url);
        message.flags |= 128;
        final TLRPC.TL_webPage page = new TLRPC.TL_webPage();
        page.id = 860001;
        page.url = page.display_url = message.message;
        page.type = "article";
        page.site_name = "Example";
        page.title = "Suzuvchi pastki panel";
        page.description = "Panel ro'yxat ustida suzadi va barmoq bilan osongina yetib boriladi.";
        page.photo = picture(4);
        page.flags = 1 | 2 | 4 | 8 | 16;
        final TLRPC.TL_messageMediaWebPage media = new TLRPC.TL_messageMediaWebPage();
        media.webpage = page;
        message.media = media;
        return message;
    }

    private TLRPC.Message poll(TLRPC.Message message) {
        final TLRPC.TL_messageMediaPoll media = new TLRPC.TL_messageMediaPoll();
        media.poll = new TLRPC.TL_poll();
        media.poll.id = 850001;
        media.poll.question = label("Qaysi kun qulay?");
        media.results = new TLRPC.TL_pollResults();
        media.results.total_voters = 7;
        media.results.flags = 4;
        final String[] days = {"Dushanba", "Chorshanba", "Juma"};
        for (int i = 0; i < days.length; i++) {
            final TLRPC.TL_pollAnswer answer = new TLRPC.TL_pollAnswer();
            answer.text = label(days[i]);
            answer.option = new byte[] {(byte) i};
            media.poll.answers.add(answer);
        }
        message.media = media;
        return message;
    }

    private static TLRPC.TL_textWithEntities label(String text) {
        final TLRPC.TL_textWithEntities label = new TLRPC.TL_textWithEntities();
        label.text = text;
        return label;
    }

    private TLRPC.Message contact(TLRPC.Message message) {
        final TLRPC.TL_messageMediaContact media = new TLRPC.TL_messageMediaContact();
        media.first_name = "Kamola";
        media.last_name = "Rahimova";
        media.phone_number = "998000000000";
        media.vcard = "";
        media.user_id = self + 6;
        message.media = media;
        return message;
    }

    private static TLRPC.Peer user(long id) {
        final TLRPC.TL_peerUser peer = new TLRPC.TL_peerUser();
        peer.user_id = id;
        return peer;
    }

    private static TLRPC.Peer channel(long id) {
        final TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
        peer.channel_id = id;
        return peer;
    }
}
