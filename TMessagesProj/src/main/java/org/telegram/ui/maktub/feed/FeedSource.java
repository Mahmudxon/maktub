package org.telegram.ui.maktub.feed;

import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.BaseFragment;

import java.util.ArrayList;

/** Where pages come from. Everything runs on the UI thread. */
abstract class FeedSource {

    static final int LOADING = 0;
    static final int READY = 1;
    /** Nothing to show: no channels, or no posts in them. */
    static final int EMPTY = 2;
    static final int OFFLINE = 3;
    static final int ERROR = 4;

    interface Listener {
        /** Pages were added, removed or replaced. */
        void onItemsChanged();

        void onItemUpdated(FeedItem item);

        void onNewPosts(int count);
    }

    final ArrayList<FeedItem> items = new ArrayList<>();
    int state = LOADING;
    /** No connection right now, though there are pages to look at. */
    boolean offline;
    boolean refreshing;
    /** The items are a new plan: it is looked at from its top. The screen takes the flag back. */
    boolean restarted;
    /** Key of the page to open at, when the app died soon after it was left. */
    String restoreKey;
    protected Listener listener;

    void setListener(Listener listener) {
        this.listener = listener;
    }

    abstract void start();

    abstract void destroy();

    abstract void loadMore();

    /** The user has come to the Feed from another tab: a new plan, at once, from what is at hand. */
    void enter() {
    }

    /** A new plan with the newest posts in it. */
    abstract void refresh();

    /** After the end of the feed: once more from the top. */
    abstract void showSeen();

    /** The page has settled on screen. */
    abstract void onSettled(FeedItem item);

    /** The user has got to this page, though it may not have settled yet: from here up nothing may move. */
    void onReached(FeedItem item) {
    }

    /** Whether the Feed itself is on screen, with nothing over it. */
    void setOpen(boolean open) {
    }

    /** The page is no longer looked at: the user scrolled on, or the Feed was covered, closed or sent to the background. */
    void onLeft() {
    }

    abstract void react(BaseFragment fragment, FeedItem item, String emoji);

    abstract void join(BaseFragment fragment, FeedItem item);

    /** Votes for these answers, or takes the vote back when there are none. {@code failed} gets the server's words. */
    abstract void vote(FeedItem item, ArrayList<byte[]> options, Utilities.Callback<String> failed);

    /** Copies the post to Saved Messages. */
    abstract void save(FeedItem item);

    void hide(FeedItem item) {
        items.remove(item);
        changed();
    }

    /** Takes back {@link #hide}. */
    void unhide(FeedItem item, int index) {
        items.add(Math.max(0, Math.min(items.size(), index)), item);
        changed();
    }

    /** Quick reactions the channel allows, in the design's order; null while unknown. */
    ArrayList<String> allowedReactions(FeedItem item) {
        return null;
    }

    /** {@code left}: for another tab, so there is no page to come back to. */
    void saveState(boolean left) {
    }

    boolean isSample() {
        return false;
    }

    protected void changed() {
        if (listener != null) listener.onItemsChanged();
    }

    protected void updated(FeedItem item) {
        if (listener != null) listener.onItemUpdated(item);
    }
}
