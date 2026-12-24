package org.telegram.ui.maktub.profile;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;
import org.telegram.tgnet.tl.TL_account;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;

/** Debug builds only: the made-up people, group, media, links and log of the profile and group screens. */
final class SampleData {

    static final long SELF = 7000001L;
    static final long AZIZ = SELF + 2, MALIKA = SELF + 3, KAMOLA = SELF + 6, BOBUR = SELF + 7, SARDOR = SELF + 9;
    static final long DILNOZA = SELF + 21, OTABEK = SELF + 22, RUSTAM = SELF + 23, JASUR = SELF + 24, NILUFAR = SELF + 25, ANVAR = SELF + 26;
    static final long GROUP = 8000001L, CHANNEL = 8000004L, GROUP2 = 8000005L, GROUP3 = 8000011L;

    private static final String[] PICTURES = {"kol_keng", "registon", "qahva", "fold", "tog", "qor"};
    private static final int NOW = (int) (System.currentTimeMillis() / 1000);
    private static final int DAY = 86400;

    static int account;

    private SampleData() {
    }

    // MARK: people and chats

    /** the people of the "new group" and "add members" lists */
    private static void seedContacts(int account) {
        final ContactsController contacts = ContactsController.getInstance(account);
        if (!contacts.contacts.isEmpty()) {
            return;
        }
        for (long id : new long[] {ANVAR, AZIZ, BOBUR, DILNOZA, KAMOLA, MALIKA, OTABEK, SARDOR}) {
            final TLRPC.TL_contact contact = new TLRPC.TL_contact();
            contact.user_id = id;
            contacts.contacts.add(contact);
        }
    }

    static void seed(int account) {
        seedContacts(account);
        SampleData.account = account;
        final MessagesController controller = MessagesController.getInstance(account);
        final TLRPC.User self = controller.getUser(SELF);
        self.first_name = "Madina";
        self.last_name = "Aliyeva";
        self.username = "madina";
        self.phone = "998901234567";
        self.flags |= 2 | 4 | 8 | 16;
        self.status = online();
        details(controller, AZIZ, "Aziz", "Karimov", "aziz_k", "998934567845", online());
        details(controller, MALIKA, "Malika", "Yusupova", "malika_y", "998901112233", online());
        details(controller, KAMOLA, "Kamola", "Rahimova", null, "998901112234", seen(12 * 60));
        details(controller, BOBUR, "Bobur", "Tursunov", null, "998901112235", seen(DAY));
        details(controller, SARDOR, "Sardor", "Qodirov", null, "998901112236", new TLRPC.TL_userStatusRecently());
        details(controller, DILNOZA, "Dilnoza", "Saidova", null, null, online());
        details(controller, OTABEK, "Otabek", "To'xtayev", null, null, seen(3 * 3600));
        details(controller, RUSTAM, "Rustam", "Sodiqov", null, null, seen(5 * DAY));
        details(controller, JASUR, "Jasur", "Ergashev", null, null, new TLRPC.TL_userStatusRecently());
        details(controller, NILUFAR, "Nilufar", "Xo'jayeva", null, null, seen(DAY));
        details(controller, ANVAR, "Anvar", "Sobirov", null, "998901112237", seen(5 * 3600));
        final long[] owned = {GROUP, CHANNEL, GROUP2, GROUP3};
        for (long id : owned) {
            final TLRPC.Chat chat = controller.getChat(id);
            chat.creator = true;
            chat.participants_count = id == GROUP ? 24 : 1200;
            chat.flags |= 1 | 131072;
            chat.default_banned_rights = banned(false);
            chat.flags |= 262144;
            chat.date = NOW - 90 * DAY;
        }
    }

    private static void details(MessagesController controller, long id, String first, String last, String username, String phone, TLRPC.UserStatus status) {
        TLRPC.User user = controller.getUser(id);
        if (user == null) {
            user = new TLRPC.TL_user();
            user.id = id;
            user.access_hash = 1;
            user.flags |= 1;
        }
        user.first_name = first;
        user.last_name = last;
        user.flags |= 2 | 4 | 64;
        if (username != null) {
            user.username = username;
            user.flags |= 8;
        }
        user.contact = phone != null;
        if (phone != null) {
            user.phone = phone;
            user.flags |= 16;
        }
        user.status = status;
        controller.putUser(user, false);
    }

    private static TLRPC.UserStatus online() {
        final TLRPC.TL_userStatusOnline status = new TLRPC.TL_userStatusOnline();
        status.expires = Integer.MAX_VALUE;
        return status;
    }

    private static TLRPC.UserStatus seen(int ago) {
        final TLRPC.TL_userStatusOffline status = new TLRPC.TL_userStatusOffline();
        status.expires = NOW - ago;
        return status;
    }

    static ArrayList<TLRPC.User> users(long... ids) {
        final ArrayList<TLRPC.User> users = new ArrayList<>();
        for (long id : ids) {
            users.add(MessagesController.getInstance(account).getUser(id));
        }
        return users;
    }

    private static ArrayList<TLRPC.User> everybody() {
        return users(SELF, AZIZ, MALIKA, KAMOLA, BOBUR, SARDOR, DILNOZA, OTABEK, RUSTAM, JASUR, NILUFAR, ANVAR);
    }

    static TLRPC.TL_chatBannedRights banned(boolean some) {
        final TLRPC.TL_chatBannedRights rights = new TLRPC.TL_chatBannedRights();
        rights.send_polls = true;
        rights.change_info = true;
        if (some) {
            rights.send_media = rights.send_photos = rights.send_videos = rights.embed_links = true;
            rights.until_date = NOW + DAY;
        }
        return rights;
    }

    static TLRPC.TL_chatAdminRights admin(boolean more) {
        final TLRPC.TL_chatAdminRights rights = new TLRPC.TL_chatAdminRights();
        rights.change_info = rights.invite_users = rights.pin_messages = rights.manage_call = true;
        rights.delete_messages = rights.ban_users = more;
        return rights;
    }

    // MARK: answers

    static TLObject answer(TLObject request) {
        if (request instanceof TLRPC.TL_users_getFullUser) {
            final TLRPC.InputUser input = ((TLRPC.TL_users_getFullUser) request).id;
            return fullUser(input instanceof TLRPC.TL_inputUserSelf ? SELF : input.user_id);
        } else if (request instanceof TLRPC.TL_channels_getFullChannel) {
            return fullChat(((TLRPC.TL_channels_getFullChannel) request).channel.channel_id);
        } else if (request instanceof TLRPC.TL_channels_getParticipants) {
            return participants((TLRPC.TL_channels_getParticipants) request);
        } else if (request instanceof TLRPC.TL_messages_getSearchCounters) {
            return counters((TLRPC.TL_messages_getSearchCounters) request);
        } else if (request instanceof TLRPC.TL_messages_search) {
            return search((TLRPC.TL_messages_search) request);
        } else if (request instanceof TLRPC.TL_messages_getSearchResultsCalendar) {
            return calendar();
        } else if (request instanceof TLRPC.TL_messages_getExportedChatInvites) {
            return invites(((TLRPC.TL_messages_getExportedChatInvites) request).revoked);
        } else if (request instanceof TLRPC.TL_messages_getAdminsWithInvites) {
            final TLRPC.TL_messages_chatAdminsWithInvites result = new TLRPC.TL_messages_chatAdminsWithInvites();
            final TLRPC.TL_chatAdminWithInvites admin = new TLRPC.TL_chatAdminWithInvites();
            admin.admin_id = MALIKA;
            admin.invites_count = 2;
            result.admins.add(admin);
            result.users = users(MALIKA);
            return result;
        } else if (request instanceof TLRPC.TL_messages_getChatInviteImporters) {
            return importers((TLRPC.TL_messages_getChatInviteImporters) request);
        } else if (request instanceof TLRPC.TL_channels_getAdminLog) {
            return log((TLRPC.TL_channels_getAdminLog) request);
        } else if (request instanceof TLRPC.TL_channels_getGroupsForDiscussion) {
            final TLRPC.TL_messages_chats result = new TLRPC.TL_messages_chats();
            for (long id : new long[]{GROUP, GROUP2, GROUP3}) {
                result.chats.add(MessagesController.getInstance(account).getChat(id));
            }
            return result;
        } else if (request instanceof TLRPC.TL_messages_getCommonChats) {
            final TLRPC.TL_messages_chats result = new TLRPC.TL_messages_chats();
            result.chats.add(MessagesController.getInstance(account).getChat(GROUP));
            result.chats.add(MessagesController.getInstance(account).getChat(GROUP2));
            return result;
        } else if (request instanceof TL_account.checkUsername || request instanceof TLRPC.TL_channels_checkUsername) {
            return new TLRPC.TL_boolTrue();
        }
        return null;
    }

    private static TLObject fullUser(long id) {
        final TLRPC.TL_userFull full = new TLRPC.TL_userFull();
        full.id = id;
        full.user = MessagesController.getInstance(account).getUser(id);
        full.settings = new TLRPC.TL_peerSettings();
        full.notify_settings = new TLRPC.TL_peerNotifySettings();
        full.phone_calls_available = full.video_calls_available = id != SELF;
        full.common_chats_count = id == SELF ? 0 : 2;
        full.flags = 2;
        full.about = id == SELF ? "Dizayner, Toshkent" : "Dizayner. Toshkent. Yangi g'oyalarga ochiqman.";
        if (id != SELF) {
            full.birthday = new TL_account.TL_birthday();
            full.birthday.day = 14;
            full.birthday.month = 3;
            full.flags2 |= 32;
        }
        final TLRPC.TL_users_userFull result = new TLRPC.TL_users_userFull();
        result.full_user = full;
        result.users.add(full.user);
        return result;
    }

    static TLRPC.TL_channelFull channelFull(long id) {
        final TLRPC.TL_channelFull full = new TLRPC.TL_channelFull();
        full.id = id;
        full.about = id == GROUP ? "Mahsulot dizayni, UI tadqiqotlari va maket muhokamasi" : "Shahar yangiliklari har kuni";
        full.participants_count = id == GROUP ? 24 : 1200;
        full.online_count = 8;
        full.admins_count = 2;
        full.kicked_count = 1;
        full.banned_count = 1;
        full.invitesCount = 3;
        full.requests_pending = 3;
        full.recent_requesters.add(DILNOZA);
        full.recent_requesters.add(OTABEK);
        full.recent_requesters.add(RUSTAM);
        full.can_view_participants = full.can_set_username = full.can_delete_channel = true;
        full.flags = 1 | 2 | 4 | 8192 | 268435456 | 8388608;
        full.exported_invite = invite("https://t.me/+Qw8xTz2LmN4", null, 12);
        full.exported_invite.permanent = true;
        full.chat_photo = new TLRPC.TL_photoEmpty();
        full.notify_settings = new TLRPC.TL_peerNotifySettings();
        if (id == GROUP) {
            full.linked_chat_id = CHANNEL;
            full.flags |= 16384;
            full.slowmode_seconds = 30;
            full.flags |= 131072;
        }
        full.available_reactions = new TLRPC.TL_chatReactionsSome();
        for (String emoji : new String[]{"\uD83D\uDC4D", "\uD83D\uDC4E", "\u2764", "\uD83C\uDF89"}) {
            final TLRPC.TL_reactionEmoji reaction = new TLRPC.TL_reactionEmoji();
            reaction.emoticon = emoji;
            ((TLRPC.TL_chatReactionsSome) full.available_reactions).reactions.add(reaction);
        }
        full.flags |= 1073741824;
        return full;
    }

    private static TLObject fullChat(long id) {
        final TLRPC.TL_messages_chatFull result = new TLRPC.TL_messages_chatFull();
        result.full_chat = channelFull(id);
        result.chats.add(MessagesController.getInstance(account).getChat(id));
        result.users = everybody();
        return result;
    }

    // MARK: members

    private static TLRPC.ChannelParticipant member(long id) {
        final TLRPC.ChannelParticipant member;
        if (id == SELF) {
            member = new TLRPC.TL_channelParticipantCreator();
            member.admin_rights = admin(true);
        } else if (id == MALIKA) {
            member = new TLRPC.TL_channelParticipantAdmin();
            member.admin_rights = admin(true);
            member.promoted_by = SELF;
            member.can_edit = true;
        } else {
            member = new TLRPC.TL_channelParticipant();
        }
        member.user_id = id;
        member.peer = peer(id);
        member.date = NOW - 20 * DAY;
        return member;
    }

    private static TLRPC.ChannelParticipant restricted(long id, boolean kicked) {
        final TLRPC.TL_channelParticipantBanned member = new TLRPC.TL_channelParticipantBanned();
        member.user_id = id;
        member.peer = peer(id);
        member.kicked_by = MALIKA;
        member.date = NOW - DAY;
        member.banned_rights = banned(true);
        member.banned_rights.view_messages = kicked;
        return member;
    }

    private static TLObject participants(TLRPC.TL_channels_getParticipants request) {
        final TLRPC.TL_channels_channelParticipants result = new TLRPC.TL_channels_channelParticipants();
        result.users = everybody();
        if (request.offset == 0) {
            if (request.filter instanceof TLRPC.TL_channelParticipantsAdmins) {
                result.participants.add(member(SELF));
                result.participants.add(member(MALIKA));
            } else if (request.filter instanceof TLRPC.TL_channelParticipantsKicked) {
                result.participants.add(restricted(RUSTAM, true));
            } else if (request.filter instanceof TLRPC.TL_channelParticipantsBanned) {
                result.participants.add(restricted(JASUR, false));
            } else if (request.filter instanceof TLRPC.TL_channelParticipantsContacts) {
                for (long id : new long[]{MALIKA, AZIZ, KAMOLA, BOBUR, SARDOR}) {
                    result.participants.add(member(id));
                }
            } else if (!(request.filter instanceof TLRPC.TL_channelParticipantsBots)) {
                for (long id : new long[]{SELF, MALIKA, AZIZ, KAMOLA, BOBUR, SARDOR, JASUR, NILUFAR}) {
                    result.participants.add(member(id));
                }
            }
        }
        result.count = result.participants.size();
        return result;
    }

    private static TLRPC.Peer peer(long id) {
        final TLRPC.TL_peerUser peer = new TLRPC.TL_peerUser();
        peer.user_id = id;
        return peer;
    }

    // MARK: invite links

    static TLRPC.TL_chatInviteExported invite(String link, String title, int usage) {
        final TLRPC.TL_chatInviteExported invite = new TLRPC.TL_chatInviteExported();
        invite.link = link;
        invite.admin_id = SELF;
        invite.date = NOW - DAY;
        invite.usage = usage;
        if (usage > 0) {
            invite.flags |= 8;
        }
        if (title != null) {
            invite.title = title;
            invite.flags |= 256;
        }
        return invite;
    }

    static TLRPC.TL_chatInviteExported requestInvite() {
        final TLRPC.TL_chatInviteExported invite = invite("https://t.me/+Hk2vRt9PqS7", null, 2);
        invite.requested = 1;
        invite.request_needed = true;
        invite.expire_date = NOW + 7200;
        invite.flags |= 2 | 128;
        return invite;
    }

    private static TLObject invites(boolean revoked) {
        final TLRPC.TL_messages_exportedChatInvites result = new TLRPC.TL_messages_exportedChatInvites();
        if (revoked) {
            result.invites.add(invite("https://t.me/+Sn3vWq8LkT1", "Sinov havolasi", 1));
            result.invites.add(invite("https://t.me/+Zx4nBw1Lk", null, 0));
            for (TLRPC.ExportedChatInvite invite : result.invites) {
                ((TLRPC.TL_chatInviteExported) invite).revoked = true;
            }
        } else {
            final TLRPC.TL_chatInviteExported main = invite("https://t.me/+Qw8xTz2LmN4", null, 12);
            main.permanent = true;
            result.invites.add(main);
            final TLRPC.TL_chatInviteExported staff = invite("https://t.me/+Ab1cDe2FgH3", "Yangi xodimlar", 5);
            staff.expire_date = NOW + 3 * DAY + 60;
            staff.flags |= 2;
            result.invites.add(staff);
            final TLRPC.TL_chatInviteExported partners = invite("https://t.me/+Ij4kLm5NoP6", "Hamkorlar uchun", 0);
            partners.usage_limit = 10;
            partners.flags |= 4;
            result.invites.add(partners);
            result.invites.add(requestInvite());
        }
        result.users = everybody();
        result.count = result.invites.size();
        return result;
    }

    private static TLObject importers(TLRPC.TL_messages_getChatInviteImporters request) {
        final TLRPC.TL_messages_chatInviteImporters result = new TLRPC.TL_messages_chatInviteImporters();
        final long[] ids = request.requested ? request.link != null ? new long[]{DILNOZA} : new long[]{DILNOZA, OTABEK, RUSTAM} : new long[]{KAMOLA, BOBUR};
        for (int i = 0; i < ids.length; i++) {
            final TLRPC.TL_chatInviteImporter importer = new TLRPC.TL_chatInviteImporter();
            importer.requested = request.requested;
            importer.user_id = ids[i];
            importer.date = NOW - 3600 - i * DAY;
            result.importers.add(importer);
        }
        result.count = ids.length;
        result.users = users(ids);
        return result;
    }

    // MARK: the log

    private static TLObject log(TLRPC.TL_channels_getAdminLog request) {
        final TLRPC.TL_channels_adminLogResults result = new TLRPC.TL_channels_adminLogResults();
        result.users = everybody();
        result.chats.add(MessagesController.getInstance(account).getChat(GROUP));
        if (request.max_id != 0) {
            return result;
        }
        final TLRPC.TL_channelAdminLogEventActionParticipantInvite added = new TLRPC.TL_channelAdminLogEventActionParticipantInvite();
        added.participant = member(SARDOR);
        event(result, MALIKA, 1, added);
        final TLRPC.TL_channelAdminLogEventActionParticipantJoinByInvite joined = new TLRPC.TL_channelAdminLogEventActionParticipantJoinByInvite();
        joined.invite = invite("https://t.me/+Qw8xTz2LmN4", null, 12);
        event(result, BOBUR, 2, joined);
        final TLRPC.TL_channelAdminLogEventActionParticipantToggleAdmin promoted = new TLRPC.TL_channelAdminLogEventActionParticipantToggleAdmin();
        promoted.prev_participant = member(MALIKA);
        promoted.prev_participant.admin_rights = admin(false);
        promoted.new_participant = member(MALIKA);
        event(result, SELF, 3, promoted);
        final TLRPC.TL_channelAdminLogEventActionChangeTitle renamed = new TLRPC.TL_channelAdminLogEventActionChangeTitle();
        renamed.prev_value = "Dizayn";
        renamed.new_value = "Dizayn jamoasi";
        event(result, SELF, 20, renamed);
        final TLRPC.TL_channelAdminLogEventActionDeleteMessage deleted = new TLRPC.TL_channelAdminLogEventActionDeleteMessage();
        deleted.message = text(501, JASUR, "Yangi maketlar tayyor, havolani tashlayman");
        event(result, MALIKA, 21, deleted);
        final TLRPC.TL_channelAdminLogEventActionParticipantToggleBan limited = new TLRPC.TL_channelAdminLogEventActionParticipantToggleBan();
        limited.prev_participant = member(JASUR);
        limited.new_participant = restricted(JASUR, false);
        event(result, MALIKA, 22, limited);
        final TLRPC.TL_channelAdminLogEventActionEditMessage edited = new TLRPC.TL_channelAdminLogEventActionEditMessage();
        edited.prev_message = text(502, SARDOR, "Uchrashuv soat 14:00 da");
        edited.new_message = text(502, SARDOR, "Uchrashuv soat 15:00 da, 3-xona");
        event(result, SARDOR, 23, edited);
        event(result, ANVAR, 24, new TLRPC.TL_channelAdminLogEventActionParticipantLeave());
        java.util.Collections.reverse(result.events);
        return result;
    }

    private static void event(TLRPC.TL_channels_adminLogResults result, long user, int order, TLRPC.ChannelAdminLogEventAction action) {
        final TLRPC.TL_channelAdminLogEvent event = new TLRPC.TL_channelAdminLogEvent();
        event.id = 900 + order;
        event.date = order < 10 ? NOW - DAY + order * 60 : NOW - 3000 + order * 60;
        event.user_id = user;
        event.action = action;
        result.events.add(event);
    }

    private static TLRPC.TL_message text(int id, long from, String text) {
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = id;
        message.from_id = peer(from);
        message.flags |= 256;
        final TLRPC.TL_peerChannel peer = new TLRPC.TL_peerChannel();
        peer.channel_id = GROUP;
        message.peer_id = peer;
        message.dialog_id = -GROUP;
        message.date = NOW - 2000;
        message.message = text;
        message.media = new TLRPC.TL_messageMediaEmpty();
        return message;
    }

    // MARK: media

    private static TLObject counters(TLRPC.TL_messages_getSearchCounters request) {
        final Vector<TLRPC.TL_messages_searchCounter> result = new Vector<>(TLRPC.TL_messages_searchCounter::TLdeserialize);
        for (TLRPC.MessagesFilter filter : request.filters) {
            final TLRPC.TL_messages_searchCounter counter = new TLRPC.TL_messages_searchCounter();
            counter.filter = filter;
            counter.count = amount(filter);
            result.objects.add(counter);
        }
        return result;
    }

    private static int amount(TLRPC.MessagesFilter filter) {
        if (filter instanceof TLRPC.TL_inputMessagesFilterPhotoVideo || filter instanceof TLRPC.TL_inputMessagesFilterPhotos) return 24;
        if (filter instanceof TLRPC.TL_inputMessagesFilterDocument) return 3;
        if (filter instanceof TLRPC.TL_inputMessagesFilterUrl) return 3;
        return 0;
    }

    private static TLObject search(TLRPC.TL_messages_search request) {
        final TLRPC.TL_messages_messages result = new TLRPC.TL_messages_messages();
        result.users = everybody();
        final TLRPC.InputPeer input = request.peer;
        final long dialog = input instanceof TLRPC.TL_inputPeerSelf ? SELF : input.user_id != 0 ? input.user_id : -input.channel_id;
        final int count = amount(request.filter);
        for (int i = 0; i < count && request.min_id == 0 && request.add_offset >= 0; i++) {
            final int id = 700 - i;
            if (request.offset_id != 0 && id >= request.offset_id) {
                continue;
            }
            final TLRPC.TL_message message = text(id, dialog > 0 ? dialog : AZIZ, "");
            message.dialog_id = dialog;
            if (dialog > 0) {
                message.peer_id = peer(dialog);
            }
            message.date = NOW - i * 4 * DAY;
            if (request.filter instanceof TLRPC.TL_inputMessagesFilterDocument) {
                message.media = file(i);
            } else if (request.filter instanceof TLRPC.TL_inputMessagesFilterUrl) {
                message.message = new String[]{"https://example.com/dizayn Dizayn qo'llanmasi", "https://example.com/shrift", "https://example.com/rang Ranglar"}[i];
                final TLRPC.TL_messageEntityUrl entity = new TLRPC.TL_messageEntityUrl();
                entity.length = message.message.indexOf(' ') > 0 ? message.message.indexOf(' ') : message.message.length();
                message.entities.add(entity);
                message.flags |= 128;
            } else {
                message.media = picture(i % PICTURES.length);
            }
            message.flags |= 512;
            result.messages.add(message);
        }
        result.count = count;
        return result;
    }

    private static TLRPC.MessageMedia file(int i) {
        final TLRPC.TL_document document = new TLRPC.TL_document();
        document.id = 600 + i;
        document.dc_id = 2;
        document.file_reference = new byte[0];
        document.date = NOW;
        document.mime_type = new String[]{"application/pdf", "application/zip", "text/plain"}[i];
        document.size = new long[]{2_400_000L, 18_700_000L, 14_000L}[i];
        final TLRPC.TL_documentAttributeFilename name = new TLRPC.TL_documentAttributeFilename();
        name.file_name = new String[]{"Taqdimot.pdf", "Maketlar.zip", "Eslatma.txt"}[i];
        document.attributes.add(name);
        final TLRPC.TL_messageMediaDocument media = new TLRPC.TL_messageMediaDocument();
        media.document = document;
        media.flags |= 1;
        return media;
    }

    private static TLRPC.MessageMedia picture(int index) {
        final TLRPC.TL_photo photo = new TLRPC.TL_photo();
        photo.id = 5000 + index;
        photo.dc_id = 2;
        photo.file_reference = new byte[0];
        photo.date = NOW;
        for (int i = 0; i < 2; i++) {
            final TLRPC.TL_photoSize size = new TLRPC.TL_photoSize();
            size.type = i == 0 ? "m" : "x";
            size.w = size.h = i == 0 ? 320 : 800;
            final TLRPC.TL_fileLocationToBeDeprecated location = new TLRPC.TL_fileLocationToBeDeprecated();
            // the same place the app works out when it reads the photo back from its database
            location.volume_id = -photo.id;
            location.local_id = size.type.charAt(0);
            size.location = location;
            size.size = 1000;
            photo.sizes.add(size);
            store(size, PICTURES[index]);
        }
        final TLRPC.TL_messageMediaPhoto media = new TLRPC.TL_messageMediaPhoto();
        media.photo = photo;
        media.flags |= 1;
        return media;
    }

    private static void store(TLRPC.PhotoSize size, String name) {
        for (boolean cache : new boolean[]{true, false}) {
            final File file = FileLoader.getInstance(account).getPathToAttach(size, cache);
            if (file.exists() && file.length() > 0) {
                continue;
            }
            try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("maktub_feed_sample/" + name + ".webp"); FileOutputStream out = new FileOutputStream(file)) {
                AndroidUtilities.copyFile(in, out);
            } catch (Exception e) {
                org.telegram.messenger.FileLog.e(e);
            }
        }
    }

    private static TLObject calendar() {
        final TLRPC.TL_messages_searchResultsCalendar result = new TLRPC.TL_messages_searchResultsCalendar();
        final Calendar day = Calendar.getInstance();
        day.set(Calendar.HOUR_OF_DAY, 12);
        result.count = 24;
        for (int i = 0; i < 24; i++) {
            final TLRPC.TL_message message = text(700 - i, AZIZ, "");
            message.dialog_id = AZIZ;
            message.peer_id = peer(AZIZ);
            message.date = (int) (day.getTimeInMillis() / 1000) - i * 4 * DAY;
            message.media = picture(i % PICTURES.length);
            message.flags |= 512;
            result.messages.add(message);
            final TLRPC.TL_searchResultsCalendarPeriod period = new TLRPC.TL_searchResultsCalendarPeriod();
            period.date = message.date;
            period.min_msg_id = period.max_msg_id = message.id;
            period.count = 1;
            result.periods.add(period);
            result.min_date = message.date;
            result.min_msg_id = message.id;
        }
        return result;
    }
}
