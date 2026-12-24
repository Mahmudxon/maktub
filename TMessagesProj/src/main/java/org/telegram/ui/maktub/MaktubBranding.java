package org.telegram.ui.maktub;

import java.util.HashMap;

/**
 * Telegram's cloud language packs call this app "Telegram". This puts the app's own name back into the strings
 * that name the app itself. Strings about the Telegram service (accounts, servers, Premium, ads) are left alone.
 * The bundled strings.xml files already carry the right name for the same keys.
 */
public final class MaktubBranding {

    public static final String APP_NAME = "Maktub Messenger";
    public static final String APP_NAME_SHORT = "Maktub";

    /** Maktub's own policy; it links to Telegram's. Not a string resource, because Telegram's cloud language packs would replace it. */
    public static final String PRIVACY_POLICY_URL = "https://mahmudxon.github.io/maktub/privacy.html";

    /** The logo's blue, top to bottom; the same as in icon_background_sa.xml. */
    public static final int LOGO_TOP = 0xFF37BBFE, LOGO_BOTTOM = 0xFF229ED9;

    private static final String[] TELEGRAM_NAMES = {"Telegram", "تيليجرام", "تليجرام", "تيليغرام", "텔레그램"};

    private static final String[] APP_KEYS = {
        "NoChats", "NotificationsPermissionAlertSubtitle", "ImportImportingInfo", "NotificationHiddenName",
        "NotificationHiddenChatName", "SecretChatName", "UpdateContactsMessage", "CreateNewThemeAlert",
        "ProfilePopupNotificationInfo", "TelegramVersion", "LowDiskSpaceMessage", "ClearingCacheDescription",
        "QRCodePermissionNoCameraWithHint", "AppUpdate", "AppUpdateBeta", "UpdateTelegram", "UpdateAppAlert",
        "LocalDatabaseInfo", "LiveLocationPausedText", "ChangePasscodeInfo", "EnterYourPasscodeInfo",
        "EnterYourTelegramPasscode", "ScreenCaptureAlert", "StorageUsageTelegram", "StorageUsageTelegramLess",
        "IncomingCallsSystemSettingDescription", "UnsupportedMedia2", "AllowReadCall", "AllowReadCallAndLog", "AllowReadCallLog",
        "AllowFillNumber", "PermissionStorageWithHint", "PermissionNoAudioWithHint", "PermissionNoBluetoothWithHint",
        "PermissionNoAudioVideoWithHint", "PermissionNoCameraWithHint", "PermissionNoCameraMicVideo", "PermissionNoLocation",
        "PermissionNoLocationStory", "PermissionNoLocationFriends", "PermissionNoLocationNavigation",
        "PermissionNoContactsSharing", "PermissionNoContactsSaving", "PermissionNoStorageAvatar",
        "PermissionNoAudioStorageStory", "PermissionDrawAboveOtherApps", "PermissionDrawAboveOtherAppsGroupCall",
        "PermissionXiaomiLockscreen", "PermissionFSILockscreen", "PermissionBackgroundLocation", "ClearTelegramCache",
        "TelegramCacheSize", "LocalDatabaseSize", "Page1Title", "Page2Message", "Page3Message", "Page4Message", "Page5Message",
        "Page6Message", "VoipInCallBranding", "VoipInVideoCallBranding", "VoipInConferenceCallBranding", "VoipOutgoingCall",
        "VoipRateCallAlert", "VoipNeedMicPermissionWithHint", "VoipNeedMicCameraPermissionWithHint", "VoipNeedCameraPermission",
        "CallViaTelegram", "VideoCallViaTelegram", "VoiceCallViaTelegram", "VoipInCallBrandingWithName",
        "VoipInVideoCallBrandingWithName", "VoipErrorUnknown", "OptimizingTelegram", "MigrateOldFolderDescription",
        "AllowBackgroundActivityInfo", "AllowBackgroundActivityInfoOneUIBelowS", "AllowBackgroundActivityInfoOneUIAboveS",
        "CreatePasscodeInfoPIN", "CreatePasscodeInfoPassword", "TelegramTones", "PremiumPreviewAppIconDescription",
        "SdCardAlert", "SdCardErrorDescription", "StoryUnsupported", "UnlockToUse", "AppLocked", "OpenInTelegramBrowser",
        "BrowserSettingsCustomTabs", "BrowserSettingsNoCustomTabsInfo", "BrowserSettingsEnableInfo",
        "BrowserSettingsCookiesInfo", "BrowserExternalRestricted", "BotLocationPermissionRequestDeniedApp",
        "GiftOnchainErrorUnsupported", "Gift2ExportTONUpdateRequiredText", "AgeVerificationNeedCameraPermission",
        "WearAuthTitle", "UnsupportedBlockMessage", "UnsupportedMessageMessage", "RoundVideoCompositionInfo",
        "WalletAuthorizeTransactionPasscode",
    };

    /** In these only the emphasised name is the app; the rest of the text is about Telegram's servers. */
    private static final String[] EMPHASISED_KEYS = {"ContactsPermissionAlert", "EmojiSuggestionsInfo"};

    private MaktubBranding() {}

    public static void apply(HashMap<String, String> strings) {
        if (strings == null || strings.isEmpty()) {
            return;
        }
        org.telegram.ui.maktub.profile.UzbekWording.apply(strings);
        if (strings.containsKey("AppName")) {
            strings.put("AppName", APP_NAME);
        }
        if (strings.containsKey("AppNameBeta")) {
            strings.put("AppNameBeta", APP_NAME + " Beta");
        }
        for (String key : APP_KEYS) {
            replace(strings, key, "", "");
        }
        for (String key : EMPHASISED_KEYS) {
            replace(strings, key, "**", "**");
        }
    }

    private static void replace(HashMap<String, String> strings, String key, String prefix, String suffix) {
        String value = strings.get(key);
        if (value == null) {
            return;
        }
        for (String name : TELEGRAM_NAMES) {
            value = value.replace(prefix + name + suffix, prefix + APP_NAME_SHORT + suffix);
        }
        strings.put(key, value);
    }
}
