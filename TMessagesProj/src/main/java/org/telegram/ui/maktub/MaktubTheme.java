package org.telegram.ui.maktub;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.util.SparseIntArray;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeColors;

/**
 * Puts {@link MaktubTokens} on Telegram's {@link Theme} keys for the default day theme ("Blue" with its default accent)
 * and the default night theme ("Dark Blue" with its default accent). The app has no other themes: see
 * {@link #dropSavedThemes} and {@code Theme.ownTheme}.
 */
public final class MaktubTheme {

    private static volatile SparseIntArray day;
    private static SparseIntArray night;

    private MaktubTheme() {
    }

    /** Colors of the default day theme; a key that is absent keeps Telegram's default. */
    public static SparseIntArray day() {
        SparseIntArray colors = day; // read on every color lookup: no lock, building it twice is harmless
        if (colors == null) {
            day = colors = build(false);
        }
        return colors;
    }

    /** Telegram's own brand values on keys that have no entry in {@link #day()}. */
    public static int dayFallback(int color) {
        if (color == ThemeColors.TELEGRAM_COLOR) {
            return MaktubTokens.color(MaktubTokens.FILL, false);
        } else if (color == ThemeColors.TELEGRAM_COLOR_TEXT) {
            return MaktubTokens.color(MaktubTokens.PRIMARY, false);
        } else if (color == ThemeColors.DEFAULT_BLACK_TEXT) {
            return MaktubTokens.color(MaktubTokens.ON_SURFACE, false);
        }
        return color;
    }

    /** Overrides {@code colors} of the default night theme in place. */
    public static synchronized void applyNight(SparseIntArray colors) {
        if (night == null) {
            night = build(true);
        }
        for (int i = 0, n = colors.size(); i < n; i++) {
            final int color = colors.valueAt(i);
            final int neutral = nightNeutral(color);
            if (neutral != color) {
                colors.put(colors.keyAt(i), neutral);
            }
        }
        for (int i = 0, n = night.size(); i < n; i++) {
            colors.put(night.keyAt(i), night.valueAt(i));
        }
    }

    /** Telegram's night surfaces are blue-grey; the ones without a token of their own move to the neutral scale. */
    private static int nightNeutral(int color) {
        if (Color.alpha(color) != 0xFF) {
            return color;
        }
        final float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (hsv[0] < 190 || hsv[0] > 235 || hsv[1] < 0.12f || hsv[1] > 0.6f || hsv[2] > 0.4f) {
            return color;
        }
        final int page = MaktubTokens.color(MaktubTokens.PAGE, true);
        final int sheet = MaktubTokens.color(MaktubTokens.SHEET, true);
        final int field = MaktubTokens.color(MaktubTokens.FIELD, true);
        if (hsv[2] <= 0.2f) {
            return ColorUtils.blendARGB(page, sheet, Math.max(0, Math.min(1, (hsv[2] - 0.15f) / 0.05f)));
        }
        return ColorUtils.blendARGB(sheet, field, Math.min(1, (hsv[2] - 0.2f) / 0.1f));
    }

    /**
     * Runs before {@link Theme} reads its preferences: whatever theme, accent or schedule was saved, only our two themes
     * and the system / day / night choice remain. Chat wallpapers have keys of their own and stay.
     */
    public static void dropSavedThemes(SharedPreferences themeConfig, SharedPreferences main) {
        final SharedPreferences.Editor config = themeConfig.edit();
        for (String key : themeConfig.getAll().keySet()) {
            if (key.equals("themes") || key.equals("themes2") || key.equals("lastDayTheme") || key.equals("lastDarkTheme")
                    || key.startsWith("accents_") || key.startsWith("accent_current_")
                    || key.startsWith("2remoteThemesHash") || key.startsWith("lastLoadingThemesTime")) {
                config.remove(key);
            }
        }
        config.commit();

        final SharedPreferences.Editor editor = main.edit();
        final int savedAuto = main.getInt("selectedAutoNightType", Theme.AUTO_NIGHT_TYPE_SYSTEM);
        final boolean manual = savedAuto == Theme.AUTO_NIGHT_TYPE_NONE;
        if (!manual && savedAuto != Theme.AUTO_NIGHT_TYPE_SYSTEM) { // by schedule or by light: the system decides now
            editor.putInt("selectedAutoNightType", Theme.AUTO_NIGHT_TYPE_SYSTEM);
        }
        final String saved = main.getString("theme", null);
        final boolean night = manual && ("Dark Blue".equals(saved) || "Night".equals(saved) || "Dark".equals(saved));
        editor.putString("theme", night ? "Dark Blue" : "Blue");
        editor.putString("nighttheme", "Dark Blue");
        for (String key : main.getAll().keySet()) {
            if (key.startsWith("accent_for_")) {
                editor.remove(key);
            }
        }
        editor.commit();
    }

    private static final class Table {
        final SparseIntArray colors = new SparseIntArray();
        final boolean dark;

        Table(boolean dark) {
            this.dark = dark;
        }

        int token(int token) {
            return MaktubTokens.color(token, dark);
        }

        void set(int token, int... keys) {
            put(token(token), keys);
        }

        void set(int token, float alpha, int... keys) {
            put(alpha(token(token), alpha), keys);
        }

        void put(int color, int... keys) {
            for (int key : keys) {
                colors.put(key, color);
            }
        }
    }

    private static int alpha(int color, float alpha) {
        return ColorUtils.setAlphaComponent(color, Math.round(Color.alpha(color) * alpha));
    }

    private static SparseIntArray build(boolean dark) {
        final Table t = new Table(dark);
        surfaces(t);
        text(t);
        accents(t);
        dialogs(t);
        bubbles(t);
        avatars(t);
        return t.colors;
    }

    private static void surfaces(Table t) {
        t.set(MaktubTokens.SHEET,
            Theme.key_windowBackgroundWhite,
            Theme.key_actionBarDefaultArchived, Theme.key_actionBarBrowser, Theme.key_chats_menuBackground,
            Theme.key_chat_messagePanelBackground, Theme.key_chat_topPanelBackground, Theme.key_inappPlayerBackground,
            Theme.key_player_background, Theme.key_chat_stickersHintPanel, Theme.key_glass_targetMainTabs,
            Theme.key_glass_targetMainTopPanel, Theme.key_location_actionBackground, Theme.key_chat_goDownButton);
        t.set(MaktubTokens.PAGE, Theme.key_actionBarDefault, Theme.key_actionBarActionModeDefault,
            Theme.key_windowBackgroundGray, Theme.key_graySection, Theme.key_avatar_backgroundActionBarBlue,
            Theme.key_chat_emojiPanelBackground, Theme.key_actionBarDefaultSubmenuSeparator, Theme.key_dialogBackgroundGray);
        t.set(MaktubTokens.POP, Theme.key_actionBarDefaultSubmenuBackground);
        t.set(MaktubTokens.FIELD,
            Theme.key_dialogSearchBackground, Theme.key_chat_emojiSearchBackground, Theme.key_groupcreate_spanBackground,
            Theme.key_chats_unreadCounterMuted, Theme.key_chats_tabUnreadUnactiveBackground, Theme.key_buttonNeutral,
            Theme.key_actionBarActionModeReaction, Theme.key_sharedMedia_linkPlaceholder, Theme.key_sharedMedia_photoPlaceholder);
        t.set(MaktubTokens.OUTLINE_VARIANT, MaktubSkin.isHyperOs() ? 0f : t.dark || MaktubSkin.isOneUi() ? 1f : 0.6f, Theme.key_divider); // HyperOS has no lines between rows
        t.set(MaktubTokens.OUTLINE_VARIANT, t.dark ? 1f : 0.6f, Theme.key_dialogGrayLine);
        // rows of cards (MaktubRows)
        t.set(MaktubTokens.ON_SURFACE_VARIANT, Theme.key_windowBackgroundWhiteBlueHeader);
        t.set(MaktubSkin.isOneUi() ? MaktubTokens.TERTIARY : MaktubTokens.ON_SURFACE_VARIANT, Theme.key_windowBackgroundWhiteValueText);
        t.set(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.ON_PRIMARY_CONTAINER : MaktubTokens.ON_SURFACE, Theme.key_windowBackgroundWhiteGrayIcon);
        t.set(MaktubTokens.OUTLINE_VARIANT,
            Theme.key_windowBackgroundWhiteInputField, Theme.key_dialogInputField, Theme.key_dialogLineProgressBackground,
            Theme.key_chat_replyPanelLine, Theme.key_sheet_scrollUp, Theme.key_login_progressInner);
        t.set(MaktubTokens.ON_SURFACE, 0.08f,
            Theme.key_listSelector, Theme.key_actionBarDefaultSelector, Theme.key_actionBarWhiteSelector,
            Theme.key_actionBarActionModeDefaultSelector, Theme.key_actionBarDefaultArchivedSelector,
            Theme.key_avatar_actionBarSelectorBlue, Theme.key_dialogButtonSelector, Theme.key_stickers_menuSelector,
            Theme.key_actionBarTabSelector, Theme.key_profile_tabSelector);
        t.set(MaktubTokens.SNACKBAR, Theme.key_undo_background, Theme.key_chat_gifSaveHintBackground);
        t.set(MaktubTokens.ON_SNACKBAR, Theme.key_undo_infoColor, Theme.key_chat_gifSaveHintText);
    }

    private static void text(Table t) {
        t.set(MaktubTokens.ON_SURFACE,
            Theme.key_windowBackgroundWhiteBlackText, Theme.key_telegram_color_dialogsLogo, Theme.key_actionBarDefaultTitle, Theme.key_actionBarDefaultIcon,
            Theme.key_actionBarDefaultSearch, Theme.key_actionBarActionModeDefaultIcon, Theme.key_actionBarDefaultSubmenuItem,
            Theme.key_actionBarDefaultSubmenuItemIcon, Theme.key_actionBarDefaultArchivedTitle,
            Theme.key_actionBarDefaultArchivedIcon, Theme.key_actionBarDefaultArchivedSearch, Theme.key_chats_name,
            Theme.key_chats_nameArchived, Theme.key_chats_menuItemText, Theme.key_chats_nameMessage_threeLines,
            Theme.key_chat_messagePanelText, Theme.key_avatar_actionBarIconBlue, Theme.key_profile_title,
            Theme.key_player_actionBarTitle, Theme.key_player_button, Theme.key_inappPlayerTitle, Theme.key_inappPlayerPerformer,
            Theme.key_buttonNeutralText, Theme.key_groupcreate_spanText, Theme.key_glass_tabUnselected,
            Theme.key_location_actionIcon, Theme.key_chat_emojiPanelTrendingTitle);
        t.set(MaktubTokens.ON_SURFACE_VARIANT,
            Theme.key_windowBackgroundWhiteGrayText, Theme.key_windowBackgroundWhiteGrayText2,
            Theme.key_windowBackgroundWhiteGrayText3, Theme.key_windowBackgroundWhiteGrayText4,
            Theme.key_windowBackgroundWhiteGrayText5, Theme.key_windowBackgroundWhiteGrayText6,
            Theme.key_windowBackgroundWhiteGrayText8,
            Theme.key_graySectionText, Theme.key_actionBarDefaultSubtitle, Theme.key_actionBarDefaultSearchPlaceholder,
            Theme.key_actionBarDefaultArchivedSearchPlaceholder, Theme.key_actionBarTabUnactiveText, Theme.key_chats_message,
            Theme.key_chats_messageArchived, Theme.key_chats_message_threeLines, Theme.key_chats_date, Theme.key_chats_pinnedIcon,
            Theme.key_chats_muteIcon, Theme.key_chats_nameMessageArchived, Theme.key_chats_nameMessageArchived_threeLines,
            Theme.key_chats_sentClock, Theme.key_chats_menuItemIcon, Theme.key_emptyListPlaceholder, Theme.key_chat_messagePanelIcons,
            Theme.key_chat_topPanelMessage, Theme.key_chat_topPanelClose, Theme.key_chat_replyPanelClose, Theme.key_chat_muteIcon,
            Theme.key_chat_recordTime, Theme.key_chat_emojiPanelIcon, Theme.key_chat_emojiBottomPanelIcon,
            Theme.key_chat_emojiPanelBackspace, Theme.key_chat_emojiPanelEmptyText, Theme.key_chat_emojiPanelStickerSetName,
            Theme.key_chat_emojiPanelTrendingDescription, Theme.key_chat_emojiSearchIcon, Theme.key_player_actionBarSubtitle,
            Theme.key_player_time, Theme.key_inappPlayerClose, Theme.key_profile_tabText, Theme.key_avatar_subtitleInProfileBlue,
            Theme.key_groupcreate_sectionText, Theme.key_pollCreateIcons, Theme.key_stickers_menu,
            Theme.key_chat_searchPanelIcons, Theme.key_chat_searchPanelText, Theme.key_chat_attachUnactiveTab);
        t.set(MaktubTokens.ON_SURFACE_VARIANT, 0.75f,
            Theme.key_windowBackgroundWhiteHintText, Theme.key_groupcreate_hintText, Theme.key_chat_messagePanelHint);
        t.set(MaktubTokens.ERROR,
            Theme.key_text_RedRegular, Theme.key_text_RedBold, Theme.key_chats_draft, Theme.key_chats_sentError,
            Theme.key_chat_sentError);
        t.set(MaktubTokens.OK, Theme.key_windowBackgroundWhiteGreenText, Theme.key_windowBackgroundWhiteGreenText2,
            Theme.key_chats_secretName, Theme.key_chats_secretIcon);
    }

    private static void accents(Table t) {
        // text, icons and thin lines
        t.set(MaktubTokens.PRIMARY,
            Theme.key_windowBackgroundWhiteBlueText, Theme.key_windowBackgroundWhiteBlueText2,
            Theme.key_windowBackgroundWhiteBlueText3, Theme.key_windowBackgroundWhiteBlueText4,
            Theme.key_windowBackgroundWhiteBlueText5, Theme.key_windowBackgroundWhiteBlueText6,
            Theme.key_windowBackgroundWhiteBlueText7, Theme.key_windowBackgroundWhiteBlueButton,
            Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteLinkText,
            Theme.key_windowBackgroundWhiteInputFieldActivated, Theme.key_progressCircle, Theme.key_actionBarTabActiveText,
            Theme.key_actionBarTabLine, Theme.key_chats_nameMessage, Theme.key_chats_attachMessage,
            Theme.key_chats_actionMessage, Theme.key_chats_menuItemCheck, Theme.key_chat_status, Theme.key_chat_fieldOverlayText,
            Theme.key_chat_replyPanelIcons, Theme.key_chat_replyPanelName, Theme.key_chat_messagePanelSend,
            Theme.key_chat_messagePanelCursor, Theme.key_chat_topPanelLine, Theme.key_chat_topPanelTitle,
            Theme.key_chat_addContact, Theme.key_chat_botSwitchToInlineText, Theme.key_chat_inlineResultIcon,
            Theme.key_chat_recordVoiceCancel, Theme.key_chat_attachActiveTab, Theme.key_chat_emojiPanelIconSelected,
            Theme.key_chat_emojiPanelStickerPackSelectorLine, Theme.key_chat_emojiPanelStickerSetNameHighlight,
            Theme.key_chat_TextSelectionCursor, Theme.key_player_buttonActive, Theme.key_player_progress,
            Theme.key_inappPlayerPlayPause, Theme.key_profile_status, Theme.key_groupcreate_cursor,
            Theme.key_login_progressOuter, Theme.key_picker_enabledButton, Theme.key_featuredStickers_addedIcon,
            Theme.key_featuredStickers_removeButtonText, Theme.key_sharedMedia_startStopLoadIcon,
            Theme.key_changephoneinfo_image2, Theme.key_location_actionActiveIcon, Theme.key_location_sendLocationText,
            Theme.key_glass_tabSelected, Theme.key_glass_tabSelectedText, Theme.key_telegram_color_text,
            Theme.key_fastScrollActive, Theme.key_profile_tabSelectedText, Theme.key_profile_tabSelectedLine,
            Theme.key_contextProgressOuter1, Theme.key_chat_unreadMessagesStartText, Theme.key_profile_creatorIcon,
            Theme.key_location_liveLocationProgress, Theme.key_dialog_liveLocationProgress,
            Theme.key_chat_outTextSelectionCursor);
        t.set(MaktubSkin.current() == MaktubSkin.DEFAULT ? MaktubTokens.PRIMARY : MaktubTokens.TERTIARY,
            Theme.key_chats_sentCheck, Theme.key_chats_sentReadCheck);
        t.set(MaktubTokens.TERTIARY, Theme.key_chats_onlineCircle);
        t.set(MaktubTokens.PRIMARY, 0.25f, Theme.key_windowBackgroundWhiteLinkSelection, Theme.key_dialogLinkSelection,
            Theme.key_chat_linkSelectBackground, Theme.key_chat_textSelectBackground);
        // filled shapes
        t.set(MaktubTokens.FILL,
            Theme.key_telegram_color, Theme.key_windowBackgroundChecked, Theme.key_chats_unreadCounter,
            Theme.key_chats_tabUnreadActiveBackground, Theme.key_chats_actionBackground, Theme.key_chats_archiveBackground,
            Theme.key_chats_archivePullDownBackgroundActive, Theme.key_chats_verifiedBackground, Theme.key_checkbox,
            Theme.key_checkboxSquareBackground, Theme.key_radioBackgroundChecked, Theme.key_switchTrackChecked,
            Theme.key_switch2TrackChecked, Theme.key_switchTrackBlueChecked, Theme.key_featuredStickers_addButton,
            Theme.key_featuredStickers_addButton2, Theme.key_featuredStickers_unread, Theme.key_chat_attachCheckBoxBackground,
            Theme.key_chat_goDownButtonCounterBackground, Theme.key_chat_messagePanelVoiceBackground,
            Theme.key_chat_recordedVoiceBackground, Theme.key_chat_emojiPanelNewTrending, Theme.key_picker_badge,
            Theme.key_passport_authorizeBackground, Theme.key_location_sendLocationBackground,
            Theme.key_location_placeLocationBackground, Theme.key_returnToCallBackground, Theme.key_avatar_backgroundSaved,
            Theme.key_avatar_background2Saved, Theme.key_avatar_backgroundArchivedHidden, Theme.key_files_folderIconBackground,
            Theme.key_chat_editMediaButton, Theme.key_botKeyboard_button_primary);
        t.put(ColorUtils.blendARGB(t.token(MaktubTokens.FILL), Color.BLACK, 0.12f),
            Theme.key_chats_actionPressedBackground, Theme.key_featuredStickers_addButtonPressed,
            Theme.key_passport_authorizeBackgroundSelected);
        t.set(MaktubTokens.ON_FILL,
            Theme.key_windowBackgroundCheckText, Theme.key_chats_unreadCounterText, Theme.key_chats_actionIcon,
            Theme.key_chats_archiveIcon, Theme.key_chats_archiveText, Theme.key_chats_verifiedCheck, Theme.key_checkboxCheck,
            Theme.key_checkboxSquareCheck, Theme.key_featuredStickers_buttonText, Theme.key_featuredStickers_buttonProgress,
            Theme.key_chat_attachCheckBoxCheck, Theme.key_chat_goDownButtonCounter, Theme.key_chat_messagePanelVoicePressed);
        t.set(MaktubTokens.TRACK, Theme.key_switchTrack, Theme.key_radioBackground, Theme.key_checkboxSquareUnchecked,
            Theme.key_windowBackgroundUnchecked, Theme.key_chats_archivePinBackground, Theme.key_chats_archivePullDownBackground);
        t.set(MaktubTokens.DANGER, Theme.key_fill_RedNormal);
    }

    private static void dialogs(Table t) {
        t.set(MaktubTokens.POP, Theme.key_dialogBackground);
        t.set(MaktubTokens.ON_SURFACE, Theme.key_dialogTextBlack, Theme.key_dialogIcon, Theme.key_dialogSearchText);
        t.set(MaktubTokens.ON_SURFACE_VARIANT,
            Theme.key_dialogTextGray2, Theme.key_dialogTextGray3, Theme.key_dialogTextGray4, Theme.key_dialogTextHint,
            Theme.key_dialogSearchHint, Theme.key_dialogSearchIcon, Theme.key_dialogEmptyImage, Theme.key_dialogEmptyText);
        t.set(MaktubTokens.PRIMARY,
            Theme.key_dialogTextLink, Theme.key_dialogTextBlue, Theme.key_dialogTextBlue2, Theme.key_dialogTextBlue4,
            Theme.key_dialogTextGray, Theme.key_dialogInputFieldActivated, Theme.key_dialogButton, Theme.key_dialogLineProgress);
        t.set(MaktubTokens.FILL,
            Theme.key_dialogTopBackground, Theme.key_dialogCheckboxSquareBackground, Theme.key_dialogRadioBackgroundChecked,
            Theme.key_dialogRoundCheckBox, Theme.key_dialogFloatingButton);
        t.set(MaktubTokens.ON_FILL,
            Theme.key_dialogCheckboxSquareCheck, Theme.key_dialogRoundCheckBoxCheck, Theme.key_dialogFloatingIcon);
        t.set(MaktubTokens.TRACK, Theme.key_dialogCheckboxSquareUnchecked, Theme.key_dialogRadioBackground);
    }

    private static void bubbles(Table t) {
        final int in = t.token(MaktubTokens.BUBBLE_IN);
        final int onIn = t.token(MaktubTokens.ON_BUBBLE_IN);
        final int inAccent = t.token(MaktubTokens.PRIMARY);
        final int inSoft = alpha(onIn, 0.62f);
        final int inTrack = alpha(onIn, 0.16f);
        t.put(in, Theme.key_chat_inBubble, Theme.key_chat_inMediaIcon, Theme.key_chat_inContactIcon);
        t.put(ColorUtils.blendARGB(in, inAccent, 0.12f), Theme.key_chat_inBubbleSelected, Theme.key_chat_inMediaIconSelected);
        t.put(onIn, Theme.key_chat_messageTextIn, Theme.key_chat_inReplyMessageText, Theme.key_chat_inContactPhoneText,
            Theme.key_chat_inContactPhoneSelectedText, Theme.key_chat_inAudioPerformerText,
            Theme.key_chat_inAudioPerformerSelectedText);
        t.put(inSoft, Theme.key_chat_inTimeText, Theme.key_chat_inTimeSelectedText, Theme.key_chat_inViews,
            Theme.key_chat_inViewsSelected, Theme.key_chat_inMenu, Theme.key_chat_inMenuSelected, Theme.key_chat_inSentClock,
            Theme.key_chat_inSentClockSelected, Theme.key_chat_inAdminText, Theme.key_chat_inAdminSelectedText,
            Theme.key_chat_inReplyMediaMessageText, Theme.key_chat_inReplyMediaMessageSelectedText,
            Theme.key_chat_inAudioDurationText, Theme.key_chat_inAudioDurationSelectedText, Theme.key_chat_inFileInfoText,
            Theme.key_chat_inFileInfoSelectedText, Theme.key_chat_inVenueInfoText, Theme.key_chat_inVenueInfoSelectedText);
        t.put(inAccent, Theme.key_chat_messageLinkIn, Theme.key_chat_inReplyLine, Theme.key_chat_inReplyNameText,
            Theme.key_chat_inForwardedNameText, Theme.key_chat_inViaBotNameText, Theme.key_chat_inPreviewLine,
            Theme.key_chat_inPreviewInstantText, Theme.key_chat_inInstant, Theme.key_chat_inInstantSelected,
            Theme.key_chat_inSiteNameText, Theme.key_chat_inContactNameText, Theme.key_chat_inAudioTitleText,
            Theme.key_chat_inFileNameText, Theme.key_chat_inAudioSeekbarFill, Theme.key_chat_inVoiceSeekbarFill,
            Theme.key_chat_inLoader, Theme.key_chat_inLoaderSelected, Theme.key_chat_inContactBackground,
            Theme.key_chat_inQuote, Theme.key_chat_inReactionButtonBackground, Theme.key_chat_inReactionButtonText);
        t.put(t.token(MaktubTokens.ON_PRIMARY), Theme.key_chat_inReactionButtonTextSelected);
        t.put(inTrack, Theme.key_chat_inAudioSeekbar, Theme.key_chat_inAudioSeekbarSelected, Theme.key_chat_inVoiceSeekbar,
            Theme.key_chat_inVoiceSeekbarSelected, Theme.key_chat_inFileProgress, Theme.key_chat_inFileProgressSelected,
            Theme.key_chat_inFileBackground, Theme.key_chat_inFileBackgroundSelected, Theme.key_chat_inLocationBackground);

        final int out = t.token(MaktubTokens.BUBBLE_OUT);
        final int onOut = t.token(MaktubTokens.ON_BUBBLE_OUT);
        // the default skin has a pale outgoing bubble, the other two a solid blue one
        final int outAccent = MaktubSkin.current() == MaktubSkin.DEFAULT ? t.token(MaktubTokens.PRIMARY) : onOut;
        final int outSoft = alpha(onOut, 0.72f);
        final int outTrack = alpha(onOut, 0.2f);
        t.put(out, Theme.key_chat_outBubble, Theme.key_chat_outMediaIcon, Theme.key_chat_outMediaIconSelected,
            Theme.key_chat_outContactIcon, Theme.key_chat_outReactionButtonTextSelected);
        t.put(ColorUtils.blendARGB(out, onOut, 0.12f), Theme.key_chat_outBubbleSelected);
        t.put(0, Theme.key_chat_outBubbleGradient1, Theme.key_chat_outBubbleGradient2, Theme.key_chat_outBubbleGradient3);
        t.put(onOut, Theme.key_chat_messageTextOut, Theme.key_chat_outReplyMessageText, Theme.key_chat_outContactPhoneText,
            Theme.key_chat_outContactPhoneSelectedText, Theme.key_chat_outAudioPerformerText,
            Theme.key_chat_outAudioPerformerSelectedText);
        t.put(outSoft, Theme.key_chat_outTimeText, Theme.key_chat_outTimeSelectedText, Theme.key_chat_outViews,
            Theme.key_chat_outViewsSelected, Theme.key_chat_outMenu, Theme.key_chat_outMenuSelected, Theme.key_chat_outSentClock,
            Theme.key_chat_outSentClockSelected, Theme.key_chat_outAdminText, Theme.key_chat_outAdminSelectedText,
            Theme.key_chat_outReplyMediaMessageText, Theme.key_chat_outReplyMediaMessageSelectedText,
            Theme.key_chat_outAudioDurationText, Theme.key_chat_outAudioDurationSelectedText, Theme.key_chat_outFileInfoText,
            Theme.key_chat_outFileInfoSelectedText, Theme.key_chat_outVenueInfoText, Theme.key_chat_outVenueInfoSelectedText);
        t.put(outAccent, Theme.key_chat_messageLinkOut, Theme.key_chat_outReplyLine, Theme.key_chat_outReplyLine2,
            Theme.key_chat_outReplyNameText, Theme.key_chat_outForwardedNameText, Theme.key_chat_outViaBotNameText,
            Theme.key_chat_outPreviewLine, Theme.key_chat_outPreviewInstantText, Theme.key_chat_outInstant,
            Theme.key_chat_outInstantSelected, Theme.key_chat_outSiteNameText, Theme.key_chat_outContactNameText,
            Theme.key_chat_outAudioTitleText, Theme.key_chat_outFileNameText, Theme.key_chat_outAudioSeekbarFill,
            Theme.key_chat_outVoiceSeekbarFill, Theme.key_chat_outLoader, Theme.key_chat_outLoaderSelected,
            Theme.key_chat_outContactBackground, Theme.key_chat_outQuote, Theme.key_chat_outReactionButtonBackground,
            Theme.key_chat_outReactionButtonText, Theme.key_chat_outSentCheck, Theme.key_chat_outSentCheckSelected,
            Theme.key_chat_outSentCheckRead, Theme.key_chat_outSentCheckReadSelected);
        t.put(outTrack, Theme.key_chat_outAudioSeekbar, Theme.key_chat_outAudioSeekbarSelected, Theme.key_chat_outVoiceSeekbar,
            Theme.key_chat_outVoiceSeekbarSelected, Theme.key_chat_outFileProgress, Theme.key_chat_outFileProgressSelected,
            Theme.key_chat_outFileBackground, Theme.key_chat_outFileBackgroundSelected);
    }

    /** Telegram's order of tones (red, orange, violet, green, cyan, blue, pink) on ours. */
    private static final int[] AVATAR_TONES = {4, 3, 6, 2, 1, 0, 5};

    private static void avatars(Table t) {
        for (int i = 0; i < AVATAR_TONES.length; i++) {
            final int background = MaktubTokens.avatarBackground(AVATAR_TONES[i], t.dark);
            t.put(background, Theme.keys_avatar_background[i], Theme.keys_avatar_background2[i]);
        }
    }

    /** Ink for the letters on an avatar painted with one of our tones; {@code fallback} on any other color. */
    public static int avatarInk(int background, int fallback) {
        for (int tone = 0; tone < MaktubTokens.AVATAR_TONES; tone++) {
            if (background == MaktubTokens.avatarBackground(tone, false)) {
                return MaktubTokens.avatarText(tone, false);
            }
            if (background == MaktubTokens.avatarBackground(tone, true)) {
                return MaktubTokens.avatarText(tone, true);
            }
        }
        return fallback;
    }
}
