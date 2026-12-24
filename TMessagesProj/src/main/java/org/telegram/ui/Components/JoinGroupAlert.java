/*
 * This is the source code of Telegram for Android v. 5.x.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.graphics.PorterDuff;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BotGuardHelper;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.ImageLocation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.group.MaktubPillButton;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.SimpleTextView;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ChatActivity;

import androidx.core.widget.NestedScrollView;

public class JoinGroupAlert extends BottomSheet {

    private int themedNavigationBarColor;

    @Override
    public void onThemeColorsChanged() {
        super.onThemeColorsChanged();
        try {
            if (navBarColor == themedNavigationBarColor) {
                final int color = getThemedColor(Theme.key_windowBackgroundWhite);
                if (color != navBarColor) {
                    fixNavigationBar(color);
                    themedNavigationBarColor = navBarColor;
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public static final int ORIGINATION_OTHER = -1;
    public static final int ORIGINATION_SPONSORED_CHAT = 0;

    private final String hash;
    private final BaseFragment fragment;
    private TLRPC.ChatInvite chatInvite;
    private TLRPC.Chat currentChat;
    private TextView requestTextView;
    private RadialProgressView requestProgressView;

    public JoinGroupAlert(final Context context, TLObject obj, String group, BaseFragment parentFragment, Theme.ResourcesProvider resourcesProvider) {
        this(context, obj, group, parentFragment, resourcesProvider, ORIGINATION_OTHER);
    }

    public JoinGroupAlert(final Context context, TLObject obj, String group, BaseFragment parentFragment, Theme.ResourcesProvider resourcesProvider, int origination) {
        super(context, false, resourcesProvider);
        setApplyBottomPadding(false);
        setApplyTopPadding(false);
        fixNavigationBarKey(Theme.key_windowBackgroundWhite);
        themedNavigationBarColor = navBarColor;

        final long dialogId;
        fragment = parentFragment;
        if (obj instanceof TLRPC.ChatInvite) {
            chatInvite = (TLRPC.ChatInvite) obj;
            dialogId = chatInvite.chat != null ? -chatInvite.chat.id : 0;
        } else if (obj instanceof TLRPC.Chat) {
            currentChat = (TLRPC.Chat) obj;
            dialogId = currentChat.id;
        } else {
            dialogId = 0;
        }
        hash = group;

        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(LinearLayout.VERTICAL);
        linearLayout.setClickable(true);

        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.addView(linearLayout);

        NestedScrollView scrollView = new NestedScrollView(context);
        scrollView.addView(frameLayout);
        setCustomView(scrollView);

        String title = null, about = null;
        AvatarDrawable avatarDrawable;
        boolean verified = false;
        boolean scam = false;
        boolean fake = false;
        int participants_count = 0;

        BackupImageView avatarImageView = new BackupImageView(context);
        avatarImageView.setRoundRadius(dp(48));
        linearLayout.addView(avatarImageView, LayoutHelper.createLinear(96, 96, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 24, 0, 0));

        if (chatInvite != null) {
            if (chatInvite.chat != null) {
                avatarDrawable = new AvatarDrawable(chatInvite.chat);
                title = chatInvite.chat.title;
                participants_count = chatInvite.chat.participants_count;
                avatarImageView.setForUserOrChat(chatInvite.chat, avatarDrawable, chatInvite);
            } else {
                avatarDrawable = new AvatarDrawable();
                avatarDrawable.setInfo(0, chatInvite.title, null);
                title = chatInvite.title;
                participants_count = chatInvite.participants_count;
                TLRPC.PhotoSize size = FileLoader.getClosestPhotoSizeWithSize(chatInvite.photo.sizes, 50);
                avatarImageView.setImage(ImageLocation.getForPhoto(size, chatInvite.photo), "50_50", avatarDrawable, chatInvite);
            }
            about = chatInvite.about;
            verified = chatInvite.verified;
            fake = chatInvite.fake;
            scam = chatInvite.scam;
        } else if (currentChat != null) {
            avatarDrawable = new AvatarDrawable(currentChat);
            title = currentChat.title;
            TLRPC.ChatFull chatFull = MessagesController.getInstance(currentAccount).getChatFull(currentChat.id);
            about = chatFull != null ? chatFull.about : null;
            participants_count = Math.max(currentChat.participants_count, chatFull != null ? chatFull.participants_count : 0);
            avatarImageView.setForUserOrChat(currentChat, avatarDrawable, currentChat);
            verified = currentChat.verified;
            fake = currentChat.fake;
            scam = currentChat.scam;
        }

        SimpleTextView simpleTextView = new SimpleTextView(context);
        simpleTextView.setTypeface(MaktubFonts.weight(MaktubSkin.isOneUi() ? 700 : MaktubSkin.isHyperOs() ? 500 : 600));
        simpleTextView.setTextSize(MaktubSkin.current() == MaktubSkin.DEFAULT ? 20 : 22);
        ThemeBind.textColor(simpleTextView, Theme.key_dialogTextBlack, resourcesProvider);
        simpleTextView.setText(title);
        simpleTextView.setGravity(Gravity.CENTER);
        linearLayout.addView(simpleTextView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 24, 16, 24, participants_count > 0 ? 2 : 12));

        if (scam || fake) {
            simpleTextView.setRightDrawable(getScamDrawable(scam ? 0 : 1));
        } else if (verified) {
            simpleTextView.setRightDrawable(getVerifiedCrossfadeDrawable());
        }

        final boolean isChannel = chatInvite != null && (chatInvite.channel && !chatInvite.megagroup || ChatObject.isChannelAndNotMegaGroup(chatInvite.chat)) || ChatObject.isChannel(currentChat) && !currentChat.megagroup;
        boolean hasAbout = !TextUtils.isEmpty(about);

        TextView textView = new TextView(context);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
        ThemeBind.textColor(textView, Theme.key_dialogTextGray3, resourcesProvider);
        textView.setSingleLine(true);
        textView.setEllipsize(TextUtils.TruncateAt.END);

        if (chatInvite != null && origination == ORIGINATION_SPONSORED_CHAT) {
            textView.setText(getString(R.string.ChannelPublic));
        } else {
            textView.setText(isChannel
                    ? getString(R.string.ChannelPrivate)
                    : getString(R.string.MegaPrivate)
            );
        }
        linearLayout.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 10, 0, 10, hasAbout ? 0 : 20));

        if (hasAbout) {
            TextView aboutTextView = new TextView(context);
            aboutTextView.setGravity(Gravity.CENTER);
            aboutTextView.setText(about);
            ThemeBind.textColor(aboutTextView, Theme.key_dialogTextBlack, resourcesProvider);
            aboutTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 15);
            linearLayout.addView(aboutTextView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 32, 12, 32, 20));
        }

        if (chatInvite == null || chatInvite.request_needed) {
            FrameLayout requestFrameLayout = new FrameLayout(getContext());

            requestProgressView = new RadialProgressView(getContext(), resourcesProvider);
            requestProgressView.setProgressColorKey(Theme.key_featuredStickers_addButton);
            requestProgressView.setSize(dp(32));
            requestProgressView.setVisibility(View.INVISIBLE);
            requestFrameLayout.addView(requestProgressView, LayoutHelper.createFrame(48, 48, Gravity.CENTER));

            requestTextView = new MaktubPillButton(getContext(), MaktubPillButton.FILL, resourcesProvider);
            requestTextView.setText(getString(isChannel ? R.string.RequestToJoinChannel : R.string.RequestToJoinGroup));
            requestTextView.setOnClickListener((view) -> {
                AndroidUtilities.runOnUIThread(() -> {
                    if (!isDismissed()) {
                        requestTextView.setVisibility(View.INVISIBLE);
                        requestProgressView.setVisibility(View.VISIBLE);
                    }
                }, 400);
                if (chatInvite == null && currentChat != null) {
                    MessagesController.getInstance(currentAccount).addUserToChat(
                            currentChat.id,
                            UserConfig.getInstance(currentAccount).getCurrentUser(),
                            0,
                            null,
                            null,
                            true,
                            this::dismiss,
                            err -> {
                                if (err != null && "INVITE_REQUEST_SENT".equals(err.text)) {
                                    setOnDismissListener(di -> showBulletin(getContext(), fragment, bulletinFactory, isChannel));
                                }
                                dismiss();
                                return false;
                            }
                    );
                } else {
                    final TLRPC.TL_messages_importChatInvite request = new TLRPC.TL_messages_importChatInvite();
                    request.hash = hash;
                    ConnectionsManager.getInstance(currentAccount).sendRequest(request, (response, error) -> {
                        final TLRPC.Updates updates;
                        if (response instanceof TLRPC.TL_chatInviteJoinResultOk) {
                            updates = ((TLRPC.TL_chatInviteJoinResultOk) response).updates;
                            MessagesController.getInstance(currentAccount).processUpdates(updates, false);
                        } else if (response instanceof TLRPC.TL_chatInviteJoinResultWebView) {
                            TLRPC.TL_chatInviteJoinResultWebView resultWebView = (TLRPC.TL_chatInviteJoinResultWebView) response;
                            AndroidUtilities.runOnUIThread(() -> {
                                MessagesController.getInstance(currentAccount).putUsers(resultWebView.users, false);
                                BotGuardHelper.getInstance(currentAccount).openGuardBotWebApp(dialogId,
                                        resultWebView.bot_id, resultWebView.query_id);
                            });
                            updates = null;
                        } else {
                            updates = null;
                        }

                        AndroidUtilities.runOnUIThread(() -> {
                            if (fragment == null || fragment.getParentActivity() == null) {
                                return;
                            }
                            if (error != null) {
                                if ("INVITE_REQUEST_SENT".equals(error.text)) {
                                    setOnDismissListener(di -> showBulletin(getContext(), fragment, bulletinFactory, isChannel));
                                } else {
                                    AlertsCreator.processError(currentAccount, error, fragment, request);
                                }
                            }
                            dismiss();
                        });
                    }, ConnectionsManager.RequestFlagFailOnServerErrors);
                }
            });
            requestFrameLayout.addView(requestTextView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, MaktubPillButton.height()));

            TextView descriptionTextView = new TextView(getContext());
            descriptionTextView.setGravity(Gravity.CENTER);
            descriptionTextView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
            descriptionTextView.setText(getString(isChannel ? R.string.RequestToJoinChannelDescription : R.string.RequestToJoinGroupDescription));
            ThemeBind.textColor(descriptionTextView, Theme.key_dialogTextGray3, resourcesProvider);
            linearLayout.addView(descriptionTextView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 24, 0, 24, 20));
            addButtons(linearLayout, requestFrameLayout);
        } else if (chatInvite != null) {
            if (!chatInvite.participants.isEmpty()) {
                int participantsCount = chatInvite.participants.size();
                int visibleAvatarsCount = Math.min(participantsCount, 3);
                float factor = 0.65f;
                int avatarSize = 40;
                AvatarsImageView avatarsImageView = new AvatarsImageView(context, false);
                avatarsImageView.setAvatarsTextSize(dp(20));
                avatarsImageView.setSize(dp(avatarSize));
                avatarsImageView.setCount(visibleAvatarsCount);
                avatarsImageView.setStepFactor(factor);
                for (int i = 0; i < visibleAvatarsCount; i++) {
                    avatarsImageView.setObject(i, UserConfig.selectedAccount, chatInvite.participants.get(i));
                }
                avatarsImageView.commitTransition(false);
                int avatarContainerWidth = (int) (avatarSize + (visibleAvatarsCount - 1) * (avatarSize * factor + 1));
                linearLayout.addView(avatarsImageView, LayoutHelper.createLinear(avatarContainerWidth, 44, Gravity.CENTER, 0, 2, 0, 4));

                textView = new TextView(context);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
                ThemeBind.textColor(textView, Theme.key_dialogTextGray3, resourcesProvider);
                textView.setGravity(Gravity.CENTER);

                String txt;
                if (visibleAvatarsCount == 1) {
                    txt = ellipsize(textView, chatInvite, 0).toString();
                } else if (visibleAvatarsCount == 2) {
                    txt = LocaleController.formatString(
                            "RequestToJoinMembersTwo", R.string.RequestToJoinMembersTwo,
                            ellipsize(textView, chatInvite, 0),
                            ellipsize(textView, chatInvite, 1)
                    );
                } else if (participants_count == 3) {
                    txt = LocaleController.formatString(
                            "RequestToJoinMembersThree", R.string.RequestToJoinMembersThree,
                            ellipsize(textView, chatInvite, 0),
                            ellipsize(textView, chatInvite, 1),
                            ellipsize(textView, chatInvite, 2)
                    );
                } else {
                    int count = Math.max(participants_count - visibleAvatarsCount, 2);
                    txt = String.format(
                            LocaleController.getPluralString("RequestToJoinMembersAll", count),
                            ellipsize(textView, chatInvite, 0),
                            ellipsize(textView, chatInvite, 1),
                            count
                    );
                }

                textView.setText(txt);
                linearLayout.addView(textView, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 10, 0, 10, 24));
            }

            boolean isJoinToChannel = chatInvite.channel && !chatInvite.megagroup || ChatObject.isChannel(chatInvite.chat) && !chatInvite.chat.megagroup;
            final TextView joinTextView = new MaktubPillButton(getContext(), MaktubPillButton.FILL, resourcesProvider);
            joinTextView.setText(getString(isJoinToChannel ? R.string.ProfileJoinChannel : R.string.ProfileJoinGroup));
            addButtons(linearLayout, joinTextView);
            joinTextView.setOnClickListener(v -> {
                dismiss();
                final TLRPC.TL_messages_importChatInvite req = new TLRPC.TL_messages_importChatInvite();
                req.hash = hash;
                ConnectionsManager.getInstance(currentAccount).sendRequestTyped(req, null, (response, error) -> {
                    final TLRPC.Updates updates;
                    if (response instanceof TLRPC.TL_chatInviteJoinResultOk) {
                        updates = ((TLRPC.TL_chatInviteJoinResultOk) response).updates;
                        MessagesController.getInstance(currentAccount).processUpdates(updates, false);
                    } else if (response instanceof TLRPC.TL_chatInviteJoinResultWebView) {
                        TLRPC.TL_chatInviteJoinResultWebView resultWebView = (TLRPC.TL_chatInviteJoinResultWebView) response;
                        AndroidUtilities.runOnUIThread(() -> {
                            MessagesController.getInstance(currentAccount).putUsers(resultWebView.users, false);
                            BotGuardHelper.getInstance(currentAccount).openGuardBotWebApp(dialogId,
                                    resultWebView.bot_id, resultWebView.query_id);
                        });
                        updates = null;
                    } else {
                        updates = null;
                    }
                    AndroidUtilities.runOnUIThread(() -> {
                        if (fragment == null || fragment.getParentActivity() == null) {
                            return;
                        }
                        if (error == null) {
                            if (updates != null && !updates.chats.isEmpty()) {
                                final TLRPC.Chat chat = updates.chats.get(0);
                                chat.left = false;
                                chat.kicked = false;
                                MessagesController.getInstance(currentAccount).putUsers(updates.users, false);
                                MessagesController.getInstance(currentAccount).putChats(updates.chats, false);
                                openChat(chat.id, !ChatObject.isChannelAndNotMegaGroup(chat));
                            }
                        } else {
                            if ("USER_ALREADY_PARTICIPANT".equals(error.text) && origination == ORIGINATION_SPONSORED_CHAT && chatInvite != null && chatInvite.chat != null) {
                                openChat(chatInvite.chat.id, false);
                            } else {
                                AlertsCreator.processError(currentAccount, error, fragment, req);
                            }
                        }
                    });
                }, ConnectionsManager.RequestFlagFailOnServerErrors);
            });
        }
    }

    private BulletinFactory bulletinFactory;

    public JoinGroupAlert setBulletinFactory(BulletinFactory bulletinFactory) {
        this.bulletinFactory = bulletinFactory;
        return this;
    }

    private Drawable getVerifiedCrossfadeDrawable() {
        Drawable verifiedDrawable = Theme.dialogs_verifiedDrawable;
        Drawable verifiedCheckDrawable = Theme.dialogs_verifiedCheckDrawable;
        return new CombinedDrawable(verifiedDrawable, verifiedCheckDrawable);
    }

    public static void showBulletin(Context context, BaseFragment fragment, boolean isChannel) {
        showBulletin(context, fragment, BulletinFactory.of(fragment), isChannel);
    }

    public static void showBulletin(Context context, BaseFragment fragment, BulletinFactory bulletinFactory, boolean isChannel) {
        if (context == null) {
            if (fragment != null) {
                context = fragment.getContext();
            }
            if (context == null) {
                return;
            }
            return;
        }
        if (bulletinFactory == null) {
            bulletinFactory = BulletinFactory.of(fragment);
        }

        Bulletin.TwoLineLottieLayout layout = new Bulletin.TwoLineLottieLayout(context, fragment.getResourceProvider());
        layout.imageView.setAnimation(R.raw.timer_3, 28, 28);
        layout.titleTextView.setText(getString(R.string.RequestToJoinSent));
        String subTitle = isChannel
                ? getString(R.string.RequestToJoinChannelSentDescription)
                : getString(R.string.RequestToJoinGroupSentDescription);
        layout.subtitleTextView.setText(subTitle);
        bulletinFactory.create(layout, Bulletin.DURATION_LONG).show();
    }

    /** The main button and "Cancel": under it, or before it in HyperOS. */
    private void addButtons(LinearLayout layout, View primary) {
        final MaktubPillButton cancel = new MaktubPillButton(getContext(), MaktubPillButton.GRAY, resourcesProvider);
        cancel.setText(getString(R.string.Cancel));
        cancel.setOnClickListener(v -> dismiss());
        if (MaktubSkin.isHyperOs()) {
            final LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.addView(cancel, LayoutHelper.createLinear(0, MaktubPillButton.height(), 1f, 0, 0, 6, 0));
            row.addView(primary, LayoutHelper.createLinear(0, MaktubPillButton.height(), 1f, 6, 0, 0, 0));
            layout.addView(row, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 16, 4, 16, 16));
        } else {
            layout.addView(primary, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, MaktubPillButton.height(), 16, 4, 16, 8));
            layout.addView(cancel, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, MaktubPillButton.height(), 16, 0, 16, 12));
        }
    }

    private CharSequence ellipsize(TextView textView, TLRPC.ChatInvite chatInvite, int pos) {
        String firstName = chatInvite.participants.get(pos).first_name;
        if (firstName == null) {
            firstName = "";
        }
        return TextUtils.ellipsize(firstName.trim(), textView.getPaint(), dp(120), TextUtils.TruncateAt.END);
    }

    private Drawable getScamDrawable(int type) {
        return type == 0 ? Theme.dialogs_scamDrawable : Theme.dialogs_fakeDrawable;
    }

    private void openChat(long chatId, boolean showJoined) {
        Bundle args = new Bundle();
        args.putLong("chat_id", chatId);
        if (MessagesController.getInstance(currentAccount).checkCanOpenChat(args, fragment)) {
            ChatActivity chatActivity = new ChatActivity(args) {
                private boolean shownToast = false;
                @Override
                public void onBecomeFullyVisible() {
                    super.onBecomeFullyVisible();
                    if (!shownToast && showJoined) {
                        shownToast = true;
                        final TLRPC.Chat chat = getMessagesController().getChat(chatId);
                        if (ChatObject.canManageMyTag(chat)) {
                            BulletinFactory.of(this)
                                .createSimpleBulletin(R.raw.contact_check, getString(R.string.JoinedGroup), getString(R.string.JoinedGroupAddTag), () -> {
                                    if (!AndroidUtilities.isContextSafe(getContext())) return;
                                    TagEditCell.showSheet(getContext(), currentAccount, -chatId, getUserConfig().getCurrentUser(), null, chat.admin_rights != null, chat.creator, resourcesProvider);
                                })
                                .hideAfterBottomSheet(false)
                                .show(true);
                        } else {
                            BulletinFactory.of(this)
                                .createSimpleBulletin(R.raw.contact_check, getString(R.string.JoinedGroup))
                                .hideAfterBottomSheet(false)
                                .show(true);
                        }
                    }
                }
            };
            fragment.presentFragment(chatActivity, fragment instanceof ChatActivity);
        }
    }
}
