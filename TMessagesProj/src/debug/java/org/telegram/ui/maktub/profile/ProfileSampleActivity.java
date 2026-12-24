package org.telegram.ui.maktub.profile;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.CalendarActivity;
import org.telegram.ui.ChangeUsernameActivity;
import org.telegram.ui.ActionIntroActivity;
import org.telegram.ui.ChannelAdminLogActivity;
import org.telegram.ui.ChannelCreateActivity;
import org.telegram.ui.ChatEditActivity;
import org.telegram.ui.ChatEditTypeActivity;
import org.telegram.ui.ChatLinkActivity;
import org.telegram.ui.ChatReactionsEditActivity;
import org.telegram.ui.ChatRightsEditActivity;
import org.telegram.ui.ChatUsersActivity;
import org.telegram.ui.Components.InviteLinkBottomSheet;
import org.telegram.ui.Components.JoinGroupAlert;
import org.telegram.ui.Components.MediaActivity;
import org.telegram.ui.GroupCreateActivity;
import org.telegram.ui.GroupCreateFinalActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.LinkEditActivity;
import org.telegram.ui.ManageLinksActivity;
import org.telegram.ui.MemberRequestsActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.UserInfoActivity;
import org.telegram.ui.maktub.MaktubPreview;

import java.util.HashMap;

/**
 * Debug builds only: opens a profile or group screen of the made-up account over the running app, see .maktub/PROFILE.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.profile.ProfileSampleActivity --es screen NAME [--es theme day|night]
 * The app has to run with maktub_preview; without the made-up account nothing happens.
 */
public class ProfileSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = getIntent().getStringExtra("screen");
        final String theme = getIntent().getStringExtra("theme");
        finish();
        overridePendingTransition(0, 0);
        final int account = UserConfig.selectedAccount;
        if (!MaktubPreview.active || UserConfig.getInstance(account).getClientUserId() != SampleData.SELF || LaunchActivity.instance == null) {
            FileLog.e("maktub sample: the made-up account is not running");
            return;
        }
        AndroidUtilities.runOnUIThread(() -> open(account, screen, theme), 300);
    }

    private static void open(int account, String screen, String theme) {
        try {
            SampleConnections.install(account);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        SampleData.seed(account);
        final INavigationLayout layout = LaunchActivity.instance.getActionBarLayout();
        while (layout.getFragmentStack().size() > 2) {
            layout.removeFragmentFromStack(layout.getFragmentStack().size() - 2);
        }
        if (layout.getFragmentStack().size() > 1) {
            // taking the top screen off the stack by itself leaves the next one shifted to the right
            layout.closeLastFragment(false, true);
        }
        if (!TextUtils.isEmpty(theme)) {
            Theme.setThemeMode("night".equals(theme) ? Theme.THEME_MODE_NIGHT : Theme.THEME_MODE_DAY, null);
        }
        AndroidUtilities.runOnUIThread(() -> {
            final BaseFragment fragment = create(account, screen);
            if (fragment != null) {
                layout.presentFragment(new INavigationLayout.NavigationParams(fragment).setNoAnimation(true));
            } else {
                sheet(account, screen);
            }
        }, 200);
    }

    private static Bundle args(String key, long value) {
        final Bundle args = new Bundle();
        args.putLong(key, value);
        return args;
    }

    private static BaseFragment create(int account, String screen) {
        final TLRPC.ChatFull info = SampleData.channelFull(SampleData.GROUP);
        final MessagesController controller = MessagesController.getInstance(account);
        if (screen == null) {
            return null;
        }
        switch (screen) {
            case "user": return new ProfileActivity(args("user_id", SampleData.AZIZ));
            case "group": return new ProfileActivity(args("chat_id", SampleData.GROUP));
            case "channel": return new ProfileActivity(args("chat_id", SampleData.CHANNEL));
            case "my": {
                final Bundle args = args("user_id", SampleData.SELF);
                args.putBoolean("my_profile", true);
                return new ProfileActivity(args);
            }
            case "editprofile": return new UserInfoActivity();
            case "phone": return new ActionIntroActivity(ActionIntroActivity.ACTION_TYPE_CHANGE_PHONE_NUMBER);
            case "username": return new ChangeUsernameActivity();
            case "media": return new MediaActivity(args("dialog_id", SampleData.AZIZ), null);
            case "calendar": {
                final Bundle args = args("dialog_id", SampleData.AZIZ);
                args.putInt("type", CalendarActivity.TYPE_MEDIA_CALENDAR);
                return new CalendarActivity(args, 0, 0);
            }
            case "newcall": {
                final Bundle args = new Bundle();
                args.putBoolean("isCall", true);
                return new GroupCreateActivity(args) {
                    @Override
                    protected void onCallUsersSelected(java.util.HashSet<Long> users, boolean video) {
                        FileLog.e("maktub sample: call " + users + " video " + video); // no call is made
                    }
                };
            }
            case "newgroup": return new GroupCreateActivity(new Bundle());
            case "newgroup2": {
                final Bundle args = new Bundle();
                args.putLongArray("result", new long[]{SampleData.AZIZ, SampleData.MALIKA});
                return new GroupCreateFinalActivity(args);
            }
            case "newchannel": {
                final Bundle args = new Bundle();
                args.putInt("step", 0);
                return new ChannelCreateActivity(args);
            }
            case "addmembers": {
                final Bundle args = args("chatId", SampleData.GROUP);
                args.putBoolean("addToGroup", true);
                args.putLong("channelId", SampleData.GROUP);
                return new GroupCreateActivity(args);
            }
            case "edit": {
                final ChatEditActivity fragment = new ChatEditActivity(args("chat_id", SampleData.GROUP));
                fragment.setInfo(info);
                return fragment;
            }
            case "type": {
                final ChatEditTypeActivity fragment = new ChatEditTypeActivity(SampleData.GROUP, false);
                fragment.setInfo(info);
                return fragment;
            }
            case "permissions": return users(info, ChatUsersActivity.TYPE_KICKED);
            case "members": return users(info, ChatUsersActivity.TYPE_USERS);
            case "admins": return users(info, ChatUsersActivity.TYPE_ADMIN);
            case "banned": return users(info, ChatUsersActivity.TYPE_BANNED);
            case "reactions": {
                final ChatReactionsEditActivity fragment = new ChatReactionsEditActivity(args(ChatReactionsEditActivity.KEY_CHAT_ID, SampleData.GROUP));
                fragment.setInfo(info);
                return fragment;
            }
            case "discussion": {
                final ChatLinkActivity fragment = new ChatLinkActivity(SampleData.CHANNEL);
                final TLRPC.ChatFull channel = SampleData.channelFull(SampleData.CHANNEL);
                fragment.setInfo(channel);
                return fragment;
            }
            case "adminrights":
                return new ChatRightsEditActivity(SampleData.MALIKA, SampleData.GROUP, SampleData.admin(true), SampleData.banned(false), null, "Dizayn rahbari", ChatRightsEditActivity.TYPE_ADMIN, true, false, null);
            case "userrights":
                return new ChatRightsEditActivity(SampleData.JASUR, SampleData.GROUP, null, SampleData.banned(false), SampleData.banned(true), "", ChatRightsEditActivity.TYPE_BANNED, true, false, null);
            case "log": return new ChannelAdminLogActivity(controller.getChat(SampleData.GROUP));
            case "invites": {
                final ManageLinksActivity fragment = new ManageLinksActivity(SampleData.GROUP, 0, 0);
                fragment.setInfo(info, info.exported_invite);
                return fragment;
            }
            case "inviteedit": {
                final LinkEditActivity fragment = new LinkEditActivity(LinkEditActivity.EDIT_TYPE, SampleData.GROUP);
                fragment.setInviteToEdit(SampleData.invite("https://t.me/+Ab1cDe2FgH3", "Yangi xodimlar", 5));
                return fragment;
            }
            case "requests": return new MemberRequestsActivity(SampleData.GROUP);
        }
        return null;
    }

    private static BaseFragment users(TLRPC.ChatFull info, int type) {
        final Bundle args = args("chat_id", SampleData.GROUP);
        args.putInt("type", type);
        final ChatUsersActivity fragment = new ChatUsersActivity(args);
        fragment.setInfo(info);
        return fragment;
    }

    private static void sheet(int account, String screen) {
        final BaseFragment parent = LaunchActivity.getLastFragment();
        final TLRPC.ChatFull info = SampleData.channelFull(SampleData.GROUP);
        if ("invitedetails".equals(screen)) {
            final HashMap<Long, TLRPC.User> users = new HashMap<>();
            for (TLRPC.User user : SampleData.users(SampleData.SELF, SampleData.KAMOLA, SampleData.BOBUR, SampleData.DILNOZA)) {
                users.put(user.id, user);
            }
            new InviteLinkBottomSheet(LaunchActivity.instance, SampleData.requestInvite(), info, users, parent, SampleData.GROUP, false, true).show();
        } else if ("join".equals(screen)) {
            final TLRPC.TL_chatInvite invite = new TLRPC.TL_chatInvite();
            invite.channel = invite.megagroup = true;
            invite.title = "Dizayn jamoasi";
            invite.about = info.about;
            invite.participants_count = 24;
            invite.photo = new TLRPC.TL_photoEmpty();
            invite.participants = SampleData.users(SampleData.AZIZ, SampleData.MALIKA, SampleData.KAMOLA);
            new JoinGroupAlert(LaunchActivity.instance, invite, "Qw8xTz2LmN4", parent, null).show();
        }
    }
}
