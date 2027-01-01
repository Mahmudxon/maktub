package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FlagSecureReason;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.ads.FeedAd;
import org.telegram.messenger.ads.FeedAds;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.Bulletin;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.MainTabsActivity;
import org.telegram.ui.maktub.tablet.MaktubTablet;
import org.telegram.ui.Stories.DarkThemeResourceProvider;
import org.telegram.ui.Stories.StoryViewer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * The Feed tab: full-screen pages with posts of the user's channels, contacts' stories, similar channels and ads
 * in between, one page per swipe. Its pages come from a {@link FeedSource}; ads are placed here, so nothing about
 * the user or the posts can reach the ad layer.
 */
public class FeedActivity extends BaseFragment implements MainTabsActivity.TabFragmentDelegate, FeedSource.Listener,
    FeedPager.Delegate, FeedPostPage.Delegate, FeedStatePage.Delegate {

    interface SourceFactory {
        FeedSource create(int account);
    }

    /** Set only by the debug build's sample screen. */
    static SourceFactory sourceFactory;
    /** The sample screen can open at any page. */
    int startPage;

    private static final int PAGE_POST = 0, PAGE_AD = 1, PAGE_STATE = 2;
    /** Ask for more when this few pages are left. */
    private static final int LOAD_AHEAD = 6;
    /** Sound is a choice for this visit, not for ever: the next start is quiet again. */
    private static boolean muted = true;

    private FeedSource source;
    private FeedActions actions;
    private FrameLayout root;
    private FeedPager pager;
    private FeedStatePage statePage;
    private TextView notice;
    private FlagSecureReason secure;
    private final ArrayList<FeedItem> pages = new ArrayList<>();
    /** Ads by the key of the page each one follows. */
    private final HashMap<String, FeedItem> ads = new HashMap<>();
    /** How many posts must stand before the next ad; drawn anew after each ad and for each new plan. */
    private int adGap = FeedMixer.nextAdGap(Utilities.random, 0);
    private int adNumber, newPosts, insetTop, insetBottom;
    private boolean started, resumed, visible, covered, restored;
    /** The Feed has begun to slide away: until it is back in place nothing plays and the consent form must not open. */
    private boolean leaving;
    private String noticeText;
    /** The post the last hidden ad stood behind. */
    private String hiddenAdKey;

    @Override
    public boolean onFragmentCreate() {
        source = sourceFactory != null ? sourceFactory.create(currentAccount) : new TelegramFeedSource(currentAccount);
        source.setListener(this);
        actions = new FeedActions(this, source);
        return super.onFragmentCreate();
    }

    @Override
    public ActionBar createActionBar(Context context) {
        return null;
    }

    @Override
    public boolean hasOwnBackground() {
        return true;
    }

    @Override
    public boolean isLightStatusBar() {
        return false;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public boolean drawEdgeNavigationBar() {
        return false;
    }

    @Override
    public View createView(Context context) {
        // The view is built again when the theme changes: the new pager opens on the same page.
        final FeedItem shown = pager == null ? null : pager.getCurrentItem();
        if (pager != null) pager.release();
        if (secure != null) secure.detach();
        root = new FrameLayout(context);
        root.setBackgroundColor(FeedStyle.BACKGROUND);
        pager = new FeedPager(context, this);
        root.addView(pager, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        statePage = new FeedStatePage(context, this);
        root.addView(statePage, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        notice = new TextView(context);
        noticeText = null;
        notice.setTypeface(FeedStyle.semibold());
        notice.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        notice.setGravity(Gravity.CENTER);
        notice.setPadding(dp(16), 0, dp(18), 0);
        notice.setCompoundDrawablePadding(dp(6));
        notice.setVisibility(View.GONE);
        notice.setOnClickListener(v -> {
            if (newPosts > 0) refresh();
        });
        ScaleStateListAnimator.apply(notice);
        root.addView(notice, LayoutHelper.createFrame(LayoutHelper.WRAP_CONTENT, 40, Gravity.TOP | Gravity.CENTER_HORIZONTAL));

        ViewCompat.setOnApplyWindowInsetsListener(root, this::onInsetsInternal);
        layoutInsets();
        Bulletin.addDelegate(root, new Bulletin.Delegate() {
            @Override
            public int getBottomOffset(int tag) {
                return insetBottom;
            }
        });
        if (getParentActivity() != null) {
            secure = new FlagSecureReason(getParentActivity().getWindow(), () -> pager != null && pager.isProtectedShown());
        }
        fragmentView = root;
        show();
        if (shown != null) pager.jumpTo(Math.max(0, pager.indexOf(shown.key)));
        updateActive();
        return fragmentView;
    }

    /** The navigation layout puts this in place of any listener of the fragment's own view. */
    @Override
    public WindowInsetsCompat onInsetsInternal(@NonNull View view, @NonNull WindowInsetsCompat insets) {
        final Insets system = AndroidUtilities.getDefaultWindowInsets(insets, false);
        insetTop = system.top;
        // Beside a rail there is no bar under the page.
        insetBottom = system.bottom + (MaktubTablet.railWidth() > 0 ? 0 : dp(DialogsActivity.MAIN_TABS_HEIGHT_WITH_MARGINS));
        final Insets gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures());
        if (pager != null) pager.setGestureInsets(gestures.left, gestures.right);
        layoutInsets();
        super.onInsetsInternal(view, insets);
        return insets;
    }

    private void layoutInsets() {
        if (pager == null) return;
        pager.setInsets(insetTop, insetBottom);
        statePage.setInsets(insetTop, insetBottom);
        placeNotice();
    }

    // MARK: life

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        leaving = false;
        FeedStyle.updateSystemBars();
        updateActive();
    }

    @Override
    public void onPause() {
        super.onPause();
        resumed = false;
        updateActive();
        if (started) source.saveState(isLeftForAnotherTab());
    }

    /** Under a chat or in the background the Feed is still the chosen tab. */
    private boolean isLeftForAnotherTab() {
        final List<BaseFragment> stack = getParentLayout() == null ? null : getParentLayout().getFragmentStack();
        if (stack == null) return false;
        for (BaseFragment fragment : stack) {
            if (fragment instanceof MainTabsActivity) return ((MainTabsActivity) fragment).getCurrentVisibleFragment() != this;
        }
        return false;
    }

    /** Only another tab leads here, not the way back from a chat or from outside the app: that is a new visit. */
    @Override
    public void onParentTabAppear() {
        if (started) source.enter();
    }

    @Override
    public void onBecomeFullyVisible() {
        super.onBecomeFullyVisible();
        visible = true;
        leaving = false;
        updateActive();
    }

    @Override
    public void onBecomeFullyHidden() {
        super.onBecomeFullyHidden();
        visible = false;
        updateActive();
    }

    @Override
    public void onTransitionAnimationStart(boolean isOpen, boolean backward) {
        super.onTransitionAnimationStart(isOpen, backward);
        if (isOpen) return;
        leaving = true;
        updateActive();
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        super.onTransitionAnimationEnd(isOpen, backward);
        // Closed: onBecomeFullyHidden is still to come, possibly later. Open: a swipe that was given up.
        if (!isOpen) return;
        leaving = false;
        updateActive();
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        if (secure != null) secure.detach();
        if (pager != null) pager.release();
        source.setListener(null);
        source.destroy();
        for (FeedItem ad : ads.values()) ad.ad.destroy();
        ads.clear();
        if (root != null) Bulletin.removeDelegate(root);
    }

    private void updateActive() {
        final boolean active = resumed && visible;
        // The tab next door creates this one early: nothing is loaded until it is looked at.
        if (active && !started) {
            started = true;
            source.start();
        }
        // What plays stops as soon as the Feed starts to slide away.
        if (pager != null) pager.setActive(active && !covered && !leaving);
        if (!active || covered) actions.cancelDiscussion();
        // A story counts as viewed a moment after its page settles: not when nobody looks at it any more.
        if (!active || covered) source.onLeft();
        if (started) source.setOpen(active && !covered && !leaving);
        if (secure != null) {
            if (active) secure.attach();
            else secure.detach();
        }
        // The consent form may only open over the Feed itself.
        if (active && !covered && !leaving) FeedAds.getInstance().preload(getParentActivity());
        else FeedAds.getInstance().pause();
    }

    // MARK: pages

    @Override
    public void onItemsChanged() {
        show();
    }

    private void show() {
        if (pager == null) return;
        if (source.restarted && !source.items.isEmpty()) {
            source.restarted = false;
            restored = true;
            // The ads stood between other posts: in the new order they could meet.
            final ArrayList<FeedItem> old = new ArrayList<>(ads.values());
            ads.clear();
            hiddenAdKey = null;
            adGap = FeedMixer.nextAdGap(Utilities.random, adGap);
            // The pager forgets its place first: in the new plan the user has not been anywhere yet.
            pages.clear();
            pager.setItems(pages);
            showPages();
            for (FeedItem ad : old) ad.ad.destroy();
            pager.jumpTo(0);
        } else {
            showPages();
        }
        if (!restored && !pages.isEmpty()) {
            restored = true;
            final int index = source.restoreKey == null ? -1 : pager.indexOf(source.restoreKey);
            if (index > 0) pager.jumpTo(index);
            else if (startPage > 0) pager.jumpTo(startPage);
        }
        final boolean empty = pages.isEmpty();
        pager.setVisibility(empty ? View.INVISIBLE : View.VISIBLE);
        statePage.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) statePage.show(source.state == FeedSource.READY ? FeedSource.LOADING : source.state);
        pager.setRefreshing(source.refreshing);
        updateNotice();
        if (secure != null) secure.invalidate();
    }

    /** Shows the source's items with each ad after the post it was put behind. */
    private void showPages() {
        pages.clear();
        final HashSet<String> used = new HashSet<>();
        final ArrayList<FeedItem> items = source.items;
        for (int i = 0; i < items.size(); i++) {
            final FeedItem item = items.get(i);
            pages.add(item);
            final FeedItem ad = i + 1 < items.size() ? ads.get(item.key) : null;
            if (ad != null) {
                used.add(item.key);
                pages.add(ad);
            }
        }
        final ArrayList<FeedItem> unused = new ArrayList<>();
        for (String key : new ArrayList<>(ads.keySet())) {
            if (!used.contains(key)) unused.add(ads.remove(key));
        }
        // The pager lets go of its pages first: a card must not hold a destroyed ad.
        pager.setItems(pages);
        for (FeedItem ad : unused) ad.ad.destroy();
    }

    /** Puts a ready ad ahead of the reader, if one is due. */
    private void addAd() {
        final boolean[] organic = new boolean[pages.size()], isAd = new boolean[pages.size()];
        for (int i = 0; i < organic.length; i++) {
            organic[i] = pages.get(i).isOrganic();
            isAd[i] = pages.get(i).type == FeedItem.AD;
            // A hidden ad still counts, or the next one would take its place at once.
            if (pages.get(i).key.equals(hiddenAdKey)) {
                organic[i] = false;
                isAd[i] = true;
            }
        }
        final int at = FeedMixer.adPosition(organic, isAd, pager.getCurrent(), adGap);
        if (at <= 0) return;
        final FeedAd ad = FeedAds.getInstance().poll();
        if (ad == null) return;
        final FeedItem page = new FeedItem(FeedItem.AD, "ad_" + adNumber++);
        page.ad = ad;
        ads.put(pages.get(at - 1).key, page);
        adGap = FeedMixer.nextAdGap(Utilities.random, adGap);
        showPages();
    }

    /** The user hid this ad: move on, then drop its page. */
    private void hideAd(FeedItem page) {
        pager.leave(page, () -> {
            for (String key : new ArrayList<>(ads.keySet())) {
                if (ads.get(key) != page) continue;
                ads.remove(key);
                hiddenAdKey = key;
                showPages();
                page.ad.destroy();
            }
        });
    }

    @Override
    public void onItemUpdated(FeedItem item) {
        if (pager != null) pager.update(item);
        actions.onItemUpdated(item);
    }

    @Override
    public void onNewPosts(int count) {
        newPosts = count;
        updateNotice();
    }

    @Override
    public int typeOf(FeedItem item) {
        return item.type == FeedItem.AD ? PAGE_AD : item.type == FeedItem.END ? PAGE_STATE : PAGE_POST;
    }

    @Override
    public FeedPage createPage(int type) {
        final Context context = root.getContext();
        if (type == PAGE_AD) return new FeedAdPage(context, this::hideAd);
        if (type == PAGE_STATE) return new FeedStatePage(context, this);
        return new FeedPostPage(context, currentAccount, this);
    }

    @Override
    public void onPageSettled(int index, FeedItem item) {
        source.onSettled(item);
        root.setKeepScreenOn(item.hasVideo());
        if (index >= pages.size() - LOAD_AHEAD) source.loadMore();
        addAd();
        updateNotice();
    }

    @Override
    public void onPageChanged(int index) {
        source.onLeft();
        if (index < pages.size()) source.onReached(pages.get(index));
        actions.cancelDiscussion();
        updateNotice();
    }

    @Override
    public void onProtectedShown() {
        if (secure != null) secure.invalidate();
    }

    @Override
    public void onPulled() {
        source.refresh();
    }

    private void refresh() {
        newPosts = 0;
        updateNotice();
        pager.jumpTo(0);
        source.refresh();
    }

    // MARK: the notice under the header

    private void updateNotice() {
        if (notice == null) return;
        final boolean fresh = newPosts > 0 && !source.refreshing;
        final String text = pages.isEmpty() ? null : source.offline ? getString(R.string.MaktubFeedOfflineChip) : fresh ? formatString(R.string.MaktubFeedNewPosts, newPosts) : null;
        // On a page with its own header lines the notice waits below them, and only near the top of the feed.
        final boolean show = text != null && (source.offline || pager.getCurrent() <= 1);
        if (show && !text.equals(noticeText)) {
            noticeText = text;
            final boolean light = !source.offline;
            notice.setText(text);
            notice.setTextColor(light ? 0xFF0B1B33 : FeedStyle.TEXT);
            notice.setBackground(light ? FeedStyle.pressable(FeedStyle.round(0xFFFFFFFF, 20), 0x22000000, 20) : FeedStyle.glass(20));
            FeedStyle.IconDrawable up = null;
            if (light) {
                up = new FeedStyle.IconDrawable(FeedStyle.UP, 0xFF0B1B33, false);
                up.setBounds(0, 0, dp(18), dp(18));
            }
            notice.setCompoundDrawables(up, null, null, null);
        }
        if (show == (notice.getTag() != null)) return;
        notice.setTag(show ? 1 : null);
        notice.animate().cancel();
        if (FeedStyle.reducedMotion()) {
            notice.setAlpha(1f);
            notice.setVisibility(show ? View.VISIBLE : View.GONE);
            return;
        }
        if (show) {
            notice.setAlpha(0f);
            notice.setScaleX(0.8f);
            notice.setScaleY(0.8f);
            notice.setVisibility(View.VISIBLE);
        }
        notice.animate().alpha(show ? 1f : 0f).scaleX(show ? 1f : 0.8f).scaleY(show ? 1f : 0.8f).setDuration(220)
            .withEndAction(() -> notice.setVisibility(show ? View.VISIBLE : View.GONE)).start();
    }

    private void placeNotice() {
        ((FrameLayout.LayoutParams) notice.getLayoutParams()).topMargin = insetTop + dp(100);
        notice.requestLayout();
    }

    // MARK: the tab

    @Override
    public boolean canParentTabsSlide(MotionEvent event, boolean forward) {
        return pager != null && (pages.isEmpty() || pager.canTabsSlide(event));
    }

    /** A swipe over an album that begins low, on the bar, must not leave the Feed either. */
    @Override
    public boolean canParentTabsDrag() {
        return pager == null || pages.isEmpty() || pager.getStops() <= 1;
    }

    @Override
    public void onParentScrollToTop() {
        if (pager == null || pages.isEmpty()) return;
        if (newPosts > 0 || pager.getCurrent() == 0) refresh();
        else pager.smoothTo(0);
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        final FeedPage page = pager == null ? null : pager.getCurrentPage();
        if (page instanceof FeedPostPage && ((FeedPostPage) page).isPickerOpen()) {
            if (invoked) ((FeedPostPage) page).closePicker();
            return false;
        }
        return super.onBackPressed(invoked);
    }

    // MARK: actions of a page

    @Override
    public void onOpen(FeedPostPage page, FeedItem item) {
        if (item.type == FeedItem.STORY) openStory(item);
        else actions.openPost(item.dialogId, item.shownId());
    }

    @Override
    public void onOpenReply(FeedItem item) {
        actions.openPost(item.reply.dialogId, item.reply.id);
    }

    @Override
    public void onComments(FeedPostPage page, FeedItem item) {
        if (item.type == FeedItem.STORY) openStory(item);
        else actions.openDiscussion(item, page::setCommentsLoading);
    }

    private void openStory(FeedItem item) {
        if (item.story == null || getParentActivity() == null) return;
        covered = true;
        updateActive();
        final StoryViewer viewer = getOrCreateStoryViewer();
        viewer.setOnCloseListener(() -> {
            covered = false;
            updateActive();
        });
        viewer.open(currentAccount, getParentActivity(), item.story, new ArrayList<>(Collections.singletonList(item.dialogId)), 0, null, item.peerStories,
            (dialogId, messageId, storyId, type, holder) -> false, false);
    }

    @Override
    public void onOpenAuthor(FeedItem item) {
        actions.openAuthor(item);
    }

    @Override
    public void onReact(FeedItem item, String emoji) {
        source.react(this, item, emoji);
    }

    @Override
    public List<String> allowedReactions(FeedItem item) {
        return source.allowedReactions(item);
    }

    @Override
    public void onShare(FeedItem item) {
        actions.share(item);
    }

    @Override
    public void onSave(FeedItem item) {
        actions.save(item);
    }

    @Override
    public void onMore(FeedItem item, View anchor) {
        actions.more(item, anchor, this::hide);
    }

    private void hide(FeedItem item) {
        final int index = source.items.indexOf(item);
        if (index < 0) return;
        pager.leave(item, () -> {
            source.hide(item);
            BulletinFactory.of(root, new DarkThemeResourceProvider())
                .createSimpleBulletin(R.raw.contact_check, getString(R.string.MaktubFeedHidden), getString(R.string.MaktubFeedUndo), () -> {
                    source.unhide(item, index);
                    final int at = pager.indexOf(item.key);
                    if (at >= 0) pager.smoothTo(at);
                }).show();
        });
    }

    @Override
    public void onJoin(FeedItem item) {
        source.join(this, item);
    }

    @Override
    public void onOpenLink(FeedItem item) {
        actions.openLink(item);
    }

    @Override
    public boolean isMuted() {
        return muted;
    }

    @Override
    public void setMuted(boolean value) {
        muted = value;
    }

    @Override
    public void onVote(FeedItem item, ArrayList<byte[]> options) {
        actions.vote(item, options);
    }

    @Override
    public void onPoll(FeedItem item, int action) {
        actions.onPoll(item, action);
    }

    /** The volume key itself still goes to the system, which raises the volume as always. */
    public void onVolumeUp() {
        if (!resumed || !visible || covered || leaving || pager == null) return;
        final FeedPage page = pager.getCurrentPage();
        if (page instanceof FeedPostPage) ((FeedPostPage) page).onVolumeUp();
    }

    @Override
    public void onNextTrack(FeedItem item, int index) {
        pager.showPicture(item, index);
    }

    // MARK: actions of a state

    @Override
    public void onFindChannels() {
        if (source.isSample()) return;
        final Bundle args = new Bundle();
        final DialogsActivity search = new DialogsActivity(args);
        search.setSearchString("");
        presentFragment(search);
    }

    @Override
    public void onRetry() {
        source.refresh();
    }

    @Override
    public void onShowSeen() {
        pager.jumpTo(0);
        source.showSeen();
    }

    @Override
    public void onBackToTop() {
        pager.smoothTo(0);
    }
}
