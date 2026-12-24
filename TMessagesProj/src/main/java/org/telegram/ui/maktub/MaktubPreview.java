package org.telegram.ui.maktub;

import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.AndroidUtilities;
import android.content.Intent;

import org.telegram.messenger.BuildConfig;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

/**
 * Debug builds only: opens the main screen with made-up chats and no account, to look at the design.
 * {@code adb shell am start -n uz.maktub.messenger.beta/org.telegram.ui.LaunchActivity --ez maktub_preview true}
 * Use it on a test emulator in airplane mode. The account is not saved; the made-up chats stay in the database until the
 * app's data is cleared.
 * It is refused when a real account is signed in.
 */
public final class MaktubPreview {

    private static final long SELF_ID = 7000001L;

    /** The made-up account never connects: its state is not shown over the title. */
    public static boolean active;

    private MaktubPreview() {
    }

    /** Returns true when the made-up account is in place and the main screen can be opened. */
    public static boolean seed(Intent intent, int account) {
        if (!BuildConfig.DEBUG || intent == null || !intent.getBooleanExtra("maktub_preview", false)) {
            return false;
        }
        final UserConfig config = UserConfig.getInstance(account);
        if (config.isClientActivated() && config.getClientUserId() != SELF_ID) {
            return false;
        }
        final TLRPC.User self = user(SELF_ID, "Mahliyo", false);
        self.self = true;
        config.setCurrentUser(self);
        config.syncContacts = false;
        active = true;

        final TLRPC.TL_messages_dialogs data = new TLRPC.TL_messages_dialogs();
        data.users.add(self);
        final int now = ConnectionsManager.getInstance(account).getCurrentTime();
        chat(account, data, 1, "Dizayn jamoasi", true, "Yangi panelni ko'rdingizmi?", now - 60, 3, false, false);
        person(data, 2, "Aziz Karimov", true, "Kechqurun qo'ng'iroq qilaman", now - 180, 1, false);
        person(data, 3, "Malika Yusupova", true, "Rahmat, ertaga gaplashamiz", now - 2100, 0, true);
        chat(account, data, 4, "Yangiliklar", false, "Ertaga poytaxtda qor kutilmoqda", now - 4300, 12, true, false);
        chat(account, data, 5, "Oila", true, "Rasmlarni yubordim", now - 6300, 1, false, false);
        person(data, 6, "Kamola Rahimova", false, "Ovozli xabar uchun rahmat", now - 12000, 0, true);
        person(data, 7, "Bobur Tursunov", false, "Manzilni yuboraman", now - 90000, 0, false);
        chat(account, data, 8, "Maktub yangiliklari", false, "Katlanma telefonlar uchun yangi ko'rinish", now - 95000, 0, true, false);
        person(data, 9, "Sardor Qodirov", false, "Hujjatni oldim", now - 180000, 0, true);
        person(data, 10, "Gulnora Saidova", false, "Bu juda uzun xabar, u bitta qatorga sig'masligi va oxiri qisqartirilishi kerak", now - 260000, 0, false);
        chat(account, data, 11, "Mahalla", true, "Yig'ilish soat 18:00 da", now - 270000, 128, true, false);
        person(data, 12, "Otabek Nazarov", false, "Xo'p", now - 350000, 0, true);

        final MessagesController controller = MessagesController.getInstance(account);
        controller.putUsers(data.users, false);
        controller.putChats(data.chats, false);
        final int[] flags = {
            0,
            MessagesController.DIALOG_FILTER_FLAG_ALL_CHATS | MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_READ,
            MessagesController.DIALOG_FILTER_FLAG_GROUPS,
            MessagesController.DIALOG_FILTER_FLAG_CHANNELS
        };
        final String[] names = {"Hammasi", "Yangi", "Guruhlar", "Kanallar"};
        final Runnable addFolders = () -> {
        controller.dialogFilters.clear();
        for (int i = 0; i < flags.length; i++) {
            final MessagesController.DialogFilter filter = new MessagesController.DialogFilter();
            filter.id = i == 0 ? 0 : i + 1;
            filter.order = i;
            filter.name = names[i];
            filter.flags = flags[i];
            controller.dialogFilters.add(filter);
            controller.dialogFiltersById.put(filter.id, filter);
        }
        controller.dialogFiltersLoaded = true;
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogFiltersUpdated);
        };
        // after the empty database is read
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(() -> AndroidUtilities.runOnUIThread(addFolders, 2500));
        controller.processLoadedDialogs(data, null, null, 0, 0, data.dialogs.size(), 3, false, false, true);
        return true;
    }

    private static TLRPC.User user(long id, String name, boolean online) {
        final TLRPC.TL_user user = new TLRPC.TL_user();
        user.id = id;
        user.first_name = name;
        user.access_hash = 1;
        user.contact = true;
        if (online) {
            user.status = new TLRPC.TL_userStatusOnline();
            user.status.expires = Integer.MAX_VALUE;
        }
        return user;
    }

    private static void person(TLRPC.TL_messages_dialogs data, long index, String name, boolean online, String text, int date, int unread, boolean out) {
        final long id = SELF_ID + index;
        data.users.add(user(id, name, online));
        final TLRPC.TL_peerUser peer = new TLRPC.TL_peerUser();
        peer.user_id = id;
        final TLRPC.TL_peerUser self = new TLRPC.TL_peerUser();
        self.user_id = SELF_ID;
        dialog(data, peer, id, out ? self : peer, text, date, unread, out, false);
    }

    private static void chat(int account, TLRPC.TL_messages_dialogs data, long index, String name, boolean group, String text, int date, int unread, boolean muted, boolean out) {
        final TLRPC.TL_channel chat = new TLRPC.TL_channel();
        chat.id = 8000000L + index;
        chat.title = name;
        chat.access_hash = 1;
        chat.megagroup = group;
        chat.broadcast = !group;
        chat.photo = new TLRPC.TL_chatPhotoEmpty();
        data.chats.add(chat);
        if (muted) {
            MessagesController.getNotificationsSettings(account).edit().putInt("notify2_" + -chat.id, 2).apply();
        }
        final TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
        peer.channel_id = chat.id;
        dialog(data, peer, -chat.id, peer, text, date, unread, out, muted);
    }

    private static void dialog(TLRPC.TL_messages_dialogs data, TLRPC.Peer peer, long dialogId, TLRPC.Peer from, String text, int date, int unread, boolean out, boolean muted) {
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = 1000 + data.dialogs.size();
        message.dialog_id = dialogId;
        message.peer_id = peer;
        message.from_id = from;
        message.flags |= 256;
        message.message = text;
        message.date = date;
        message.out = out;
        message.unread = false;
        message.media = new TLRPC.TL_messageMediaEmpty();
        data.messages.add(message);

        final TLRPC.TL_dialog dialog = new TLRPC.TL_dialog();
        dialog.id = dialogId;
        dialog.peer = peer;
        dialog.top_message = message.id;
        dialog.last_message_date = date;
        dialog.unread_count = unread;
        dialog.read_outbox_max_id = message.id;
        dialog.read_inbox_max_id = unread > 0 ? message.id - 1 : message.id;
        dialog.pts = 1;
        dialog.notify_settings = new TLRPC.TL_peerNotifySettings();
        if (muted) {
            dialog.notify_settings.flags |= 4;
            dialog.notify_settings.mute_until = Integer.MAX_VALUE;
        }
        data.dialogs.add(dialog);
    }
}
