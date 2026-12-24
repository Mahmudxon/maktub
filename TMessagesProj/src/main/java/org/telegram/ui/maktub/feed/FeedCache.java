package org.telegram.ui.maktub.feed;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * The Feed's memory between launches, one private file per account: the last pages, the page the user was on, what they
 * have seen and what they have hidden, and which contacts have a channel. The file belongs to one user id and dies with the login.
 */
public final class FeedCache {

    private static final int VERSION = 6;
    /** The same but for what is known of contacts. */
    private static final int VERSION_WITHOUT_CONTACTS = 5;
    /** Its posts were kept in another way, the lists before them in the same. */
    private static final int VERSION_WITH_SAME_LISTS = 4;
    private static final int MAX_KEYS = 2000;

    static final class Post {
        final ArrayList<TLRPC.Message> messages = new ArrayList<>();
        boolean recommended;
        String similarTo;
        /** The contact whose profile the channel is on, or 0, and their name for as long as contacts are not loaded. */
        long contact;
        String contactName;
        /** Stood in the last plan, in this order; the others are material for the next one. */
        boolean planned;
    }

    static final class Data {
        final ArrayList<Post> posts = new ArrayList<>();
        final ArrayList<TLRPC.Chat> chats = new ArrayList<>();
        final LinkedHashSet<String> seen = new LinkedHashSet<>();
        final LinkedHashSet<String> hidden = new LinkedHashSet<>();
        final LinkedHashSet<String> saved = new LinkedHashSet<>();
        FeedContacts contacts = new FeedContacts();
        /** The page the app was left on; empty when the Feed had been left for another tab before. */
        String position = "";
        long time;

        /** For the background thread; the messages and chats themselves are shared. */
        Data copy() {
            final Data copy = new Data();
            copy.posts.addAll(posts);
            copy.chats.addAll(chats);
            copy.seen.addAll(seen);
            copy.hidden.addAll(hidden);
            copy.saved.addAll(saved);
            copy.contacts = contacts.copy();
            copy.position = position;
            copy.time = time;
            return copy;
        }
    }

    private static File file(int account) {
        return new File(ApplicationLoader.getFilesDirFixed(), "maktub_feed_" + account + ".bin");
    }

    private static File temp(int account) {
        return new File(file(account).getPath() + ".tmp");
    }

    static void load(int account, Utilities.Callback<Data> done) {
        final long userId = UserConfig.getInstance(account).getClientUserId();
        Utilities.globalQueue.postRunnable(() -> {
            final Data data = read(account, userId);
            org.telegram.messenger.AndroidUtilities.runOnUIThread(() -> done.run(data));
        });
    }

    private static Data read(int account, long userId) {
        final File file = file(account);
        if (!file.exists()) return new Data();
        final byte[] bytes = new byte[(int) file.length()];
        try (FileInputStream in = new FileInputStream(file)) {
            int read = 0;
            while (read < bytes.length) {
                final int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
        } catch (Exception e) {
            FileLog.e(e);
            return new Data();
        }
        final SerializedData stream = new SerializedData(bytes);
        final Data data = new Data();
        boolean listsRead = false;
        try {
            final int version = stream.readInt32(true);
            if (version != VERSION && version != VERSION_WITHOUT_CONTACTS && version != VERSION_WITH_SAME_LISTS || stream.readInt64(true) != userId) {
                file.delete();
                return new Data();
            }
            data.time = stream.readInt64(true);
            data.position = stream.readString(true);
            readStrings(stream, data.seen);
            readStrings(stream, data.hidden);
            readStrings(stream, data.saved);
            listsRead = true;
            if (version == VERSION_WITH_SAME_LISTS) return data;
            if (version == VERSION) data.contacts = readContacts(stream.readByteArray(true));
            for (int i = 0, n = stream.readInt32(true); i < n; i++) {
                final TLRPC.Chat chat = readChat(stream.readByteArray(true));
                if (chat != null) data.chats.add(chat);
            }
            for (int i = 0, n = stream.readInt32(true); i < n; i++) {
                final Post post = readPost(stream.readByteArray(true), version);
                if (post != null) data.posts.add(post);
            }
            return data;
        } catch (Throwable e) {
            FileLog.e(e);
            file.delete();
            // What was seen and hidden must outlive a broken post.
            return listsRead ? data : new Data();
        } finally {
            stream.cleanup();
        }
    }

    /** Null when the record does not read back to its very end: one such post must not take the others with it. */
    private static Post readPost(byte[] bytes, int version) {
        final SerializedData stream = new SerializedData(bytes);
        try {
            final Post post = new Post();
            post.recommended = stream.readBool(true);
            post.similarTo = stream.readString(true);
            post.planned = stream.readBool(true);
            if (version != VERSION_WITHOUT_CONTACTS) {
                post.contact = stream.readInt64(true);
                post.contactName = stream.readString(true);
            }
            for (int i = 0, n = stream.readInt32(true); i < n; i++) {
                final TLRPC.Message message = TLRPC.Message.TLdeserialize(stream, stream.readInt32(true), true);
                if (message == null) return null;
                message.dialog_id = -message.peer_id.channel_id;
                post.messages.add(message);
            }
            return post.messages.isEmpty() || stream.remaining() != 0 ? null : post;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            stream.cleanup();
        }
    }

    /** A record of its own too: when it does not read back, contacts are asked about anew, and nothing else is lost. */
    static FeedContacts readContacts(byte[] bytes) {
        final SerializedData stream = new SerializedData(bytes);
        try {
            final FeedContacts contacts = new FeedContacts();
            contacts.dayStart = stream.readInt32(true);
            contacts.askedToday = stream.readInt32(true);
            contacts.notBefore = stream.readInt32(true);
            for (int i = 0, n = stream.readInt32(true); i < n; i++) {
                final long id = stream.readInt64(true), channel = stream.readInt64(true);
                contacts.known.put(id, new FeedContacts.Known(channel, stream.readInt32(true)));
            }
            return contacts;
        } catch (Throwable e) {
            FileLog.e(e);
            return new FeedContacts();
        } finally {
            stream.cleanup();
        }
    }

    static byte[] bytes(FeedContacts contacts) {
        final SerializedData stream = new SerializedData();
        try {
            stream.writeInt32(contacts.dayStart);
            stream.writeInt32(contacts.askedToday);
            stream.writeInt32(contacts.notBefore);
            stream.writeInt32(contacts.known.size());
            for (Map.Entry<Long, FeedContacts.Known> entry : contacts.known.entrySet()) {
                stream.writeInt64(entry.getKey());
                stream.writeInt64(entry.getValue().channel);
                stream.writeInt32(entry.getValue().time);
            }
            return stream.toByteArray();
        } finally {
            stream.cleanup();
        }
    }

    private static TLRPC.Chat readChat(byte[] bytes) {
        final SerializedData stream = new SerializedData(bytes);
        try {
            final TLRPC.Chat chat = TLRPC.Chat.TLdeserialize(stream, stream.readInt32(true), true);
            return stream.remaining() != 0 ? null : chat;
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            stream.cleanup();
        }
    }

    /** Copies the lists here and writes them on the background queue, which keeps the saves in order. */
    static void save(int account, Data data) {
        final long userId = UserConfig.getInstance(account).getClientUserId();
        if (userId == 0) return;
        final Data copy = data.copy();
        Utilities.globalQueue.postRunnable(() -> write(account, userId, copy));
    }

    private static void write(int account, long userId, Data data) {
        final SerializedData stream = new SerializedData();
        try {
            stream.writeInt32(VERSION);
            stream.writeInt64(userId);
            stream.writeInt64(data.time);
            stream.writeString(data.position == null ? "" : data.position);
            writeStrings(stream, data.seen);
            writeStrings(stream, data.hidden);
            writeStrings(stream, data.saved);
            stream.writeByteArray(bytes(data.contacts));
            stream.writeInt32(data.chats.size());
            for (TLRPC.Chat chat : data.chats) {
                final SerializedData one = new SerializedData();
                chat.serializeToStream(one);
                stream.writeByteArray(one.toByteArray());
                one.cleanup();
            }
            final ArrayList<byte[]> posts = new ArrayList<>();
            for (Post post : data.posts) {
                final byte[] bytes = bytes(post);
                if (bytes != null) posts.add(bytes);
            }
            stream.writeInt32(posts.size());
            for (byte[] bytes : posts) stream.writeByteArray(bytes);
        } catch (Throwable e) {
            FileLog.e(e);
            stream.cleanup();
            return;
        }
        final byte[] bytes = stream.toByteArray();
        stream.cleanup();
        final File temp = temp(account);
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(bytes);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        if (!temp.renameTo(file(account))) temp.delete();
    }

    /** Null when the UI thread changed the post in the middle of it: that one is left out, the rest is kept. */
    private static byte[] bytes(Post post) {
        final SerializedData stream = new SerializedData();
        try {
            stream.writeBool(post.recommended);
            stream.writeString(post.similarTo == null ? "" : post.similarTo);
            stream.writeBool(post.planned);
            stream.writeInt64(post.contact);
            stream.writeString(post.contactName == null ? "" : post.contactName);
            stream.writeInt32(post.messages.size());
            for (TLRPC.Message message : post.messages) message.serializeToStream(stream);
            return stream.toByteArray();
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        } finally {
            stream.cleanup();
        }
    }

    /** Called at logout, whether or not the Feed was opened: nothing of the session stays on the device. */
    public static void delete(int account) {
        // After any save that is still waiting in the same queue.
        Utilities.globalQueue.postRunnable(() -> {
            file(account).delete();
            temp(account).delete();
        });
    }

    static void remember(LinkedHashSet<String> set, String key) {
        set.remove(key);
        set.add(key);
        while (set.size() > MAX_KEYS) set.remove(set.iterator().next());
    }

    private static void writeStrings(SerializedData stream, Collection<String> strings) {
        stream.writeInt32(strings.size());
        for (String string : strings) stream.writeString(string);
    }

    private static void readStrings(SerializedData stream, Collection<String> strings) {
        for (int i = 0, n = stream.readInt32(true); i < n; i++) strings.add(stream.readString(true));
    }

    private FeedCache() {}
}
