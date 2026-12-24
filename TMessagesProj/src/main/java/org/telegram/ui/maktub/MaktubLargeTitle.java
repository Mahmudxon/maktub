package org.telegram.ui.maktub;

import androidx.annotation.Nullable;
import android.widget.FrameLayout;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Rect;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.SimpleActionBar;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SectionsScrollView;

/**
 * The large title of One UI and HyperOS under (One UI: in) the simple header; it folds into the small one as the content
 * scrolls. Its place is kept before the first row of the list, not in the list's padding, so scrolling to a row folds it.
 * A screen turns it on with {@link SimpleActionBar#setLargeTitle}, {@link org.telegram.ui.ActionBar.BaseFragment} attaches the list.
 */
public class MaktubLargeTitle extends LinearLayout {

    private final SimpleActionBar bar;
    private final TextView titleView, subtitleView;
    private RecyclerListView listView;
    private SectionsScrollView scrollView;
    private int appliedExtra = -1, scrollViewPadding;
    private boolean resizing, atTop = true;
    private Runnable onShift;

    /** Whether the current skin has the large title on a screen; {@code oneUi}: its One UI board shows it too, not only the HyperOS one. */
    public static boolean isAvailable(boolean oneUi) {
        return MaktubSkin.isHyperOs() || oneUi && MaktubSkin.isOneUi();
    }

    /** For a screen with a header of its own, which moves its content itself: {@link #place} and {@link #setProgress}. HyperOS only, else null. */
    @Nullable
    public static MaktubLargeTitle createSeparate(Context context, CharSequence title, int titleColor, int subtitleColor) {
        if (!MaktubSkin.isHyperOs()) {
            return null;
        }
        final MaktubLargeTitle view = new MaktubLargeTitle(context, null);
        view.setTitle(title);
        view.setColors(titleColor, subtitleColor);
        return view;
    }

    public MaktubLargeTitle(Context context, @Nullable SimpleActionBar bar) {
        super(context);
        this.bar = bar;
        final boolean oneUi = MaktubSkin.isOneUi();
        final int start = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
        setOrientation(VERTICAL);
        setGravity(oneUi ? Gravity.CENTER : Gravity.TOP | start);
        final int side = dp(oneUi ? 32 : 28);
        setPadding(side, 0, side, 0);

        titleView = new TextView(context) {
            private final TextPaint measurePaint = new TextPaint();

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                // a long title gets smaller, then One UI wraps it and HyperOS cuts it
                final int width = MeasureSpec.getSize(widthMeasureSpec), largest = dp(MaktubTokens.textLargeTitle()), smallest = dp(24);
                measurePaint.set(getPaint());
                measurePaint.setTextSize(largest);
                final float textWidth = measurePaint.measureText(getText().toString());
                final float size = textWidth <= width ? largest : Math.max(oneUi ? dp(28) : smallest, (float) Math.floor(largest * width / textWidth) - 1);
                super.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
                super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            }
        };
        titleView.setTypeface(MaktubFonts.weight(oneUi ? 700 : 500));
        titleView.setLetterSpacing(-0.012f);
        titleView.setGravity(oneUi ? Gravity.CENTER : start);
        titleView.setMaxLines(oneUi ? 2 : 1);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        addView(titleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        subtitleView = new TextView(context);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, oneUi ? 15 : 14);
        subtitleView.setTypeface(MaktubFonts.weight(oneUi ? 600 : 400));
        subtitleView.setIncludeFontPadding(false);
        subtitleView.setSingleLine();
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        subtitleView.setGravity(oneUi ? Gravity.CENTER : start);
        subtitleView.setVisibility(GONE);
        addView(subtitleView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0, oneUi ? 4 : 2, 0, 0));
    }

    public void setTitle(CharSequence title) {
        titleView.setText(title);
    }

    public void setSubtitle(CharSequence subtitle) {
        if (TextUtils.equals(subtitleView.getText(), subtitle == null ? "" : subtitle)) {
            return;
        }
        subtitleView.setText(subtitle);
        subtitleView.setVisibility(TextUtils.isEmpty(subtitle) ? GONE : VISIBLE);
        (bar != null ? bar : this).requestLayout();
    }

    /** Puts the separate title under a header that ends there, px. Before its parent measures it. */
    public void place(int headerBottom) {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) getLayoutParams();
        lp.topMargin = headerBottom - dp(5);
        lp.height = Math.max(0, getExtra());
    }

    /** The separate title: 0 open, 1 folded. */
    public void setProgress(float progress) {
        final float alpha = getExtra() <= 0 ? 0f : Math.max(0f, 1f - progress * 1.8f);
        setAlpha(alpha);
        setVisibility(alpha > 0 ? VISIBLE : INVISIBLE);
        setTranslationY(-getExtra() * progress * 0.6f);
    }

    /** How visible the small title of the header is then. */
    public static float getSmallTitleAlpha(float progress) {
        return Math.max(0f, Math.min(1f, (progress - 0.55f) / 0.45f));
    }

    /** The content follows the title with {@link SimpleActionBar#getLargeTitleShift}. */
    public void setOnShift(Runnable listener) {
        onShift = listener;
    }

    public void notifyShift() {
        if (onShift != null) {
            onShift.run();
        }
    }

    public void setColors(int titleColor, int subtitleColor) {
        titleView.setTextColor(titleColor);
        subtitleView.setTextColor(subtitleColor);
    }

    /** The height of the open header below the small one, px; none where the window is too low for it (landscape). */
    public int getExtra() {
        final boolean oneUi = MaktubSkin.isOneUi();
        if (AndroidUtilities.displaySize.y < dp(oneUi ? 560 : 420)) {
            return 0;
        }
        return dp(oneUi ? 168 : subtitleView.getVisibility() == VISIBLE ? 71 : 50);
    }

    /** One UI: how far under the small header's row the buttons of the open one stand, px. */
    public int getButtonsShift(int rowHeight) {
        return MaktubSkin.isOneUi() && getExtra() > 0 ? rowHeight / 2 + getExtra() - dp(30) : 0;
    }

    /** The place of this view under the top of the header's row: {top, height}, px. */
    public int getTopInRow(int rowHeight) {
        return MaktubSkin.isOneUi() ? 0 : rowHeight - dp(5);
    }

    public int getHeightInRow(int rowHeight) {
        return MaktubSkin.isOneUi() ? rowHeight + getExtra() - dp(52) : getExtra();
    }

    /* The content */

    public void attach(RecyclerListView list, SectionsScrollView scroll) {
        listView = list;
        scrollView = scroll;
        if (list != null) {
            list.addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override
                public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                    if (((RecyclerView.LayoutParams) view.getLayoutParams()).getViewLayoutPosition() == 0) {
                        outRect.top = getSpace();
                    }
                }
            });
            list.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    updateProgress();
                }

                @Override
                public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        snap();
                    }
                }
            });
            list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateProgress());
        } else if (scroll != null) {
            scrollViewPadding = scroll.getContentPaddingTop();
            scroll.onScroll(this::updateProgress);
            scroll.setOnScrollStopped(this::snap);
        }
        appliedExtra = -1; // measured before there was content to move
        onSizeChanged();
    }

    private int getSpace() {
        return Math.round(getExtra() * (1f - bar.getSearchFactor()));
    }

    /** The height of the open header may have changed: a rotation, a subtitle, the search opening. */
    public void onSizeChanged() {
        final int space = getSpace();
        if (appliedExtra == space) {
            return;
        }
        appliedExtra = space;
        if (listView != null) {
            resizing = true;
            final RecyclerListView list = listView;
            list.post(() -> {
                resizing = false;
                list.invalidateItemDecorations();
                if (atTop && list.getLayoutManager() instanceof LinearLayoutManager) {
                    // the list would keep its first row in place and the title half folded
                    ((LinearLayoutManager) list.getLayoutManager()).scrollToPositionWithOffset(0, 0);
                }
                updateProgress();
            });
        } else if (scrollView != null) {
            scrollView.setContentPaddingTop(scrollViewPadding + space);
        }
    }

    private boolean isAtTop() {
        final View first = listView == null || listView.getChildCount() == 0 ? null : listView.getChildAt(0);
        return first != null && listView.getChildAdapterPosition(first) == 0 && listView.getLayoutManager().getDecoratedTop(first) >= listView.getPaddingTop();
    }

    private int getScroll() {
        final int extra = getExtra();
        if (scrollView != null) {
            return Math.max(0, Math.min(extra, scrollView.getScrollY()));
        }
        if (listView == null || listView.getChildCount() == 0 || listView.getLayoutManager() == null) {
            return 0;
        }
        for (int i = 0; i < listView.getChildCount(); i++) {
            final View child = listView.getChildAt(i);
            if (listView.getChildAdapterPosition(child) == 0) {
                final int top = listView.getLayoutManager().getDecoratedTop(child);
                return Math.max(0, Math.min(extra, listView.getPaddingTop() - top));
            }
        }
        return extra;
    }

    private void updateProgress() {
        final int extra = getExtra();
        if (!resizing) {
            atTop = isAtTop();
        }
        bar.setLargeTitleProgress(extra <= 0 ? 1f : getScroll() / (float) extra);
    }

    /** The content does not stop with the title half folded. */
    private void snap() {
        final int extra = getExtra(), scroll = getScroll();
        if (scroll <= 0 || scroll >= extra || bar.getSearchFactor() > 0) {
            return;
        }
        final int by = scroll < extra / 2 ? -scroll : extra - scroll;
        if (listView != null) {
            if (by < 0 || listView.computeVerticalScrollRange() - listView.computeVerticalScrollExtent() - listView.computeVerticalScrollOffset() >= by) {
                listView.smoothScrollBy(0, by, CubicBezierInterpolator.EASE_OUT_QUINT);
            }
        } else if (scrollView != null) {
            scrollView.smoothScrollBy(0, by);
        }
    }
}
