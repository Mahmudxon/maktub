package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.LocaleController.getString;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.ShareAlert;
import org.telegram.ui.Components.poll.PollUtils;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.ReportBottomSheet;
import org.telegram.ui.Stories.DarkThemeResourceProvider;

import java.util.ArrayList;

/** What can be done with a post from its page. */
final class FeedActions {

    interface Hider {
        void hide(FeedItem item);
    }

    private final BaseFragment fragment;
    private final FeedSource source;
    /** Menus and notices are dark, as the pages are. */
    private final Theme.ResourcesProvider colors = new DarkThemeResourceProvider();
    private static final long DISCUSSION_TIMEOUT_MS = 15000;
    private int discussionRequest;
    private Utilities.Callback<Boolean> discussionLoading;
    private final Runnable discussionTimeout = () -> {
        cancelDiscussion();
        notice(R.raw.error, R.string.MaktubFeedCommentsError);
    };

    /** The whole of a poll that its page could not show. */
    private FeedPollSheet poll;

    FeedActions(BaseFragment fragment, FeedSource source) {
        this.fragment = fragment;
        this.source = source;
    }

    private BulletinFactory notices() {
        return poll != null && poll.isShowing() ? poll.getBulletinFactory() : BulletinFactory.of((FrameLayout) fragment.getFragmentView(), colors);
    }

    private boolean ready() {
        return fragment.getParentActivity() != null && fragment.getFragmentView() instanceof FrameLayout;
    }

    void notice(int icon, int text) {
        if (ready()) notices().createSimpleBulletin(icon, getString(text)).show();
    }

    /** True for a channel that has a public link. */
    private static String username(FeedItem item) {
        return item.peer instanceof TLRPC.Chat ? ChatObject.getPublicUsername((TLRPC.Chat) item.peer) : null;
    }

    private String link(FeedItem item) {
        final String username = username(item);
        if (TextUtils.isEmpty(username) || item.type != FeedItem.POST) return null;
        return "https://" + fragment.getMessagesController().linkPrefix + "/" + username + "/" + item.id;
    }

    void share(FeedItem item) {
        if (!ready()) return;
        if (item.noforwards) {
            notice(R.raw.ic_ban, R.string.MaktubFeedProtected);
            return;
        }
        if (item.message == null) return;
        fragment.showDialog(new ShareAlert(fragment.getParentActivity(), item.messages(), null, true, link(item), false, colors));
    }

    void save(FeedItem item) {
        if (item.noforwards) {
            notice(R.raw.ic_ban, R.string.MaktubFeedProtected);
            return;
        }
        final boolean before = item.saved;
        source.save(item);
        if (item.saved != before || item.saved) notice(R.raw.saved_messages, item.saved ? R.string.MaktubFeedSaved : R.string.MaktubFeedUnsaved);
    }

    void more(FeedItem item, View anchor, Hider hider) {
        if (!ready()) return;
        final boolean story = item.type == FeedItem.STORY;
        final String link = link(item);
        final ItemOptions options = ItemOptions.makeOptions((FrameLayout) fragment.getFragmentView(), colors, anchor);
        options.add(story ? R.drawable.msg_openprofile : R.drawable.msg_channel, getString(story ? R.string.MaktubFeedOpenProfile : R.string.MaktubFeedOpenChannel), () -> openAuthor(item));
        options.addIf(link != null, R.drawable.msg_link, getString(R.string.MaktubFeedCopyLink), () -> {
            if (AndroidUtilities.addToClipboard(link)) notices().createCopyLinkBulletin().show();
        });
        options.addIf(item.poll != null && item.poll.canRetract && !item.poll.sending, R.drawable.msg_unvote, getString(R.string.Unvote), () -> vote(item, new ArrayList<>()));
        options.add(R.drawable.msg_cancel, getString(story ? R.string.MaktubFeedHideStory : R.string.MaktubFeedHide), () -> hider.hide(item));
        options.add(R.drawable.msg_report, getString(R.string.MaktubFeedReport), true, () -> report(item));
        options.setGravity(android.view.Gravity.RIGHT).setDimAlpha(0).show();
    }

    // MARK: polls

    /** With no options the vote is taken back. */
    void vote(FeedItem item, ArrayList<byte[]> options) {
        if (source.offline) {
            notice(R.raw.error, R.string.MaktubFeedPollOffline);
            return;
        }
        source.vote(item, options, error -> {
            final int reason = FeedPollRules.reason(error);
            notice(R.raw.error, reason == FeedPollRules.CLOSED ? R.string.MaktubFeedPollClosed : reason == FeedPollRules.OFTEN ? R.string.MaktubFeedPollOften
                : reason == FeedPollRules.ONCE ? R.string.MaktubFeedPollOnce : R.string.MaktubFeedPollFailed);
        });
    }

    void onPoll(FeedItem item, int action) {
        if (!ready() || item.poll == null) return;
        if (action == FeedPollRules.ALL) {
            poll = new FeedPollSheet(fragment.getParentActivity(), fragment.getCurrentAccount(), item, colors, new FeedPollSheet.Delegate() {
                @Override
                public void onVote(FeedItem item, ArrayList<byte[]> options) {
                    vote(item, options);
                }

                @Override
                public void onPoll(FeedItem item, int action) {
                    FeedActions.this.onPoll(item, action);
                }
            });
            fragment.showDialog(poll);
        } else if (action == FeedPollRules.EXPLAIN) {
            notices().createSimpleBulletin(R.raw.e_hand_2, PollUtils.getVoteRestrictedToastText(item.message, PollUtils.getVoteRestrictedFlags(item.message))).show();
        } else if (action == FeedPollRules.PICK) {
            notice(R.raw.error, R.string.PollSelectOption);
        } else if (action == FeedPollRules.OPEN) {
            openPost(item.dialogId, item.id);
        }
    }

    void onItemUpdated(FeedItem item) {
        if (poll != null && poll.isShowing() && poll.item == item) poll.update();
    }

    private void report(FeedItem item) {
        if (!ready()) return;
        if (item.story != null) {
            ReportBottomSheet.openStory(fragment.getCurrentAccount(), fragment.getParentActivity(), item.story, notices(), colors, null);
        } else if (item.message != null) {
            ReportBottomSheet.openMessage(fragment, item.message);
        }
    }

    /** The channel, at this post. */
    void openAuthor(FeedItem item) {
        if (!ready()) return;
        if (item.type == FeedItem.POST) {
            openPost(item.dialogId, item.id);
            return;
        }
        if (source.isSample()) return;
        final Bundle args = new Bundle();
        args.putLong("user_id", item.dialogId);
        fragment.presentFragment(new ProfileActivity(args));
    }

    /** The channel, or null, after a notice, when it is private or gone. */
    private TLRPC.Chat channel(long dialogId) {
        final TLRPC.Chat chat = dialogId >= 0 ? null : fragment.getMessagesController().getChat(-dialogId);
        final boolean gone = chat == null || chat instanceof TLRPC.TL_channelForbidden || chat.kicked || chat.access_hash == 0
            || ChatObject.isNotInChat(chat) && TextUtils.isEmpty(ChatObject.getPublicUsername(chat));
        if (!gone) return chat;
        notice(R.raw.error, R.string.MaktubFeedGone);
        return null;
    }

    /** The channel's own chat, scrolled to this message, which it marks. */
    void openPost(long dialogId, int messageId) {
        if (!ready() || channel(dialogId) == null) return;
        final Bundle args = new Bundle();
        args.putLong("chat_id", -dialogId);
        args.putInt("message_id", messageId);
        if (fragment.getMessagesController().checkCanOpenChat(args, fragment)) fragment.presentFragment(new ChatActivity(args));
    }

    /** The post's comments in the app's own chat screen. {@code loading} is told when the wait begins and ends. */
    void openDiscussion(FeedItem item, Utilities.Callback<Boolean> loading) {
        final boolean again = discussionRequest != 0;
        cancelDiscussion();
        // A second tap gives up the wait.
        if (again || !ready()) return;
        final TLRPC.Chat chat = channel(item.dialogId);
        if (chat == null) return;
        final TLRPC.TL_messages_getDiscussionMessage request = new TLRPC.TL_messages_getDiscussionMessage();
        request.peer = MessagesController.getInputPeer(chat);
        request.msg_id = item.id;
        discussionLoading = loading;
        loading.run(true);
        final int[] id = new int[1];
        id[0] = discussionRequest = fragment.getConnectionsManager().sendRequest(request, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (id[0] != discussionRequest) return;
            endDiscussion();
            if (!ready()) return;
            if (!(response instanceof TLRPC.TL_messages_discussionMessage) || !openThread(chat, item.id, (TLRPC.TL_messages_discussionMessage) response)) {
                notice(R.raw.error, R.string.MaktubFeedCommentsError);
            }
        }), ConnectionsManager.RequestFlagFailOnServerErrors);
        AndroidUtilities.runOnUIThread(discussionTimeout, DISCUSSION_TIMEOUT_MS);
    }

    private boolean openThread(TLRPC.Chat channel, int postId, TLRPC.TL_messages_discussionMessage discussion) {
        final MessagesController controller = fragment.getMessagesController();
        controller.putUsers(discussion.users, false);
        controller.putChats(discussion.chats, false);
        final ArrayList<MessageObject> thread = new ArrayList<>();
        for (TLRPC.Message message : discussion.messages) {
            if (message instanceof TLRPC.TL_messageEmpty) continue;
            message.isThreadMessage = true;
            thread.add(new MessageObject(fragment.getCurrentAccount(), message, true, true));
        }
        if (thread.isEmpty()) return false;
        final Bundle args = new Bundle();
        args.putLong("chat_id", -thread.get(0).getDialogId());
        args.putInt("message_id", Math.max(1, discussion.read_inbox_max_id));
        args.putInt("unread_count", discussion.unread_count);
        // A restricted group explains itself.
        if (!controller.checkCanOpenChat(args, fragment)) return true;
        final ChatActivity chat = new ChatActivity(args);
        chat.setThreadMessages(thread, channel, postId, discussion.read_inbox_max_id, discussion.read_outbox_max_id, null);
        fragment.presentFragment(chat);
        return true;
    }

    /** The user moved on before the comments came. */
    void cancelDiscussion() {
        if (discussionRequest != 0) fragment.getConnectionsManager().cancelRequest(discussionRequest, true);
        endDiscussion();
    }

    private void endDiscussion() {
        AndroidUtilities.cancelRunOnUIThread(discussionTimeout);
        discussionRequest = 0;
        final Utilities.Callback<Boolean> loading = discussionLoading;
        discussionLoading = null;
        if (loading != null) loading.run(false);
    }

    void openLink(FeedItem item) {
        if (ready() && item.linkUrl != null) Browser.openUrl(fragment.getParentActivity(), item.linkUrl);
    }
}
