package org.telegram.ui.maktub.basics;

import android.app.Activity;
import android.os.Bundle;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SavedMessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.MediaActivity;
import org.telegram.ui.Components.SharedMediaLayout;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

/**
 * Debug builds only: opens the archive, a chat picker or the saved chats over the made-up main screen, which has to run.
 * {@code adb shell am start -n uz.maktub.messenger.beta/org.telegram.ui.maktub.basics.ListsSampleActivity --es screen archive|picker|saved|music|theme}
 */
public class ListsSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final BaseFragment last = LaunchActivity.getLastFragment();
        final String screen = getIntent().getStringExtra("screen");
        if (MaktubPreview.active && last != null && screen != null) {
            open(last, screen);
        }
        finish();
    }

    private void open(BaseFragment last, String screen) {
        final int account = last.getCurrentAccount();
        final long self = UserConfig.getInstance(account).getClientUserId();
        final Bundle args = new Bundle();
        switch (screen) {
            case "archive": {
                final MessagesController controller = MessagesController.getInstance(account);
                final ArrayList<TLRPC.Dialog> all = new ArrayList<>(controller.getDialogs(0));
                final ArrayList<TLRPC.Dialog> archived = new ArrayList<>();
                for (int i = Math.max(0, all.size() - 6); i < all.size(); i++) {
                    all.get(i).folder_id = 1;
                    archived.add(all.get(i));
                }
                controller.dialogsByFolder.put(1, archived);
                MessagesController.getGlobalMainSettings().edit().putBoolean("archivehint", false).commit();
                args.putInt("folderId", 1);
                last.presentFragment(new DialogsActivity(args));
                break;
            }
            case "picker":
                args.putBoolean("onlySelect", true);
                args.putInt("dialogsType", DialogsActivity.DIALOGS_TYPE_FORWARD);
                last.presentFragment(new DialogsActivity(args));
                break;
            case "saved":
                seedSaved(account, self);
                args.putLong("dialog_id", self);
                args.putInt("type", MediaActivity.TYPE_MEDIA);
                args.putInt("start_from", SharedMediaLayout.TAB_SAVED_DIALOGS);
                last.presentFragment(new MediaActivity(args, null));
                break;
            case "theme": // Chat settings opened at a row
                last.presentFragment(new org.telegram.ui.ThemeActivity(org.telegram.ui.ThemeActivity.THEME_TYPE_NIGHT));
                break;
            case "music":
                args.putLong("dialog_id", self);
                args.putInt("type", MediaActivity.TYPE_MEDIA);
                args.putInt("start_from", SharedMediaLayout.TAB_AUDIO);
                final MediaActivity activity = new MediaActivity(args, null);
                last.presentFragment(activity);
                AndroidUtilities.runOnUIThread(() -> seedMusic(activity, account, self), 1200);
                break;
        }
    }

    private static void seedMusic(MediaActivity activity, int account, long self) {
        final String[][] songs = {{"Tong shamoli", "Namuna guruhi"}, {"Yomg'ir ostida", "Namuna guruhi"}, {"Uzoq yo'l", "Sinov ansambli"}};
        try {
            final Field field = MediaActivity.class.getDeclaredField("sharedMediaLayout");
            field.setAccessible(true);
            final SharedMediaLayout layout = (SharedMediaLayout) field.get(activity);
            final Field dataField = SharedMediaLayout.class.getDeclaredField("sharedMediaData");
            dataField.setAccessible(true);
            final SharedMediaLayout.SharedMediaData data = ((SharedMediaLayout.SharedMediaData[]) dataField.get(layout))[SharedMediaLayout.TAB_AUDIO];
            for (int i = 0; i < songs.length; i++) {
                final TLRPC.TL_documentAttributeAudio audio = new TLRPC.TL_documentAttributeAudio();
                audio.duration = 200 + i * 23;
                audio.title = songs[i][0];
                audio.performer = songs[i][1];
                audio.flags = 3;
                final TLRPC.TL_document document = new TLRPC.TL_document();
                document.id = 870001 + i;
                document.mime_type = "audio/mpeg";
                document.size = 5_200_000;
                document.file_reference = new byte[0];
                document.attributes.add(audio);
                final TLRPC.TL_message message = new TLRPC.TL_message();
                message.id = 6000 - i;
                message.dialog_id = self;
                message.peer_id = MessagesController.getInstance(account).getPeer(self);
                message.from_id = message.peer_id;
                message.message = "";
                message.date = (int) (System.currentTimeMillis() / 1000) - i * 90000;
                message.media = new TLRPC.TL_messageMediaDocument();
                message.media.document = document;
                message.media.flags = 1;
                data.addMessage(new MessageObject(account, message, false, true), 0, false, false);
            }
            data.endReached[0] = data.endReached[1] = true;
            data.totalCount[0] = songs.length;
            layout.setNewMediaCounts(new int[] {0, 0, 0, 0, songs.length, 0, 0});
            layout.scrollToPage(SharedMediaLayout.TAB_AUDIO);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void seedSaved(int account, long self) {
        final String[] texts = {"Parollar ro'yxati va hujjatlar", "Kirish kodi: 4471", "Rasm: yangi ilova belgisi", "Havola: yangi yo'nalish jadvali", "Fayl: hisobot-noyabr.pdf"};
        final long[] ids = {self, self + 2, -8000001L, -8000004L, self + 3};
        final SavedMessagesController controller = MessagesController.getInstance(account).getSavedMessagesController();
        try {
            final Field loaded = SavedMessagesController.class.getDeclaredField("loadedDialogs");
            loaded.setAccessible(true);
            final ArrayList<SavedMessagesController.SavedDialog> dialogs = (ArrayList<SavedMessagesController.SavedDialog>) loaded.get(controller);
            dialogs.clear();
            for (int i = 0; i < ids.length; i++) {
                final TLRPC.TL_message message = new TLRPC.TL_message();
                message.id = 5000 - i;
                message.dialog_id = self;
                message.peer_id = MessagesController.getInstance(account).getPeer(self);
                message.from_id = message.peer_id;
                message.saved_peer_id = MessagesController.getInstance(account).getPeer(ids[i]);
                message.message = texts[i];
                message.date = (int) (System.currentTimeMillis() / 1000) - i * 90000;
                message.media = new TLRPC.TL_messageMediaEmpty();
                message.out = true;
                final SavedMessagesController.SavedDialog dialog = new SavedMessagesController.SavedDialog();
                dialog.dialogId = ids[i];
                dialog.pinned = i < 2;
                dialog.top_message_id = message.id;
                dialog.message = new MessageObject(account, message, null, null, null, null, null, false, false, 0, false, false, true);
                dialogs.add(dialog);
            }
            final Method update = SavedMessagesController.class.getDeclaredMethod("updateAllDialogs", boolean.class);
            update.setAccessible(true);
            update.invoke(controller, true);
            controller.dialogsEndReached = true;
            controller.unsupported = false;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
