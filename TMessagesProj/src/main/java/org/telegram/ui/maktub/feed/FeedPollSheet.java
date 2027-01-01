package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.SystemClock;
import android.widget.FrameLayout;

import androidx.core.widget.NestedScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.util.ArrayList;

/** All of a poll that has no room on its page. */
@SuppressLint("ViewConstructor")
final class FeedPollSheet extends BottomSheet {

    interface Delegate {
        void onVote(FeedItem item, ArrayList<byte[]> options);

        void onPoll(FeedItem item, int action);
    }

    private static final int SIDE = 20;

    final FeedItem item;
    private final FeedPollView poll;
    private FeedPoll shown;
    private int shownWidth;
    private long movedAt;
    private boolean opened;

    FeedPollSheet(Context context, int account, FeedItem item, Theme.ResourcesProvider colors, Delegate delegate) {
        super(context, false, colors);
        this.item = item;
        fixNavigationBarKey(Theme.key_dialogBackground);
        setApplyBottomPadding(false);
        poll = new FeedPollView(context, account, true, new FeedPollView.Host() {
            @Override
            public boolean isFree() {
                return true;
            }

            @Override
            public boolean isStill() {
                return opened && containerView.getTranslationY() == 0 && SystemClock.uptimeMillis() - movedAt >= FeedPollRules.STILL_MS;
            }

            @Override
            public void onVote(ArrayList<byte[]> options) {
                delegate.onVote(item, options);
            }

            @Override
            public void onAction(int action) {
                if (action == FeedPollRules.OPEN) dismiss();
                delegate.onPoll(item, action);
            }

            @Override
            public void onDoubleTap(float x, float y) {
            }
        });
        final FrameLayout holder = new FrameLayout(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                fit(MeasureSpec.getSize(widthMeasureSpec) - dp(2 * SIDE));
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        holder.setClipChildren(false);
        holder.addView(poll, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, SIDE, 16, SIDE, 20));
        final NestedScrollView scroll = new NestedScrollView(context) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                // A strip of the page stays in sight, and the clock free.
                final int most = MeasureSpec.getSize(heightMeasureSpec) - AndroidUtilities.statusBarHeight - dp(32);
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(Math.max(0, most), MeasureSpec.AT_MOST));
            }
        };
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (view, x, y, oldX, oldY) -> movedAt = SystemClock.uptimeMillis());
        scroll.addView(holder);
        setCustomView(scroll);
        setDelegate(new BottomSheetDelegate() {
            @Override
            public void onOpenAnimationEnd() {
                opened = true;
                movedAt = SystemClock.uptimeMillis();
            }
        });
        poll.setRunning(true);
    }

    private void fit(int width) {
        if (item.poll == null || width <= 0 || item.poll == shown && width == shownWidth) return;
        poll.fit(item, width, Integer.MAX_VALUE, Integer.MAX_VALUE, shown != null);
        shown = item.poll;
        shownWidth = width;
    }

    /** The poll has changed, here or elsewhere. */
    void update() {
        if (item.poll == null) {
            dismiss();
            return;
        }
        fit(shownWidth);
        poll.refresh();
        poll.requestLayout();
    }

    @Override
    public void dismissInternal() {
        super.dismissInternal();
        poll.unbind();
    }
}
