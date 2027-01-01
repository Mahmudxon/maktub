package org.telegram.ui.maktub.feed;

import android.os.SystemClock;
import android.text.TextUtils;
import androidx.collection.LongSparseArray;
import android.util.SparseArray;
import android.util.SparseIntArray;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_iv;
import org.telegram.tgnet.tl.TL_stories;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.Reactions.ReactionsLayoutInBubble;
import org.telegram.ui.Stories.StoriesController;
import org.telegram.ui.Stories.StoriesUtilities;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * The feed of a logged in user: recent history of the broadcast channels they follow, put in order by
 * {@link FeedPlanner}, with contacts' stories and posts of similar channels in between. It needs nothing from Telegram's own server-side feed, which
 * is not offered to every api id. Channels are never marked as read here.
 */
final class TelegramFeedSource extends FeedSource implements NotificationCenter.NotificationCenterDelegate {

    private static final int HISTORY_LIMIT = 12;
    private static final int PARALLEL = 3;
    private static final int BATCH = 6;
    private static final int MAX_PER_CHANNEL = 80;
    private static final int MAX_AGE = 30 * 24 * 60 * 60;
    /** How long a batch waits for channels that may have something newer before it shows what it has. */
    private static final long PATIENCE_MS = 1500;
    /** Without a single post on screen, how long unseen ones are looked for before the seen are shown again. */
    private static final long EMPTY_PATIENCE_MS = 4000;
    /** A visit begins with this many posts at once; the ones that load meanwhile come right after. */
    private static final int FIRST_BATCH = 4;
    private static final long CACHE_FRESH_MS = 24 * 60 * 60 * 1000L;
    /** The system has closed the app soon after the user left it: they find the page they were on. */
    private static final long RETURN_MS = 3 * 60 * 1000L;
    private static final int CACHE_BEFORE = 10, CACHE_AFTER = 30, CACHE_MORE = 40, CACHE_SIMILAR = 40;
    private static final int MAX_POOL = 800;
    private static final long SEEN_AFTER_MS = 1000;
    private static final int FIRST_STORY_AFTER = 1, STORY_GAP = 4;
    private static final int RECOMMENDED_MAX_AGE = 14 * 24 * 60 * 60;
    /** Posts of similar channels kept ready, and of how many channels at least: one channel's posts stand far apart. */
    private static final int SIMILAR_RESERVE = 24, SIMILAR_CHANNELS = 10;
    /** How many of their channels load at once, how many messages, how many posts one gives at a time, how many a seed. */
    private static final int SIMILAR_PARALLEL = 3, SIMILAR_HISTORY = 20, SIMILAR_PER_CHANNEL = 4, SIMILAR_PER_SEED = 3;
    /** Pages between two posts of one similar channel. */
    private static final int SIMILAR_DISTANCE = 12;
    private static final long SEED_TIMEOUT_MS = 15000;
    /** Contacts' channels in the reserve, and how many of them are loaded for it in one visit. */
    private static final int CONTACT_CHANNELS = 5, CONTACT_LOADS = 8;
    /** Contacts read from Telegram's storage at a time: others wait for the same queue. */
    private static final int STORED_AT_ONCE = 100;
    private static final int REQUEST_FLAGS = ConnectionsManager.RequestFlagFailOnServerErrors | ConnectionsManager.RequestFlagDoNotWaitFloodWait;

    private static final int[] EVENTS = {
        NotificationCenter.dialogsNeedReload, NotificationCenter.didReceiveNewMessages, NotificationCenter.messagesDeleted,
        NotificationCenter.didUpdateReactions, NotificationCenter.didUpdateMessagesViews, NotificationCenter.channelRecommendationsLoaded,
        NotificationCenter.storiesUpdated, NotificationCenter.didUpdateConnectionState, NotificationCenter.chatInfoDidLoad,
        NotificationCenter.contactsDidLoad, NotificationCenter.userInfoDidLoad, NotificationCenter.blockedUsersDidLoad, NotificationCenter.appDidLogout,
        NotificationCenter.didUpdatePollResults
    };

    private static final class Channel {
        final long id;
        int lastDate;
        int offsetId;
        /** No post still to come is newer than this. */
        int bound;
        int loaded;
        boolean loading, exhausted;
        /** The newest message known, by id and date. When the channel has newer ones it is read from its top again. */
        int newestId, newestDate;
        /** Where reading goes on once the new messages meet the known ones. */
        int knownId, resumeOffset, resumeBound, resumeLoaded;
        boolean resumeExhausted;
        /** An album at the end of a page: the rest of it may be on the next one. */
        ArrayList<TLRPC.Message> tail;

        Channel(long id) {
            this.id = id;
        }
    }

    /** A channel the user has not joined. */
    private static final class Similar {
        final long id;
        /** Null for a contact's channel. */
        final String similarTo;
        int offsetId, loaded;
        boolean loading, exhausted;
        /** Loaded posts that wait their turn, the most viewed first. */
        final ArrayList<Stored> spare = new ArrayList<>();

        Similar(long id, String similarTo) {
            this.id = id;
            this.similarTo = similarTo;
        }
    }

    /** A loaded post, whether or not it stands in the present plan. */
    private static final class Stored {
        final FeedPlanner.Post plan;
        final FeedCache.Post post;

        Stored(FeedPlanner.Post plan, FeedCache.Post post) {
            this.plan = plan;
            this.post = post;
        }
    }

    private final int account;
    /** Everything loaded so far, by key: of followed channels, and of similar ones. A new plan needs no request. */
    private final LinkedHashMap<String, Stored> pool = new LinkedHashMap<>(), similar = new LinkedHashMap<>();
    /** Pages the user has been to in this plan. */
    private final HashSet<String> reached = new HashSet<>();
    /** The screen has this plan: what the user has got to, and the pages right after, stay in place. */
    private boolean shown;
    private FeedShare share = new FeedShare(Utilities.random);
    /** Originals of the posts in this plan: a second copy is left out. */
    private final HashSet<String> origins = new HashSet<>();
    /** Cut rich messages whose rest has been asked for. */
    private final HashSet<String> askedRich = new HashSet<>();
    private final HashMap<Long, Channel> channels = new HashMap<>();
    private FeedPlanner planner = new FeedPlanner(Utilities.random);
    private final HashSet<String> keys = new HashSet<>();
    private FeedCache.Data memory = new FeedCache.Data();
    private boolean started, destroyed, loggedOut, cacheLoaded, anyAge, ended;
    private int inFlight, wanted;
    private long batchStarted, floodUntil;
    private int dialogPages;

    private final ArrayDeque<FeedItem> stories = new ArrayDeque<>();
    private final HashSet<Long> storyUsers = new HashSet<>();
    private int sinceStory;
    private final LinkedHashMap<Long, Similar> similarChannels = new LinkedHashMap<>();
    private final HashSet<Long> usedSeeds = new HashSet<>();
    private final Runnable moreSimilar = this::requestRecommendations;
    private long waitingSeed;
    private int similarLoading;
    /** Contacts that count, and whose channel is whose. */
    private final ArrayList<FeedContacts.Contact> contacts = new ArrayList<>();
    private HashMap<Long, Long> contactChannels = new HashMap<>();
    private boolean contactsReady, open, asking;
    private int contactLoads, storedLoading;
    private final HashSet<Long> readFromStorage = new HashSet<>(), chatsRead = new HashSet<>();
    private final Runnable askContact = this::askContact;
    /** Channels found since all seeds were last gone through. */
    private int foundInRound;

    private int newPosts;
    private String currentKey = "";
    private FeedItem settledStory, settledPoll;
    private String settledPost, settledOrigin;
    /** Posts counted as viewed since the Feed was opened; coming back to one is not another view. */
    private final HashSet<String> viewed = new HashSet<>();

    /** Originals of replies, by key; null for one that is deleted or out of reach. */
    private final LinkedHashMap<String, TLRPC.Message> originals = new LinkedHashMap<String, TLRPC.Message>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, TLRPC.Message> eldest) {
            return size() > 300;
        }
    };
    private final HashSet<String> loadingOriginals = new HashSet<>();
    private final Runnable loadReplies = this::loadReplies;

    private final Runnable checkPoll = this::checkPoll;
    private final Runnable pump = this::pump;
    /** Telegram's code is silent when the list of similar channels fails to load: go on with the next channel. */
    private final Runnable seedTimeout = () -> {
        waitingSeed = 0;
        requestRecommendations();
    };
    private final Runnable markStory = () -> {
        // The story has been on screen in full: that is a view, as in the story viewer.
        if (settledStory != null && !destroyed) {
            storiesController().markStoryAsRead(settledStory.dialogId, settledStory.story);
        }
    };

    /** A post that only flew by has not been seen. */
    private final Runnable markSeen = () -> {
        if (settledPost == null) return;
        FeedCache.remember(memory.seen, settledPost);
        if (settledOrigin != null) FeedCache.remember(memory.seen, settledOrigin);
    };

    TelegramFeedSource(int account) {
        this.account = account;
    }

    private MessagesController controller() {
        return MessagesController.getInstance(account);
    }

    private StoriesController storiesController() {
        return controller().getStoriesController();
    }

    private ConnectionsManager connections() {
        return ConnectionsManager.getInstance(account);
    }

    @Override
    void start() {
        if (started) return;
        started = true;
        for (int event : EVENTS) NotificationCenter.getInstance(account).addObserver(this, event);
        updateConnection();
        FeedCache.load(account, data -> {
            if (destroyed || loggedOut) return;
            memory = data;
            cacheLoaded = true;
            syncContacts();
            if (restore()) {
                syncChannels();
                syncStories();
                state = READY;
                countNewPosts();
                changed();
            } else {
                begin(true);
            }
            askLater(FeedContacts.FIRST_DELAY_MS);
        });
    }

    @Override
    void destroy() {
        if (!started || destroyed) return;
        saveState(true);
        destroyed = true;
        AndroidUtilities.cancelRunOnUIThread(pump);
        AndroidUtilities.cancelRunOnUIThread(seedTimeout);
        AndroidUtilities.cancelRunOnUIThread(loadReplies);
        AndroidUtilities.cancelRunOnUIThread(moreSimilar);
        AndroidUtilities.cancelRunOnUIThread(askContact);
        onLeft();
        for (int event : EVENTS) NotificationCenter.getInstance(account).removeObserver(this, event);
    }

    // MARK: what channels there are

    private void syncChannels() {
        final ArrayList<TLRPC.Dialog> dialogs = new ArrayList<>(controller().getDialogs(0));
        final HashSet<Long> present = new HashSet<>();
        for (int i = 0; i < dialogs.size(); i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (dialog == null || dialog.id >= 0) continue;
            final TLRPC.Chat chat = controller().getChat(-dialog.id);
            if (!FeedItems.isShowable(account, chat) || ChatObject.isNotInChat(chat)) continue;
            present.add(chat.id);
            Channel channel = channels.get(chat.id);
            if (channel == null) {
                channels.put(chat.id, channel = new Channel(chat.id));
                channel.bound = dialog.last_message_date;
                ended = false;
            }
            channel.lastDate = dialog.last_message_date;
        }
        // Left while the feed was open.
        for (Channel channel : channels.values()) {
            if (!present.contains(channel.id) && ChatObject.isNotInChat(controller().getChat(channel.id))) {
                channel.exhausted = true;
                pool.values().removeIf(stored -> stored.plan.channel == channel.id);
            }
        }
    }

    /** Asks for more of the chat list when the channels known so far may not be all. */
    private boolean loadDialogs() {
        final MessagesController controller = controller();
        if (controller.isLoadingDialogs(0)) return true;
        final boolean fromCache = !controller.isDialogsEndReached(0);
        if (!fromCache && controller.isServerDialogsEndReached(0) || dialogPages >= 8) return false;
        dialogPages++;
        controller.loadDialogs(0, -1, 100, fromCache);
        return true;
    }

    // MARK: posts

    @Override
    void loadMore() {
        if (!cacheLoaded || destroyed || ended || wanted > 0) return;
        wanted = BATCH;
        batchStarted = SystemClock.elapsedRealtime();
        AndroidUtilities.runOnUIThread(pump, PATIENCE_MS + 50);
        pump();
    }

    private void pump() {
        if (destroyed || !cacheLoaded || wanted <= 0) return;
        final int before = items.size();
        final long waited = SystemClock.elapsedRealtime() - batchStarted;
        final int now = connections().getCurrentTime(), minDate = anyAge ? 0 : now - MAX_AGE;
        final ArrayList<FeedPlanner.Post> posts = new ArrayList<>();
        for (Stored stored : pool.values()) {
            if (stored.plan.date >= minDate && isFree(stored.plan)) posts.add(stored.plan);
        }
        while (wanted > 0) {
            FeedPlanner.Post next = planner.pick(posts, memory.seen, now, false);
            final double best = next == null ? 0 : planner.score(next, now);
            final ArrayList<Channel> unknown = new ArrayList<>();
            for (Channel channel : channels.values()) {
                if (channel.exhausted) continue;
                if (channel.bound < minDate) channel.exhausted = true;
                else unknown.add(channel);
            }
            Collections.sort(unknown, (a, b) -> Double.compare(planner.expected(b.id, b.bound, now), planner.expected(a.id, a.bound, now)));
            // Only channels that could have something better than what is at hand are worth a request.
            boolean waiting = false;
            for (int i = 0; i < unknown.size(); i++) {
                final Channel channel = unknown.get(i);
                if (next != null && planner.expected(channel.id, channel.bound, now) <= best && hasTwoChannels(posts)) break;
                waiting = true;
                if (!channel.loading && inFlight < PARALLEL) load(channel);
            }
            if (next == null) {
                // The seen ones come back when nothing else is left, or cannot be had just now.
                final boolean more = !unknown.isEmpty() || channels.size() < 200 && loadDialogs();
                if (more && !offline && !(items.isEmpty() && waited >= EMPTY_PATIENCE_MS)) break;
                next = planner.pick(posts, memory.seen, now, true);
                if (next == null) {
                    if (!more) finish();
                    break;
                }
            } else if (waiting && waited < PATIENCE_MS) {
                break;
            }
            final String origin = next.origin;
            posts.removeIf(post -> post.origin.equals(origin));
            emit(pool.get(next.key));
            wanted--;
            addStory();
        }
        weave();
        requestRecommendations();
        if (items.size() != before) {
            state = READY;
            refreshing = false;
            changed();
            loadReplies();
        }
        if (floodUntil > SystemClock.elapsedRealtime()) {
            AndroidUtilities.cancelRunOnUIThread(pump);
            AndroidUtilities.runOnUIThread(pump, floodUntil - SystemClock.elapsedRealtime() + 100);
        }
    }

    /** Not in this plan yet, nor a copy of what is in it, of what the user has seen or of what they have hidden. */
    private boolean isFree(FeedPlanner.Post post) {
        return !keys.contains(post.key) && !origins.contains(post.origin) && !memory.hidden.contains(post.key)
            && (post.origin.equals(post.key) || !memory.seen.contains(post.origin) && !memory.hidden.contains(post.origin));
    }

    private static boolean hasTwoChannels(ArrayList<FeedPlanner.Post> posts) {
        for (int i = 1; i < posts.size(); i++) {
            if (posts.get(i).channel != posts.get(0).channel) return true;
        }
        return false;
    }

    private void emit(Stored stored) {
        final FeedItem item = itemOf(stored);
        items.add(item);
        planner.emitted(stored.plan);
    }

    private FeedItem itemOf(Stored stored) {
        final FeedItem item = FeedItems.post(account, stored.post.messages);
        item.recommended = stored.post.recommended;
        item.similarTo = stored.post.similarTo;
        if (item.recommended) item.contactName = nameContact(stored);
        item.saved = memory.saved.contains(item.key);
        keys.add(item.key);
        origins.add(stored.plan.origin);
        findOriginal(item);
        return item;
    }

    private static Stored stored(ArrayList<TLRPC.Message> messages, boolean recommended, String similarTo) {
        final TLRPC.Message first = messages.get(0);
        final FeedCache.Post post = new FeedCache.Post();
        post.messages.addAll(messages);
        post.recommended = recommended;
        post.similarTo = similarTo;
        final long channel = first.peer_id.channel_id, seed = recommended && similarTo != null ? similarTo.hashCode() : 0;
        return new Stored(new FeedPlanner.Post(FeedItem.keyOf(-channel, first.id), channel, first.date, FeedItems.kindOf(messages), seed, FeedItems.originOf(messages)), post);
    }

    /** Keeps the post for this plan and the next ones. */
    private void keep(ArrayList<TLRPC.Message> messages) {
        final Stored stored = stored(messages, false, null);
        pool.put(stored.plan.key, stored);
        if (pool.size() <= MAX_POOL) return;
        Stored oldest = null;
        for (Stored one : pool.values()) {
            if (oldest == null || one.plan.date < oldest.plan.date) oldest = one;
        }
        pool.remove(oldest.plan.key);
    }

    private void addStory() {
        sinceStory++;
        if (stories.isEmpty() || sinceStory < (storyUsers.isEmpty() ? FIRST_STORY_AFTER : STORY_GAP)) return;
        final FeedItem item = stories.poll();
        storyUsers.add(item.dialogId);
        if (keys.add(item.key)) items.add(item);
        sinceStory = 0;
    }

    /** Puts the posts of similar channels between the followed ones, only where the user has not been yet. */
    private boolean weave() {
        if (items.isEmpty()) return false;
        int last = -1;
        for (int i = 0; i < items.size(); i++) {
            if (reached.contains(items.get(i).key)) last = i;
        }
        int from = FeedShare.open(shown, last);
        final ArrayList<FeedPlanner.Post> free = freeSimilar();
        boolean changed = false;
        while (!free.isEmpty()) {
            final int size = items.size();
            final int[] kinds = new int[size];
            for (int i = 0; i < size; i++) {
                final FeedItem item = items.get(i);
                // One that the user has joined counts as followed.
                kinds[i] = item.type != FeedItem.POST ? FeedShare.OTHER : item.recommended && !item.joined ? FeedShare.SIMILAR : FeedShare.FOLLOWED;
            }
            final int at = share.place(kinds, from, !ended);
            if (at < 0) break;
            final HashSet<Long> near = new HashSet<>();
            for (int i = Math.max(0, at - SIMILAR_DISTANCE); i < Math.min(size, at + SIMILAR_DISTANCE); i++) near.add(-items.get(i).dialogId);
            long lastSeed = 0;
            for (int i = at - 1; i >= 0 && lastSeed == 0; i--) {
                final Stored before = items.get(i).recommended ? similar.get(items.get(i).key) : null;
                if (before != null) lastSeed = before.plan.seed;
            }
            int others = 0, ofContacts = 0;
            for (int i = at - 1; i >= 0 && others < FeedContacts.WINDOW; i--) {
                if (kinds[i] != FeedShare.SIMILAR) continue;
                others++;
                if (contactChannels.containsKey(-items.get(i).dialogId)) ofContacts++;
            }
            final FeedPlanner.Post post = planner.pickSimilar(free, memory.seen, near, lastSeed, contactChannels.keySet(), ofContacts >= FeedContacts.MOST_IN_WINDOW, connections().getCurrentTime());
            if (post == null) {
                // Every channel at hand is too near: a followed post stands here, and the next place is tried.
                from = at + 1;
                continue;
            }
            items.add(at, itemOf(similar.get(post.key)));
            free.removeIf(other -> other.origin.equals(post.origin));
            changed = true;
        }
        return changed;
    }

    @Override
    protected void changed() {
        // Before the screen answers: it may ask for more at once.
        if (!items.isEmpty()) shown = true;
        super.changed();
    }

    /** Loaded posts of similar channels that are not in the plan yet. */
    private ArrayList<FeedPlanner.Post> freeSimilar() {
        final HashSet<Long> hidden = hiddenChannels();
        final HashMap<Long, Boolean> fit = new HashMap<>();
        final ArrayList<FeedPlanner.Post> posts = new ArrayList<>();
        for (Stored stored : similar.values()) {
            final FeedPlanner.Post post = stored.plan;
            if (memory.seen.contains(post.key) || !isFree(post)) continue;
            // It may have been joined since, or the user has hidden another post of it.
            Boolean isFit = fit.get(post.channel);
            if (isFit == null) fit.put(post.channel, isFit = !hidden.contains(post.channel) && FeedItems.isRecommendable(account, controller().getChat(post.channel)));
            // It was only a contact's, and is not any more.
            if (contactsReady && TextUtils.isEmpty(stored.post.similarTo) && !contactChannels.containsKey(post.channel)) continue;
            if (isFit) posts.add(post);
        }
        return posts;
    }

    /** Channels with a post the user has hidden. */
    private HashSet<Long> hiddenChannels() {
        final HashSet<Long> hidden = new HashSet<>();
        for (String key : memory.hidden) {
            final int end = key.lastIndexOf('_');
            if (key.startsWith("-") && end > 1) hidden.add(Utilities.parseLong(key.substring(1, end)));
        }
        return hidden;
    }

    private void finish() {
        if (items.isEmpty() && !anyAge && !channels.isEmpty()) {
            // Only quiet channels: go further back rather than show nothing.
            anyAge = true;
            for (Channel channel : channels.values()) {
                channel.exhausted = channel.loaded >= MAX_PER_CHANNEL;
            }
            AndroidUtilities.runOnUIThread(pump);
            return;
        }
        while (!stories.isEmpty()) {
            final FeedItem item = stories.poll();
            storyUsers.add(item.dialogId);
            if (keys.add(item.key)) items.add(item);
        }
        ended = true;
        wanted = 0;
        refreshing = false;
        if (items.isEmpty()) {
            state = offline ? OFFLINE : EMPTY;
            changed();
            return;
        }
        items.add(new FeedItem(FeedItem.END, "end"));
        state = READY;
        changed();
    }

    private void load(Channel channel) {
        final long now = SystemClock.elapsedRealtime();
        if (floodUntil > now) return;
        final TLRPC.Chat chat = controller().getChat(channel.id);
        if (chat == null) {
            channel.exhausted = true;
            return;
        }
        channel.loading = true;
        inFlight++;
        history(chat, channel.offsetId, HISTORY_LIMIT, (messages, error) -> {
            if (destroyed || loggedOut) return;
            inFlight--;
            channel.loading = false;
            if (error != null) {
                if (!onError(error)) channel.exhausted = true;
            } else {
                receive(channel, messages);
            }
            pump();
        });
    }

    private interface History {
        void run(ArrayList<TLRPC.Message> messages, TLRPC.TL_error error);
    }

    private void history(TLRPC.Chat chat, int offsetId, int limit, History done) {
        final TLRPC.TL_messages_getHistory req = new TLRPC.TL_messages_getHistory();
        req.peer = MessagesController.getInputPeer(chat);
        req.offset_id = offsetId;
        req.limit = limit;
        connections().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (response instanceof TLRPC.messages_Messages) {
                final TLRPC.messages_Messages result = (TLRPC.messages_Messages) response;
                controller().putUsers(result.users, false);
                controller().putChats(result.chats, false);
                for (int i = 0; i < result.messages.size(); i++) {
                    result.messages.get(i).dialog_id = -chat.id;
                }
                done.run(result.messages, null);
            } else {
                done.run(null, error);
            }
        }), REQUEST_FLAGS);
    }

    /** True when the same request is worth repeating later. */
    private boolean onError(TLRPC.TL_error error) {
        if (error != null && error.text != null && error.text.startsWith("FLOOD_WAIT_")) {
            final int seconds = Utilities.parseInt(error.text);
            floodUntil = Math.max(floodUntil, SystemClock.elapsedRealtime() + Math.max(1, seconds) * 1000L);
            return true;
        }
        if (offline) return true;
        if (error != null && (error.code == 500 || error.code < 0)) {
            floodUntil = Math.max(floodUntil, SystemClock.elapsedRealtime() + 5000);
            return true;
        }
        return false;
    }

    private void receive(Channel channel, ArrayList<TLRPC.Message> messages) {
        channel.loaded += messages.size();
        final boolean last = messages.size() < HISTORY_LIMIT;
        for (ArrayList<TLRPC.Message> post : group(channel, messages, last)) keep(post);
        for (TLRPC.Message message : messages) {
            channel.newestId = Math.max(channel.newestId, message.id);
            channel.newestDate = Math.max(channel.newestDate, message.date);
        }
        if (last || channel.loaded >= MAX_PER_CHANNEL) channel.exhausted = true;
        if (channel.knownId > 0 && (channel.exhausted || channel.offsetId <= channel.knownId)) {
            // The new messages have met the known ones: go on below those.
            if (channel.tail != null && channel.tail.get(0).id > channel.knownId) keep(channel.tail);
            channel.tail = null;
            channel.knownId = 0;
            channel.offsetId = channel.resumeOffset;
            channel.bound = channel.resumeBound;
            channel.loaded = channel.resumeLoaded;
            channel.exhausted = channel.resumeExhausted;
        }
        if (channel.exhausted && channel.tail != null) {
            keep(channel.tail);
            channel.tail = null;
        }
    }

    /** The channel has posted since it was last read: read it from the top until the known messages. */
    private static void rewind(Channel channel) {
        if (channel.newestId == 0 || channel.loading || channel.lastDate <= channel.newestDate) return;
        if (channel.knownId == 0) {
            // An album cut by the end of a page is read again as a whole.
            channel.resumeOffset = channel.tail == null ? channel.offsetId : channel.tail.get(channel.tail.size() - 1).id + 1;
            channel.resumeBound = channel.bound;
            channel.resumeLoaded = channel.loaded;
            channel.resumeExhausted = channel.exhausted;
            channel.knownId = channel.newestId;
        }
        channel.tail = null;
        channel.offsetId = 0;
        channel.bound = channel.lastDate;
        channel.loaded = 0;
        channel.exhausted = false;
    }

    /** Messages, newest first, to posts: an album's messages become one, by id. */
    private ArrayList<ArrayList<TLRPC.Message>> group(Channel channel, ArrayList<TLRPC.Message> messages, boolean last) {
        final ArrayList<ArrayList<TLRPC.Message>> posts = new ArrayList<>();
        ArrayList<TLRPC.Message> open = channel == null ? null : channel.tail;
        if (channel != null) channel.tail = null;
        for (int i = 0; i < messages.size(); i++) {
            final TLRPC.Message message = messages.get(i);
            if (channel != null && message.id > 0) {
                channel.offsetId = channel.offsetId == 0 ? message.id : Math.min(channel.offsetId, message.id);
                channel.bound = message.date;
            }
            if (!FeedItems.isShowable(account, message)) continue;
            if (open != null && message.grouped_id != 0 && open.get(0).grouped_id == message.grouped_id) {
                open.add(0, message);
                continue;
            }
            if (open != null) posts.add(open);
            open = new ArrayList<>();
            open.add(message);
        }
        if (open != null) {
            if (channel != null && !last && open.get(0).grouped_id != 0) {
                channel.tail = open;
            } else {
                posts.add(open);
            }
        }
        return posts;
    }

    // MARK: the posts that posts answer

    private void loadRepliesLater(long delay) {
        AndroidUtilities.cancelRunOnUIThread(loadReplies);
        AndroidUtilities.runOnUIThread(loadReplies, delay);
    }

    /** Takes the original from what is already here, so that the page is built with it. */
    private boolean findOriginal(FeedItem item) {
        final FeedReply reply = item.reply;
        if (reply == null || reply.state != FeedReply.WAITING) return false;
        final String key = FeedItem.keyOf(reply.dialogId, reply.id);
        TLRPC.Message original = originals.get(key);
        if (original == null && !originals.containsKey(key)) {
            final FeedItem post = find(reply.dialogId, reply.id);
            if (post == null) return false;
            for (MessageObject message : post.messages()) {
                if (message.getId() == reply.id) original = message.messageOwner;
            }
        }
        reply.loaded(account, original);
        return true;
    }

    /** Asks for the originals of the pages around the one on screen, one request for each channel. */
    private void loadReplies() {
        if (destroyed || loggedOut || offline || items.isEmpty()) return;
        final long wait = floodUntil - SystemClock.elapsedRealtime();
        if (wait > 0) {
            loadRepliesLater(wait + 100);
            return;
        }
        int index = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(currentKey)) index = i;
        }
        final int[] near = FeedReplyRules.near(index, items.size());
        final Map<Long, ArrayList<Integer>> batches = FeedReplyRules.batches();
        for (int i = near[0]; i <= near[1]; i++) {
            final FeedItem item = items.get(i);
            if (findOriginal(item)) updated(item);
            if (item.type == FeedItem.POST && item.album == null && item.message.messageOwner.rich_message != null && FeedRich.isCut(item.message.messageOwner.rich_message) && askedRich.add(item.key)) loadRich(item);
            if (item.reply != null && item.reply.state == FeedReply.WAITING && loadingOriginals.add(FeedItem.keyOf(item.reply.dialogId, item.reply.id))) FeedReplyRules.add(batches, item.reply.dialogId, item.reply.id);
        }
        for (Map.Entry<Long, ArrayList<Integer>> batch : batches.entrySet()) loadOriginals(batch.getKey(), batch.getValue());
    }

    /** Asks for the whole of a rich message that came cut, before the user gets to it. */
    private void loadRich(FeedItem item) {
        final TL_iv.getRichMessage req = new TL_iv.getRichMessage();
        req.peer = controller().getInputPeer(item.dialogId);
        req.id = item.id;
        connections().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (destroyed || loggedOut) return;
            if (!(response instanceof TLRPC.messages_Messages)) {
                if (onError(error)) askedRich.remove(item.key);
                return;
            }
            final TLRPC.messages_Messages result = (TLRPC.messages_Messages) response;
            controller().putUsers(result.users, false);
            controller().putChats(result.chats, false);
            for (TLRPC.Message message : result.messages) {
                if (message.id != item.id || message.rich_message == null) continue;
                final int before = item.media.size();
                item.message.messageOwner.rich_message = message.rich_message;
                FeedItems.completeRich(item);
                if (BuildVars.LOGS_ENABLED) FileLog.d("maktub feed: a cut rich post had " + before + " pictures, has " + item.media.size());
                updated(item);
            }
        }), REQUEST_FLAGS);
    }

    private void loadOriginals(long dialogId, ArrayList<Integer> ids) {
        final TLRPC.TL_channels_getMessages req = new TLRPC.TL_channels_getMessages();
        req.channel = controller().getInputChannel(-dialogId);
        req.id.addAll(ids);
        connections().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (destroyed || loggedOut) return;
            for (int id : ids) loadingOriginals.remove(FeedItem.keyOf(dialogId, id));
            if (response instanceof TLRPC.messages_Messages) {
                final TLRPC.messages_Messages result = (TLRPC.messages_Messages) response;
                controller().putUsers(result.users, false);
                controller().putChats(result.chats, false);
                for (int id : ids) originals.put(FeedItem.keyOf(dialogId, id), null);
                for (TLRPC.Message message : result.messages) {
                    message.dialog_id = dialogId;
                    if (ids.contains(message.id)) originals.put(FeedItem.keyOf(dialogId, message.id), message);
                }
            } else if (onError(error)) {
                // Offline or told to wait: the card keeps its place meanwhile.
                loadRepliesLater(Math.max(5000, floodUntil - SystemClock.elapsedRealtime() + 100));
                return;
            } else {
                for (int id : ids) originals.put(FeedItem.keyOf(dialogId, id), null);
            }
            for (int i = 0; i < items.size(); i++) {
                if (findOriginal(items.get(i))) updated(items.get(i));
            }
        }), REQUEST_FLAGS);
    }

    // MARK: stories

    private void syncStories() {
        final StoriesController controller = storiesController();
        if (!controller.hasStories()) controller.loadStories();
        stories.clear();
        final ArrayList<TL_stories.PeerStories> all = controller.getDialogListStories();
        for (int i = 0; i < all.size(); i++) {
            final TL_stories.PeerStories peerStories = all.get(i);
            final long userId = peerStories.peer == null ? 0 : peerStories.peer.user_id;
            if (userId <= 0 || userId == UserConfig.getInstance(account).getClientUserId() || storyUsers.contains(userId)) continue;
            final TLRPC.User user = controller().getUser(userId);
            if (user == null || !user.contact || UserObject.isService(userId) || !controller.hasUnreadStories(userId)) continue;
            final int readId = Math.max(peerStories.max_read_id, controller.dialogIdToMaxReadId.get(userId));
            for (int j = 0; j < peerStories.stories.size(); j++) {
                final TL_stories.StoryItem story = peerStories.stories.get(j);
                if (story.id <= readId || StoriesUtilities.isExpired(account, story)) continue;
                if (story instanceof TL_stories.TL_storyItemSkipped) {
                    loadStory(user, story.id);
                } else if (story.media != null && !(story instanceof TL_stories.TL_storyItemDeleted)) {
                    final FeedItem item = FeedItems.story(account, user, peerStories, story);
                    if (!item.media.isEmpty() && !memory.hidden.contains(item.key)) stories.add(item);
                }
                break;
            }
        }
    }

    private final HashSet<String> requestedStories = new HashSet<>();

    /** The list of stories comes with some of them only as ids. */
    private void loadStory(TLRPC.User user, int storyId) {
        if (requestedStories.size() >= 12 || !requestedStories.add(FeedItem.keyOf(user.id, storyId))) return;
        final TL_stories.TL_stories_getStoriesByID req = new TL_stories.TL_stories_getStoriesByID();
        req.peer = controller().getInputPeer(user.id);
        req.id.add(storyId);
        connections().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            if (destroyed || !(response instanceof TL_stories.TL_stories_stories)) return;
            final TL_stories.TL_stories_stories result = (TL_stories.TL_stories_stories) response;
            controller().putUsers(result.users, false);
            controller().putChats(result.chats, false);
            final TL_stories.PeerStories peerStories = storiesController().getStories(user.id);
            if (peerStories == null || storyUsers.contains(user.id)) return;
            for (int i = 0; i < result.stories.size(); i++) {
                final TL_stories.StoryItem story = result.stories.get(i);
                if (story.media == null || story instanceof TL_stories.TL_storyItemDeleted) continue;
                story.dialogId = user.id;
                storiesController().updateStoryItem(user.id, story, false);
                final FeedItem item = FeedItems.story(account, user, peerStories, story);
                if (!item.media.isEmpty()) stories.add(item);
            }
        }), REQUEST_FLAGS);
    }

    // MARK: similar channels

    private void requestRecommendations() {
        AndroidUtilities.cancelRunOnUIThread(moreSimilar);
        if (destroyed || loggedOut || offline || !cacheLoaded || waitingSeed != 0) return;
        final long wait = floodUntil - SystemClock.elapsedRealtime();
        if (wait > 0) {
            AndroidUtilities.runOnUIThread(moreSimilar, wait + 100);
            return;
        }
        // Cached lists cost nothing: go through them until there is enough to load.
        for (int guard = 0; guard < 200 && similarLoading < SIMILAR_PARALLEL; guard++) {
            final ArrayList<FeedPlanner.Post> free = freeSimilar();
            final HashSet<Long> from = new HashSet<>();
            for (FeedPlanner.Post post : free) from.add(post.channel);
            // Contacts' channels take their places in the reserve even when it is full of others.
            if (loadContactChannel(from)) continue;
            final boolean isVaried = from.size() + similarLoading >= SIMILAR_CHANNELS, isEnough = free.size() + similarLoading * SIMILAR_PER_CHANNEL >= SIMILAR_RESERVE;
            if (isVaried && isEnough) return;
            // What has been loaded already comes first, unless there are too few channels to take turns.
            if (isVaried && takeSpare()) continue;
            final long seed = nextSeed();
            if (seed == 0) {
                // No channel is left that is new: more of those known.
                if (isEnough || !takeSpare() && !loadDeeper()) return;
                continue;
            }
            final MessagesController.ChannelRecommendations result = controller().getChannelRecommendations(-seed);
            if (result == null) {
                waitingSeed = seed;
                AndroidUtilities.cancelRunOnUIThread(seedTimeout);
                AndroidUtilities.runOnUIThread(seedTimeout, SEED_TIMEOUT_MS);
                return;
            }
            onRecommendations(seed, result);
        }
    }

    /** Loads one contact's channel when the reserve has too few of them. */
    private boolean loadContactChannel(HashSet<Long> inReserve) {
        // The first posts of the followed channels do not wait for this.
        if (items.isEmpty() || contactChannels.isEmpty() || contactLoads >= CONTACT_LOADS) return false;
        int have = 0;
        for (long id : contactChannels.keySet()) {
            final Similar channel = similarChannels.get(id);
            if (inReserve.contains(id) || channel != null && channel.loading) have++;
        }
        if (have >= CONTACT_CHANNELS) return false;
        final HashSet<Long> hidden = hiddenChannels();
        final ArrayList<Long> ids = new ArrayList<>(contactChannels.keySet());
        Collections.shuffle(ids, Utilities.random);
        for (long id : ids) {
            Similar channel = similarChannels.get(id);
            // One that is known only by its cached posts has not been read yet.
            if (inReserve.contains(id) || hidden.contains(id) || channel != null && (channel.loading || channel.exhausted || channel.loaded > 0)) continue;
            if (!FeedItems.isRecommendable(account, controller().getChat(id))) continue;
            if (channel == null) similarChannels.put(id, channel = new Similar(id, null));
            contactLoads++;
            loadSimilar(channel);
            return true;
        }
        return false;
    }

    /** Puts the next few posts of a loaded channel into the reserve. */
    private boolean takeSpare() {
        for (Similar channel : similarChannels.values()) {
            if (channel.spare.isEmpty()) continue;
            takeSpare(channel);
            // The others have their turn before it.
            similarChannels.remove(channel.id);
            similarChannels.put(channel.id, channel);
            return true;
        }
        return false;
    }

    private void takeSpare(Similar channel) {
        for (int i = 0; i < SIMILAR_PER_CHANNEL && !channel.spare.isEmpty(); i++) {
            final Stored stored = channel.spare.remove(0);
            similar.put(stored.plan.key, stored);
        }
    }

    /** Goes further back in the known channel that has been read the least. */
    private boolean loadDeeper() {
        Similar least = null;
        for (Similar channel : similarChannels.values()) {
            if (channel.loading || channel.exhausted || !FeedItems.isRecommendable(account, controller().getChat(channel.id))) continue;
            if (least == null || channel.loaded < least.loaded) least = channel;
        }
        if (least == null) return false;
        loadSimilar(least);
        return true;
    }

    /** A followed channel to find similar ones to: first those the user has just been reading, then any other. */
    private long nextSeed() {
        final LinkedHashSet<Long> seeds = new LinkedHashSet<>();
        for (int i = items.size() - 1; i >= 0; i--) {
            final FeedItem item = items.get(i);
            if (item.type == FeedItem.POST && !item.recommended) seeds.add(-item.dialogId);
        }
        final ArrayList<Long> others = new ArrayList<>(channels.keySet());
        Collections.shuffle(others, Utilities.random);
        seeds.addAll(others);
        for (int round = 0; round < 2; round++) {
            for (long seed : seeds) {
                if (ChatObject.isPublic(controller().getChat(seed)) && usedSeeds.add(seed)) return seed;
            }
            // Every seed has given its share. Another round only if the last one still found new channels.
            if (foundInRound == 0) return 0;
            foundInRound = 0;
            usedSeeds.clear();
        }
        return 0;
    }

    private void onRecommendations(long seed, MessagesController.ChannelRecommendations result) {
        final TLRPC.Chat source = controller().getChat(seed);
        int taken = 0;
        for (int i = 0; i < result.chats.size() && taken < SIMILAR_PER_SEED; i++) {
            if (!(result.chats.get(i) instanceof TLRPC.Chat)) continue;
            final TLRPC.Chat chat = (TLRPC.Chat) result.chats.get(i);
            if (similarChannels.containsKey(chat.id) || !FeedItems.isRecommendable(account, chat)) continue;
            final Similar channel = new Similar(chat.id, source == null ? null : source.title);
            similarChannels.put(chat.id, channel);
            taken++;
            foundInRound++;
            loadSimilar(channel);
        }
    }

    private void loadSimilar(Similar channel) {
        similarLoading++;
        channel.loading = true;
        history(controller().getChat(channel.id), channel.offsetId, SIMILAR_HISTORY, (messages, error) -> {
            if (destroyed || loggedOut) return;
            similarLoading--;
            channel.loading = false;
            if (messages == null) {
                if (!onError(error)) channel.exhausted = true;
                // Worth another try after a flood wait or a lost connection.
                else if (channel.loaded == 0) similarChannels.remove(channel.id);
            } else {
                receiveSimilar(channel, messages);
                if (weave()) {
                    changed();
                    loadReplies();
                }
            }
            requestRecommendations();
        });
    }

    private void receiveSimilar(Similar channel, ArrayList<TLRPC.Message> messages) {
        final int minDate = connections().getCurrentTime() - RECOMMENDED_MAX_AGE;
        channel.loaded += messages.size();
        channel.exhausted = messages.size() < SIMILAR_HISTORY || channel.loaded >= MAX_PER_CHANNEL || messages.get(messages.size() - 1).date < minDate;
        for (TLRPC.Message message : messages) {
            if (message.id > 0) channel.offsetId = channel.offsetId == 0 ? message.id : Math.min(channel.offsetId, message.id);
        }
        final ArrayList<ArrayList<TLRPC.Message>> posts = group(null, messages, true);
        if (!channel.exhausted && posts.size() > 1 && posts.get(posts.size() - 1).get(0).grouped_id != 0) {
            // The rest of this album may be on the next page: it is read there as a whole.
            final ArrayList<TLRPC.Message> album = posts.remove(posts.size() - 1);
            channel.offsetId = album.get(album.size() - 1).id + 1;
        }
        for (ArrayList<TLRPC.Message> post : posts) {
            if (post.get(0).date < minDate || FeedItems.post(account, post).fallbackLabel != null) continue;
            final Stored stored = stored(post, true, channel.similarTo);
            if (!similar.containsKey(stored.plan.key) && !memory.seen.contains(stored.plan.key) && isFree(stored.plan)) channel.spare.add(stored);
        }
        Collections.sort(channel.spare, (a, b) -> Integer.compare(b.post.messages.get(0).views, a.post.messages.get(0).views));
        takeSpare(channel);
    }

    // MARK: contacts' channels

    /** The contacts there are now, what is known of them for free, and whose channel is whose. */
    private void syncContacts() {
        final ContactsController controller = ContactsController.getInstance(account);
        contactsReady = controller.contactsLoaded;
        final HashMap<Long, Double> ratings = new HashMap<>();
        for (TLRPC.TL_topPeer peer : new ArrayList<>(MediaDataController.getInstance(account).hints)) {
            if (peer.peer != null && peer.peer.user_id != 0) ratings.put(peer.peer.user_id, peer.rating);
        }
        contacts.clear();
        final int now = connections().getCurrentTime();
        final ArrayList<Long> unread = new ArrayList<>();
        for (long id : new ArrayList<>(controller.contactsDict.keySet())) {
            final TLRPC.User user = controller().getUser(id);
            if (UserObject.isDeleted(user) || !UserObject.isContact(user) || user.bot || UserObject.isUserSelf(user) || UserObject.isService(id) || controller().blockePeers.indexOfKey(id) >= 0) continue;
            final TLRPC.Dialog dialog = controller().dialogs_dict.get(id);
            final Double rating = ratings.get(id);
            contacts.add(new FeedContacts.Contact(id, rating == null ? 0 : rating, FeedContacts.active(user.status == null ? 0 : user.status.expires, dialog == null ? 0 : dialog.last_message_date, now)));
            // Once: later on, what is in memory may be older than what the server has told since.
            if (!readFromStorage.add(id)) continue;
            final TLRPC.UserFull full = controller().getUserFull(id);
            if (full != null) memory.contacts.stored(id, channelOf(full), now);
            else unread.add(id);
        }
        for (int i = 0; i < unread.size(); i += STORED_AT_ONCE) readStored(new HashSet<>(unread.subList(i, Math.min(unread.size(), i + STORED_AT_ONCE))));
        syncContactChannels();
    }

    private static long channelOf(TLRPC.UserFull full) {
        return full.blocked ? 0 : full.personal_channel_id;
    }

    /** Full infos that Telegram has kept on the device: no request. */
    private void readStored(HashSet<Long> ids) {
        storedLoading++;
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            final HashMap<Long, Long> found = new HashMap<>();
            for (TLRPC.UserFull full : storage.loadUserInfos(ids)) found.put(full.id, channelOf(full));
            AndroidUtilities.runOnUIThread(() -> {
                storedLoading--;
                if (destroyed || loggedOut) return;
                final int now = connections().getCurrentTime();
                for (Map.Entry<Long, Long> entry : found.entrySet()) memory.contacts.stored(entry.getKey(), entry.getValue(), now);
                if (storedLoading == 0) syncContactChannels();
            });
        });
    }

    private void syncContactChannels() {
        contactChannels = memory.contacts.owners(contacts);
        final ArrayList<Long> missing = new ArrayList<>();
        for (long id : contactChannels.keySet()) {
            if (controller().getChat(id) == null && chatsRead.add(id)) missing.add(id);
        }
        if (missing.isEmpty()) {
            if (!items.isEmpty()) requestRecommendations();
            return;
        }
        final MessagesStorage storage = MessagesStorage.getInstance(account);
        storage.getStorageQueue().postRunnable(() -> {
            final ArrayList<TLRPC.Chat> chats = new ArrayList<>();
            try {
                storage.getChatsInternal(TextUtils.join(",", missing), chats);
            } catch (Exception e) {
                FileLog.e(e);
            }
            AndroidUtilities.runOnUIThread(() -> {
                if (destroyed || loggedOut) return;
                controller().putChats(chats, true);
                if (!items.isEmpty()) requestRecommendations();
            });
        });
    }

    /** The name of the contact whose channel the post is from, as the app shows it now; null when it is nobody's. */
    private String nameContact(Stored stored) {
        final Long owner = contactChannels.get(stored.plan.channel);
        // Until contacts are loaded, what the last visit knew.
        if (owner == null && !contactsReady) return stored.post.contactName;
        stored.post.contact = owner == null ? 0 : owner;
        final TLRPC.User user = owner == null ? null : controller().getUser(owner);
        return stored.post.contactName = user == null ? null : ContactsController.formatName(user);
    }

    @Override
    void setOpen(boolean open) {
        if (this.open == open) return;
        this.open = open;
        AndroidUtilities.cancelRunOnUIThread(askContact);
        askLater(FeedContacts.FIRST_DELAY_MS);
    }

    private void askLater(long delay) {
        AndroidUtilities.cancelRunOnUIThread(askContact);
        if (open && cacheLoaded && !destroyed && !loggedOut) AndroidUtilities.runOnUIThread(askContact, delay);
    }

    /** Asks the server about one contact, then waits. Only while the Feed is open and has nothing of its own to load. */
    private void askContact() {
        if (!open || !cacheLoaded || destroyed || loggedOut || asking) return;
        final int now = connections().getCurrentTime();
        if (!memory.contacts.mayAsk(now)) return;
        if (offline || !contactsReady || storedLoading > 0 || inFlight > 0 || similarLoading > 0 || floodUntil > SystemClock.elapsedRealtime()) {
            askLater(FeedContacts.gap(Utilities.random));
            return;
        }
        final FeedContacts.Contact contact = memory.contacts.next(contacts, now);
        if (contact == null) return;
        final TLRPC.TL_users_getFullUser req = new TLRPC.TL_users_getFullUser();
        req.id = controller().getInputUser(contact.id);
        asking = true;
        memory.contacts.asked();
        connections().sendRequest(req, (response, error) -> AndroidUtilities.runOnUIThread(() -> {
            asking = false;
            if (destroyed || loggedOut) return;
            final int time = connections().getCurrentTime();
            if (response instanceof TLRPC.TL_users_userFull) {
                final TLRPC.TL_users_userFull result = (TLRPC.TL_users_userFull) response;
                controller().putUsers(result.users, false);
                controller().putChats(result.chats, false);
                // As when a profile is opened: the next start then has it for free.
                result.full_user.user = controller().getUser(contact.id);
                MessagesStorage.getInstance(account).updateUserInfo(result.full_user, false);
                MessagesStorage.getInstance(account).putUsersAndChats(null, result.chats, true, true);
                if (memory.contacts.answered(contact.id, channelOf(result.full_user), time)) syncContactChannels();
            } else if (error != null && error.code == 400) {
                // Nothing to be had about this one.
                memory.contacts.answered(contact.id, 0, time);
            } else if (error != null && error.code > 0 && error.code < 500) {
                // Its own pause: the posts of the Feed go on loading.
                memory.contacts.refused(error.text != null && error.text.startsWith("FLOOD_WAIT_") ? Utilities.parseInt(error.text) : 0, time);
                saveState(false);
            } else {
                memory.contacts.stopVisit();
            }
            askLater(FeedContacts.gap(Utilities.random));
        }), REQUEST_FLAGS);
    }

    // MARK: memory

    /** Takes the posts of the last visit; true when the user is to find the very page they left the app on. */
    private boolean restore() {
        final long passed = System.currentTimeMillis() - memory.time;
        if (memory.posts.isEmpty() || passed > CACHE_FRESH_MS || passed < 0) return false;
        controller().putChats(memory.chats, true);
        final boolean back = passed < RETURN_MS && !TextUtils.isEmpty(memory.position);
        for (FeedCache.Post post : memory.posts) {
            final long chatId = post.messages.get(0).peer_id.channel_id;
            final TLRPC.Chat chat = controller().getChat(chatId);
            if (!FeedItems.isShowable(account, chat)) continue;
            // Joined since: an ordinary post now.
            if (post.recommended && !ChatObject.isNotInChat(chat)) post.recommended = false;
            final Stored stored = stored(post.messages, post.recommended, post.similarTo);
            stored.post.contact = post.contact;
            stored.post.contactName = post.contactName;
            if (memory.hidden.contains(stored.plan.key)) continue;
            (post.recommended ? similar : pool).put(stored.plan.key, stored);
            if (post.recommended && !similarChannels.containsKey(chatId)) similarChannels.put(chatId, new Similar(chatId, post.similarTo));
            if (!back || !post.planned) continue;
            items.add(itemOf(stored));
            if (!post.recommended) planner.emitted(stored.plan);
        }
        if (items.isEmpty()) return false;
        restoreKey = currentKey = memory.position;
        shown = true;
        // Everything above the page was looked at before.
        for (FeedItem item : items) {
            reached.add(item.key);
            if (item.key.equals(currentKey)) break;
        }
        return true;
    }

    @Override
    void saveState(boolean left) {
        if (!cacheLoaded || destroyed) return;
        int position = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).key.equals(currentKey)) position = i;
        }
        memory.posts.clear();
        memory.chats.clear();
        memory.position = "";
        final HashSet<Long> chats = new HashSet<>();
        final HashSet<String> written = new HashSet<>();
        for (int i = Math.max(0, position - CACHE_BEFORE); i < Math.min(items.size(), position + CACHE_AFTER); i++) {
            final FeedItem item = items.get(i);
            if (item.type != FeedItem.POST) continue;
            // The place next to a page that is not kept, a story or an ad, is the post before it.
            if (!left && i <= position) memory.position = item.key;
            final Stored stored = (item.recommended ? similar : pool).get(item.key);
            if (stored == null) continue;
            stored.post.planned = true;
            written.add(item.key);
            remember(stored, chats);
            final TLRPC.Chat source = item.reply == null || item.reply.dialogId >= 0 ? null : controller().getChat(-item.reply.dialogId);
            if (source != null && chats.add(source.id)) memory.chats.add(source);
        }
        // Material for the next start: the newest posts not seen yet.
        final ArrayList<Stored> more = new ArrayList<>(pool.values());
        Collections.sort(more, (a, b) -> Integer.compare(b.plan.date, a.plan.date));
        saveMore(more, CACHE_MORE, written, chats);
        saveMore(similar.values(), CACHE_SIMILAR, written, chats);
        memory.time = System.currentTimeMillis();
        FeedCache.save(account, memory);
    }

    private void saveMore(Iterable<Stored> posts, int most, HashSet<String> written, HashSet<Long> chats) {
        for (Stored stored : posts) {
            if (most <= 0) return;
            if (memory.seen.contains(stored.plan.key) || !written.add(stored.plan.key)) continue;
            stored.post.planned = false;
            remember(stored, chats);
            most--;
        }
    }

    private void remember(Stored stored, HashSet<Long> chats) {
        // The reason goes with the post, also with one that has not been shown yet.
        if (stored.post.recommended) nameContact(stored);
        memory.posts.add(stored.post);
        final TLRPC.Chat chat = controller().getChat(stored.plan.channel);
        if (chat != null && chats.add(chat.id)) memory.chats.add(chat);
    }

    @Override
    void enter() {
        if (!cacheLoaded || destroyed) return;
        memory.contacts.visit();
        contactLoads = 0;
        begin(true);
        askLater(FeedContacts.FIRST_DELAY_MS);
    }

    @Override
    void refresh() {
        if (cacheLoaded && !destroyed) begin(false);
    }

    @Override
    void showSeen() {
        refresh();
    }

    /** A new plan. {@code atOnce}: from what is loaded already, without a wait for anything newer. */
    private void begin(boolean atOnce) {
        onLeft();
        planner = new FeedPlanner(Utilities.random);
        share = new FeedShare(Utilities.random);
        shown = false;
        origins.clear();
        similar.values().removeIf(stored -> memory.seen.contains(stored.plan.key));
        keys.clear();
        items.clear();
        reached.clear();
        storyUsers.clear();
        sinceStory = 0;
        anyAge = ended = false;
        currentKey = "";
        restoreKey = null;
        restarted = true;
        newPosts = 0;
        refreshing = !atOnce;
        final int before = state;
        updateConnection();
        // Not from READY: the pages on screen stay until there are new ones.
        if (!atOnce && state != before && before != READY) changed();
        else if (!atOnce && before == READY) state = READY;
        syncChannels();
        for (Channel channel : channels.values()) rewind(channel);
        syncStories();
        if (listener != null) listener.onNewPosts(0);
        AndroidUtilities.cancelRunOnUIThread(pump);
        wanted = atOnce ? FIRST_BATCH : BATCH;
        // What is at hand may go first only when there is something: else the usual wait for the best.
        batchStarted = atOnce && hasUnseen() ? SystemClock.elapsedRealtime() - PATIENCE_MS : SystemClock.elapsedRealtime();
        AndroidUtilities.runOnUIThread(pump, PATIENCE_MS + 50);
        pump();
        if (!items.isEmpty()) return;
        if (state == READY) state = offline ? OFFLINE : LOADING;
        changed();
        AndroidUtilities.runOnUIThread(this::pump, EMPTY_PATIENCE_MS + 50);
    }

    private boolean hasUnseen() {
        final int minDate = connections().getCurrentTime() - MAX_AGE;
        for (Stored stored : pool.values()) {
            if (stored.plan.date >= minDate && !memory.seen.contains(stored.plan.key) && !memory.hidden.contains(stored.plan.key)) return true;
        }
        return false;
    }

    private void countNewPosts() {
        int newest = 0;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).type == FeedItem.POST) newest = Math.max(newest, items.get(i).date);
        }
        int count = 0;
        for (Channel channel : channels.values()) {
            if (channel.lastDate > newest) count++;
        }
        newPosts = count;
        if (listener != null) listener.onNewPosts(count);
    }

    // MARK: what the user does

    @Override
    void onSettled(FeedItem item) {
        onLeft();
        currentKey = item.key;
        reached.add(item.key);
        loadReplies();
        if (item.type == FeedItem.POST) {
            settledPost = item.key;
            final Stored stored = (item.recommended ? similar : pool).get(item.key);
            settledOrigin = stored == null ? null : stored.plan.origin;
            AndroidUtilities.runOnUIThread(markSeen, SEEN_AFTER_MS);
            // A post on screen counts as a view, as in the channel itself; its unread mark stays.
            // An album is one page, but each of its pictures has its own counter.
            if (viewed.add(item.key)) {
                for (MessageObject message : item.messages()) controller().addToViewsQueue(message);
            }
            if (controller().getChatFull(-item.dialogId) == null) controller().loadFullChat(-item.dialogId, 0, false);
            if (item.poll != null) watchPoll(item);
        } else if (item.type == FeedItem.STORY) {
            settledStory = item;
            AndroidUtilities.runOnUIThread(markStory, 1000);
        }
    }

    @Override
    void onLeft() {
        AndroidUtilities.cancelRunOnUIThread(markStory);
        AndroidUtilities.cancelRunOnUIThread(markSeen);
        settledStory = null;
        settledPost = null;
        if (settledPoll != null) controller().addToPollsQueue(settledPoll.dialogId, new ArrayList<>());
        settledPoll = null;
        AndroidUtilities.cancelRunOnUIThread(checkPoll);
    }

    @Override
    void onReached(FeedItem item) {
        if (item.isOrganic()) reached.add(item.key);
    }

    @Override
    void hide(FeedItem item) {
        FeedCache.remember(memory.hidden, item.key);
        if (item.recommended && !item.joined) {
            // Not a channel to offer again: its other posts go too, but for those the user already has under the finger.
            int last = -1;
            for (int i = 0; i < items.size(); i++) {
                if (reached.contains(items.get(i).key)) last = i;
            }
            for (int i = items.size() - 1; i >= FeedShare.open(shown, last); i--) {
                if (items.get(i).recommended && items.get(i).dialogId == item.dialogId) items.remove(i);
            }
        }
        super.hide(item);
        saveState(false);
    }

    @Override
    void unhide(FeedItem item, int index) {
        memory.hidden.remove(item.key);
        super.unhide(item, index);
        saveState(false);
    }

    @Override
    ArrayList<String> allowedReactions(FeedItem item) {
        final ArrayList<String> result = new ArrayList<>();
        final TLRPC.ChatFull full = item.type == FeedItem.POST ? controller().getChatFull(-item.dialogId) : null;
        if (item.type == FeedItem.POST && full == null) return null;
        for (String[] quick : FeedStyle.QUICK) {
            if (full == null || ChatObject.reactionIsAvailable(full, quick[0])) result.add(quick[0]);
        }
        if (result.isEmpty() && full != null && full.available_reactions instanceof TLRPC.TL_chatReactionsSome) {
            for (TLRPC.Reaction reaction : ((TLRPC.TL_chatReactionsSome) full.available_reactions).reactions) {
                if (reaction instanceof TLRPC.TL_reactionEmoji && result.size() < 5) result.add(((TLRPC.TL_reactionEmoji) reaction).emoticon);
            }
        }
        return result;
    }

    @Override
    void react(BaseFragment fragment, FeedItem item, String emoji) {
        final String previous = item.myReaction;
        final String next = FeedStyle.sameEmoji(previous, emoji) ? null : emoji;
        if (item.type == FeedItem.STORY) {
            item.myReaction = next;
            storiesController().setStoryReaction(item.dialogId, item.story, next == null ? null : ReactionsLayoutInBubble.VisibleReaction.fromEmojicon(next));
            updated(item);
            return;
        }
        applyReaction(item, next);
        updated(item);
        final TLRPC.TL_messages_sendReaction req = new TLRPC.TL_messages_sendReaction();
        req.peer = controller().getInputPeer(item.dialogId);
        req.msg_id = item.id;
        if (next != null) {
            final TLRPC.TL_reactionEmoji reaction = new TLRPC.TL_reactionEmoji();
            reaction.emoticon = next;
            req.reaction.add(reaction);
            req.flags |= 1;
        }
        connections().sendRequest(req, (response, error) -> {
            if (response instanceof TLRPC.Updates) {
                controller().processUpdates((TLRPC.Updates) response, false);
            } else {
                AndroidUtilities.runOnUIThread(() -> {
                    if (destroyed || !TextUtils.equals(item.myReaction, next)) return;
                    applyReaction(item, previous);
                    updated(item);
                });
            }
        });
    }

    /** Changes the user's reaction and its counts before the server answers. */
    static void applyReaction(FeedItem item, String emoji) {
        count(item, item.myReaction, -1);
        count(item, emoji, 1);
        item.myReaction = emoji;
    }

    private static void count(FeedItem item, String emoji, int delta) {
        if (emoji == null) return;
        item.reactions = Math.max(0, item.reactions + delta);
        for (int i = 0; i < item.reactionCounts.size(); i++) {
            final TLRPC.ReactionCount count = item.reactionCounts.get(i);
            if (count.reaction instanceof TLRPC.TL_reactionEmoji && FeedStyle.sameEmoji(emoji, ((TLRPC.TL_reactionEmoji) count.reaction).emoticon)) {
                count.count += delta;
                count.chosen = delta > 0;
                if (delta > 0) count.flags |= 1;
                else count.flags &= ~1;
                if (count.count <= 0) item.reactionCounts.remove(i);
                return;
            }
        }
        if (delta <= 0) return;
        final TLRPC.TL_reactionCount count = new TLRPC.TL_reactionCount();
        final TLRPC.TL_reactionEmoji reaction = new TLRPC.TL_reactionEmoji();
        reaction.emoticon = emoji;
        count.reaction = reaction;
        count.count = delta;
        count.chosen = true;
        count.flags |= 1;
        item.reactionCounts.add(count);
    }

    @Override
    void join(BaseFragment fragment, FeedItem item) {
        final long chatId = -item.dialogId;
        if (item.joined || item.joinPending) return;
        setJoined(chatId, true, true);
        controller().addUserToChat(chatId, UserConfig.getInstance(account).getCurrentUser(), 0, null, fragment, false,
            () -> AndroidUtilities.runOnUIThread(() -> setJoined(chatId, true, false)),
            error -> {
                AndroidUtilities.runOnUIThread(() -> setJoined(chatId, false, false));
                return true;
            });
    }

    private void setJoined(long chatId, boolean joined, boolean pending) {
        if (destroyed) return;
        for (int i = 0; i < items.size(); i++) {
            final FeedItem item = items.get(i);
            if (item.dialogId != -chatId) continue;
            item.joined = joined;
            item.joinPending = pending;
            // Some polls are only for those who follow the channel.
            FeedItems.updatePoll(item);
            updated(item);
        }
    }

    // MARK: polls

    /** The app asks for the results of a poll on screen every half a minute, as in the chat. */
    private void watchPoll(FeedItem item) {
        settledPoll = item;
        controller().addToPollsQueue(item.dialogId, item.messages());
        item.message.pollVisibleOnScreen = true;
        checkPoll.run();
    }

    /** A vote sent from the chat does not tell this page how it ended. */
    private void checkPoll() {
        final FeedItem item = settledPoll;
        if (item == null) return;
        final boolean sending = SendMessagesHelper.getInstance(account).isSendingVote(item.message) != null;
        if (item.poll.sending != sending) showPoll(item);
        if (sending) AndroidUtilities.runOnUIThread(checkPoll, 1000);
    }

    private void showPoll(FeedItem item) {
        if (destroyed) return;
        FeedItems.updatePoll(item);
        updated(item);
    }

    @Override
    void vote(FeedItem item, ArrayList<byte[]> options, Utilities.Callback<String> failed) {
        final SendMessagesHelper helper = SendMessagesHelper.getInstance(account);
        if (item.poll == null || helper.isSendingVote(item.message) != null) return;
        final ArrayList<TLRPC.PollAnswer> answers = new ArrayList<>();
        for (TLRPC.PollAnswer answer : ((TLRPC.TL_messageMediaPoll) item.message.messageOwner.media).poll.answers) {
            for (byte[] option : options) {
                if (Arrays.equals(option, answer.option)) answers.add(answer);
            }
        }
        if (answers.size() != options.size()) return;
        helper.sendVote(item.message, answers.isEmpty() ? null : answers, () -> showPoll(item), error -> {
            // What has gone wrong may be that the poll is not what it was: asks for it again.
            item.message.pollLastCheckTime = 0;
            failed.run(error.text);
        });
        showPoll(item);
    }

    /** The same poll may stand in several posts, and each of them is kept for later too. */
    private void updatePolls(long pollId, TLRPC.Poll poll, TLRPC.PollResults results) {
        final ArrayList<Stored> all = new ArrayList<>(pool.values());
        all.addAll(similar.values());
        for (Similar channel : similarChannels.values()) all.addAll(channel.spare);
        final HashSet<TLRPC.Message> done = new HashSet<>();
        for (Stored stored : all) {
            for (TLRPC.Message message : stored.post.messages) updatePoll(message, done, pollId, poll, results);
        }
        for (int i = 0; i < items.size(); i++) {
            final FeedItem item = items.get(i);
            if (item.poll == null) continue;
            updatePoll(item.message.messageOwner, done, pollId, poll, results);
            if (item.message.getPollId() == pollId) showPoll(item);
        }
    }

    private static void updatePoll(TLRPC.Message message, HashSet<TLRPC.Message> done, long pollId, TLRPC.Poll poll, TLRPC.PollResults results) {
        if (!(message.media instanceof TLRPC.TL_messageMediaPoll)) return;
        final TLRPC.TL_messageMediaPoll media = (TLRPC.TL_messageMediaPoll) message.media;
        if (media.poll == null || media.poll.id != pollId || !done.add(message)) return;
        if (poll != null) media.poll = poll;
        MessageObject.updatePollResults(media, results);
    }

    @Override
    void save(FeedItem item) {
        if (item.type != FeedItem.POST || item.noforwards || item.saved) return;
        final int result = SendMessagesHelper.getInstance(account).sendMessage(item.messages(), UserConfig.getInstance(account).getClientUserId(), false, false, true, 0, 0);
        if (result != 0) return;
        item.saved = true;
        FeedCache.remember(memory.saved, item.key);
        updated(item);
    }

    // MARK: updates

    private void updateConnection() {
        // The connection says "waiting" until a request goes out, even with the network back: ask the system too,
        // as the Feed sends nothing while it is offline.
        offline = connections().getConnectionState() == ConnectionsManager.ConnectionStateWaitingForNetwork && !ApplicationLoader.isNetworkOnline();
        if (items.isEmpty() && state != EMPTY) state = offline ? OFFLINE : LOADING;
    }

    private FeedItem find(long dialogId, int id) {
        for (int i = 0; i < items.size(); i++) {
            final FeedItem item = items.get(i);
            if (item.type != FeedItem.POST || item.dialogId != dialogId) continue;
            if (item.id == id) return item;
            if (item.album != null) {
                for (MessageObject message : item.album) {
                    if (message.getId() == id) return item;
                }
            }
        }
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void didReceivedNotification(int id, int account, Object... args) {
        if (destroyed) return;
        if (id == NotificationCenter.appDidLogout) {
            // The session is over: nothing of it stays on the device.
            loggedOut = true;
            cacheLoaded = false;
            memory = new FeedCache.Data();
            pool.clear();
            similar.clear();
            similarChannels.clear();
            contacts.clear();
            contactChannels.clear();
            AndroidUtilities.cancelRunOnUIThread(askContact);
            originals.clear();
            FeedCache.delete(this.account);
        } else if (!cacheLoaded) {
            return;
        } else if (id == NotificationCenter.dialogsNeedReload) {
            final int before = channels.size();
            syncChannels();
            if (channels.size() != before && state == EMPTY) {
                state = LOADING;
                changed();
                loadMore();
            }
            pump();
        } else if (id == NotificationCenter.contactsDidLoad || id == NotificationCenter.blockedUsersDidLoad) {
            final boolean was = contactsReady;
            syncContacts();
            if (!was && contactsReady) askLater(FeedContacts.FIRST_DELAY_MS);
        } else if (id == NotificationCenter.userInfoDidLoad) {
            // The user has opened somebody's profile.
            final long userId = (Long) args[0];
            if (!(args[1] instanceof TLRPC.UserFull) || !ContactsController.getInstance(this.account).contactsDict.containsKey(userId)) return;
            if (memory.contacts.stored(userId, channelOf((TLRPC.UserFull) args[1]), connections().getCurrentTime())) syncContactChannels();
        } else if (id == NotificationCenter.storiesUpdated) {
            syncStories();
        } else if (id == NotificationCenter.didUpdateConnectionState) {
            final boolean was = offline;
            updateConnection();
            if (was == offline) return;
            changed();
            if (offline) return;
            if (ended && items.isEmpty()) begin(false);
            else pump();
            requestRecommendations();
            loadReplies();
        } else if (id == NotificationCenter.channelRecommendationsLoaded) {
            final long seed = -(Long) args[0];
            if (seed != waitingSeed) return;
            AndroidUtilities.cancelRunOnUIThread(seedTimeout);
            waitingSeed = 0;
            final MessagesController.ChannelRecommendations result = controller().getCachedChannelRecommendations(-seed);
            if (result != null) onRecommendations(seed, result);
            requestRecommendations();
        } else if (id == NotificationCenter.chatInfoDidLoad) {
            final TLRPC.ChatFull full = (TLRPC.ChatFull) args[0];
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).dialogId == -full.id) updated(items.get(i));
            }
        } else if (id == NotificationCenter.didReceiveNewMessages) {
            final long dialogId = (Long) args[0];
            if ((Boolean) args[2] || !channels.containsKey(-dialogId)) return;
            final HashSet<Long> posts = new HashSet<>();
            for (MessageObject message : (ArrayList<MessageObject>) args[1]) {
                if (!FeedItems.isShowable(this.account, message.messageOwner)) continue;
                posts.add(message.messageOwner.grouped_id != 0 ? message.messageOwner.grouped_id : message.getId());
            }
            if (posts.isEmpty()) return;
            newPosts += posts.size();
            if (listener != null) listener.onNewPosts(newPosts);
        } else if (id == NotificationCenter.messagesDeleted) {
            if ((Boolean) args[2]) return;
            final long channelId = (Long) args[1];
            for (FeedItem item : items) {
                // The original of a reply is gone, and its card with it.
                if (item.reply == null || item.reply.dialogId != -channelId || !((ArrayList<Integer>) args[0]).contains(item.reply.id)) continue;
                originals.put(FeedItem.keyOf(item.reply.dialogId, item.reply.id), null);
                item.reply.state = FeedReply.GONE;
                updated(item);
            }
            boolean removed = false;
            pool.values().removeIf(stored -> isGone(stored, channelId, (ArrayList<Integer>) args[0]));
            similar.values().removeIf(stored -> isGone(stored, channelId, (ArrayList<Integer>) args[0]));
            for (Integer messageId : (ArrayList<Integer>) args[0]) {
                final FeedItem item = find(-channelId, messageId);
                if (item == null) continue;
                items.remove(item);
                removed = true;
            }
            if (removed) changed();
        } else if (id == NotificationCenter.didUpdateReactions) {
            final FeedItem item = find((Long) args[0], (Integer) args[1]);
            if (item == null) return;
            final TLRPC.MessageReactions reactions = (TLRPC.MessageReactions) args[2];
            // A "min" update has the counts but not which reaction is the user's.
            final String mine = item.myReaction;
            if (reactions == null || reactions instanceof TLRPC.TL_messageReactions && !reactions.min) item.message.messageOwner.reactions = (TLRPC.TL_messageReactions) reactions;
            FeedItems.setReactions(item, reactions);
            if (reactions != null && reactions.min) item.myReaction = mine;
            updated(item);
        } else if (id == NotificationCenter.didUpdatePollResults) {
            updatePolls((Long) args[0], (TLRPC.Poll) args[1], (TLRPC.PollResults) args[2]);
        } else if (id == NotificationCenter.didUpdateMessagesViews) {
            updateViews((LongSparseArray<SparseIntArray>) args[0], (LongSparseArray<SparseIntArray>) args[1], (LongSparseArray<SparseArray<TLRPC.MessageReplies>>) args[2]);
        }
    }

    private static boolean isGone(Stored stored, long channelId, ArrayList<Integer> deleted) {
        if (stored.plan.channel != channelId) return false;
        for (TLRPC.Message message : stored.post.messages) {
            if (deleted.contains(message.id)) return true;
        }
        return false;
    }

    private void updateViews(LongSparseArray<SparseIntArray> views, LongSparseArray<SparseIntArray> forwards, LongSparseArray<SparseArray<TLRPC.MessageReplies>> replies) {
        for (int i = 0; i < items.size(); i++) {
            final FeedItem item = items.get(i);
            if (item.type != FeedItem.POST) continue;
            final SparseIntArray itemViews = views == null ? null : views.get(item.dialogId);
            final SparseIntArray itemForwards = forwards == null ? null : forwards.get(item.dialogId);
            final SparseArray<TLRPC.MessageReplies> itemReplies = replies == null ? null : replies.get(item.dialogId);
            boolean changed = false;
            if (itemViews != null && itemViews.get(item.id) > item.views) {
                item.message.messageOwner.views = item.views = itemViews.get(item.id);
                changed = true;
            }
            if (itemForwards != null && itemForwards.get(item.id) > item.shares) {
                item.message.messageOwner.forwards = item.shares = itemForwards.get(item.id);
                changed = true;
            }
            final TLRPC.MessageReplies update = itemReplies == null ? null : itemReplies.get(item.id);
            if (update != null && update.comments && update.replies != item.comments) {
                item.comments = update.replies;
                changed = true;
            }
            if (changed) updated(item);
        }
    }
}
