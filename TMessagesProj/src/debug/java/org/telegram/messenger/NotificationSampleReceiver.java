package org.telegram.messenger;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.BubbleActivity;
import org.telegram.ui.maktub.MaktubPreview;

import java.util.ArrayList;

/**
 * Debug builds only: posts a real notification for a made-up message, on the way a push takes. Start the made-up account first
 * (see {@link MaktubPreview}), then
 * {@code adb shell am broadcast -n uz.maktub.messenger.beta/org.telegram.messenger.NotificationSampleReceiver --el dialog 7000003 --es text Salom}
 * Extras: {@code account} (another one is made up too), {@code kind} (text, story, story_reaction, reaction, live, mention), {@code id}, {@code topic}.
 */
public class NotificationSampleReceiver extends BroadcastReceiver {

    private static int nextId = 5000;

    @Override
    public void onReceive(Context context, Intent intent) {
        ApplicationLoader.postInitApplication();
        final int account = intent.getIntExtra("account", UserConfig.selectedAccount);
        if (!UserConfig.getInstance(account).isClientActivated()
            && !MaktubPreview.seed(new Intent().putExtra("maktub_preview", true), account)) {
            return;
        }
        final String kind = intent.getStringExtra("kind") == null ? "text" : intent.getStringExtra("kind");
        final long dialogId = intent.getLongExtra("dialog", 0);
        final int topicId = intent.getIntExtra("topic", 0);
        final TLRPC.Chat chat = dialogId < 0 ? MessagesController.getInstance(account).getChat(-dialogId) : null;

        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = intent.getIntExtra("id", nextId++);
        message.message = intent.getStringExtra("text") == null ? "Salom" : intent.getStringExtra("text");
        message.date = ConnectionsManager.getInstance(account).getCurrentTime();
        message.dialog_id = dialogId;
        message.flags |= 256;
        if (dialogId < 0) {
            message.peer_id = new TLRPC.TL_peerChannel();
            message.peer_id.channel_id = -dialogId;
            message.from_id = new TLRPC.TL_peerUser();
            message.from_id.user_id = 7000003;
        } else {
            message.peer_id = new TLRPC.TL_peerUser();
            message.peer_id.user_id = dialogId;
            message.from_id = message.peer_id;
        }
        if (topicId != 0) {
            message.reply_to = new TLRPC.TL_messageReplyHeader();
            message.reply_to.forum_topic = true;
            message.reply_to.reply_to_top_id = topicId;
        }
        message.mentioned = kind.equals("mention");

        final MessageObject object = new MessageObject(account, message, message.message, "Sample", null, false, chat != null && !chat.megagroup, chat != null && chat.megagroup, false);
        object.isStoryPush = kind.equals("story");
        object.isStoryReactionPush = kind.equals("story_reaction");
        object.isReactionPush = kind.equals("reaction");
        object.isLiveStoryPush = kind.equals("live");
        final ArrayList<MessageObject> list = new ArrayList<>();
        list.add(object);
        NotificationsController.getInstance(account).processNewMessages(list, true, true, null);

        if ("bubble".equals(intent.getStringExtra("window"))) { // the window a bubble opens: the shell may not start it
            context.startActivity(new Intent(context, BubbleActivity.class)
                .setAction("com.tmessages.openchat" + Math.random())
                .putExtra(dialogId > 0 ? "userId" : "chatId", Math.abs(dialogId))
                .putExtra("currentAccount", account)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
        }
    }
}
