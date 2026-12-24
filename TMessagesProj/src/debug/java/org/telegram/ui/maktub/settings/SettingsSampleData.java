package org.telegram.ui.maktub.settings;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;
import org.telegram.tgnet.tl.TL_account;

/** Debug builds only: made-up answers for the settings screens. The names are those of the design boards. */
class SettingsSampleData {

    static final long SELF = 7000001L;
    static final long FIRST = 7100000L;
    static final String[] NAMES = {"Aziz Karimov", "Malika Yusupova", "Bobur Tursunov", "Kamola Rahimova", "Sardor Qodirov", "Nilufar Xo'jayeva", "Rustam Sodiqov", "Zarina Mirzayeva", "Temur Xolmatov"};
    static boolean password;

    static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    static TLRPC.User user(int index) {
        final TLRPC.TL_user user = new TLRPC.TL_user();
        user.id = FIRST + index;
        final String[] name = NAMES[index].split(" ");
        user.first_name = name[0];
        user.last_name = name[1];
        user.access_hash = 1;
        user.contact = index < 6;
        user.phone = "99890123450" + index;
        user.photo = new TLRPC.TL_userProfilePhotoEmpty();
        user.status = index % 3 == 2 ? new TLRPC.TL_userStatusOnline() : new TLRPC.TL_userStatusRecently();
        user.status.expires = index % 3 == 2 ? Integer.MAX_VALUE : -100;
        return user;
    }

    private static final String[] ARCHIVED = {"Qish kunlari", "Mushuklar", "Ofis"};
    private static final String[] INSTALLED = {"Kulgili sutkalar", "Paxta", "Choyxona"};
    private static final String[][] REACTIONS = {{"\uD83D\uDC4D", "Thumbs Up"}, {"\u2764", "Red Heart"}, {"\uD83D\uDD25", "Fire"}, {"\uD83D\uDE02", "Laugh"}, {"\uD83D\uDC4F", "Clap"}};

    private static TLRPC.StickerSet stickerSet(int id, String title, int count) {
        final TLRPC.TL_stickerSet set = new TLRPC.TL_stickerSet();
        set.id = FIRST + id;
        set.title = title;
        set.short_name = "sample" + id;
        set.count = count;
        return set;
    }

    /** Lists that the app loads from its database, which is empty without an account. No pictures in them. */
    static void fillStickers(org.telegram.messenger.MediaDataController controller) {
        final java.util.ArrayList<TLRPC.TL_messages_stickerSet> sets = controller.getStickerSets(0);
        if (sets.isEmpty()) {
            for (int i = 0; i < INSTALLED.length; i++) {
                final TLRPC.TL_messages_stickerSet set = new TLRPC.TL_messages_stickerSet();
                set.set = stickerSet(i, INSTALLED[i], 20 + i);
                sets.add(set);
            }
        }
        if (controller.getReactionsList().isEmpty()) {
            for (String[] data : REACTIONS) {
                final TLRPC.TL_availableReaction reaction = new TLRPC.TL_availableReaction();
                reaction.reaction = data[0];
                reaction.title = data[1];
                controller.getReactionsList().add(reaction);
            }
        }
    }

    static TLObject answer(TLObject request) {
        if (request instanceof TL_account.getAuthorizations) {
            final TL_account.authorizations result = new TL_account.authorizations();
            result.authorization_ttl_days = 183;
            result.authorizations.add(session(0, "Samsung Galaxy S26", "Android", "Maktub Android", "1.0 (12)", 0));
            final TLRPC.TL_authorization pending = session(1, "Windows 11", "Windows", "Telegram Desktop", "6.3.4", 40000);
            pending.password_pending = true;
            result.authorizations.add(pending);
            result.authorizations.add(session(2, "MacBook Pro", "macOS", "Telegram macOS", "12.2", 3600 * 5));
            result.authorizations.add(session(3, "iPhone 17", "iOS", "Telegram iOS", "12.2", 3600 * 50));
            return result;
        } else if (request instanceof TL_account.getWebAuthorizations) {
            final TL_account.webAuthorizations result = new TL_account.webAuthorizations();
            result.authorizations.add(site(1, "example.uz", "Chrome 143", "macOS", "Toshkent, O'zbekiston"));
            result.authorizations.add(site(2, "forum.example.uz", "Safari 26", "iPhone", "Samarqand, O'zbekiston"));
            final TLRPC.TL_user bot = new TLRPC.TL_user();
            bot.id = FIRST + 90;
            bot.bot = true;
            bot.first_name = "Login bot";
            bot.username = "login_bot";
            bot.photo = new TLRPC.TL_userProfilePhotoEmpty();
            result.users.add(bot);
            return result;
        } else if (request instanceof TL_account.getPassword) {
            final TL_account.TL_password result = new TL_account.TL_password();
            result.has_password = password;
            result.has_recovery = password;
            result.hint = password ? "ish kompyuteri" : null;
            if (password) {
                result.current_algo = algo();
                result.srp_B = new byte[256];
                result.srp_id = 1;
            }
            result.new_algo = algo();
            final TLRPC.TL_securePasswordKdfAlgoPBKDF2HMACSHA512iter100000 secure = new TLRPC.TL_securePasswordKdfAlgoPBKDF2HMACSHA512iter100000();
            secure.salt = new byte[8];
            result.new_secure_algo = secure;
            result.secure_random = new byte[256];
            return result;
        } else if (request instanceof TLRPC.TL_messages_getArchivedStickers) {
            final TLRPC.TL_messages_archivedStickers result = new TLRPC.TL_messages_archivedStickers();
            for (int i = 0; i < 3; i++) {
                final TLRPC.TL_stickerSetNoCovered covered = new TLRPC.TL_stickerSetNoCovered();
                covered.set = stickerSet(10 + i, ARCHIVED[i], 24 + i * 8);
                result.sets.add(covered);
            }
            result.count = result.sets.size();
            return result;
        } else if (request instanceof TL_account.getPasskeys) {
            return new TL_account.Passkeys();
        } else if (request instanceof TL_account.getPrivacy) {
            return privacy(((TL_account.getPrivacy) request).key);
        } else if (request instanceof TL_account.getAccountTTL) {
            final TLRPC.TL_accountDaysTTL result = new TLRPC.TL_accountDaysTTL();
            result.days = 182;
            return result;
        } else if (request instanceof TL_account.getGlobalPrivacySettings) {
            return new TLRPC.TL_globalPrivacySettings();
        } else if (request instanceof TL_account.getContentSettings) {
            final TL_account.contentSettings result = new TL_account.contentSettings();
            result.sensitive_can_change = true;
            return result;
        } else if (request instanceof TLRPC.TL_contacts_getBlocked) {
            final TLRPC.TL_contacts_blocked result = new TLRPC.TL_contacts_blocked();
            for (int i = 6; i < 9; i++) {
                final TLRPC.TL_peerBlocked blocked = new TLRPC.TL_peerBlocked();
                blocked.peer_id = new TLRPC.TL_peerUser();
                blocked.peer_id.user_id = FIRST + i;
                blocked.date = now();
                result.blocked.add(blocked);
                result.users.add(user(i));
            }
            return result;
        } else if (request instanceof TLRPC.TL_messages_getDefaultHistoryTTL) {
            return new TLRPC.TL_defaultHistoryTTL();
        } else if (request instanceof TLRPC.TL_langpack_getLanguages) {
            final Vector<TLRPC.TL_langPackLanguage> result = new Vector<>(TLRPC.TL_langPackLanguage::TLdeserialize);
            final String[][] list = {{"uz", "Uzbek", "O'zbek"}, {"en", "English", "English"}, {"ru", "Russian", "Русский"}, {"tr", "Turkish", "Türkçe"}, {"de", "German", "Deutsch"}, {"ar", "Arabic", "العربية"}};
            for (String[] item : list) {
                final TLRPC.TL_langPackLanguage language = new TLRPC.TL_langPackLanguage();
                language.lang_code = language.plural_code = item[0];
                language.name = item[1];
                language.native_name = item[2];
                language.official = true;
                language.translations_url = "";
                result.objects.add(language);
            }
            return result;
        }
        return null;
    }

    private static TLRPC.PasswordKdfAlgo algo() {
        final TLRPC.TL_passwordKdfAlgoSHA256SHA256PBKDF2HMACSHA512iter100000SHA256ModPow algo = new TLRPC.TL_passwordKdfAlgoSHA256SHA256PBKDF2HMACSHA512iter100000SHA256ModPow();
        algo.salt1 = new byte[8];
        algo.salt2 = new byte[16];
        algo.g = 3;
        algo.p = new byte[256];
        return algo;
    }

    private static TL_account.privacyRules privacy(TLRPC.InputPrivacyKey key) {
        final TL_account.privacyRules result = new TL_account.privacyRules();
        final boolean contacts = key instanceof TLRPC.TL_inputPrivacyKeyPhoneNumber || key instanceof TLRPC.TL_inputPrivacyKeyPhoneCall
            || key instanceof TLRPC.TL_inputPrivacyKeyBirthday || key instanceof TLRPC.TL_inputPrivacyKeyChatInvite;
        if (key instanceof TLRPC.TL_inputPrivacyKeyPhoneCall) {
            final TLRPC.TL_privacyValueAllowUsers allow = new TLRPC.TL_privacyValueAllowUsers();
            allow.users.add(FIRST);
            result.rules.add(allow);
            result.users.add(user(0));
        }
        result.rules.add(contacts ? new TLRPC.TL_privacyValueAllowContacts() : new TLRPC.TL_privacyValueAllowAll());
        return result;
    }

    private static TLRPC.TL_authorization session(int index, String device, String platform, String app, String version, int ago) {
        final TLRPC.TL_authorization session = new TLRPC.TL_authorization();
        session.current = index == 0;
        session.official_app = true;
        session.flags = index == 0 ? 1 : 0;
        session.hash = index;
        session.device_model = device;
        session.platform = platform;
        session.system_version = "";
        session.api_id = index == 0 ? 1 : 2040;
        session.app_name = app;
        session.app_version = version;
        session.date_created = session.date_active = now() - ago;
        session.ip = "192.0.2." + (10 + index);
        session.country = "O'zbekiston";
        session.region = "Toshkent";
        return session;
    }

    private static TLRPC.TL_webAuthorization site(int index, String domain, String browser, String platform, String region) {
        final TLRPC.TL_webAuthorization site = new TLRPC.TL_webAuthorization();
        site.hash = index;
        site.bot_id = FIRST + 90;
        site.domain = domain;
        site.browser = browser;
        site.platform = platform;
        site.region = region;
        site.ip = "192.0.2." + (20 + index);
        site.date_created = site.date_active = now() - index * 200000;
        return site;
    }
}
