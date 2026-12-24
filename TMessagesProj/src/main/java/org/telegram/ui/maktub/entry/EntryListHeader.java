package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * Header of a list screen (contacts, calls), laid over the list. In the default skin it is fixed and the list starts under
 * it; in One UI and HyperOS it has a large title and scrolls away with the list until only the bar is left.
 * Shows a search box or the number of the selected rows in place of the bar.
 */
@SuppressLint("ViewConstructor")
public class EntryListHeader extends FrameLayout implements Theme.Colorable {

    private final boolean fixed = MaktubSkin.current() == MaktubSkin.DEFAULT;
    private final EntryHeader bar;
    private final LinearLayout largeLayout;
    private final TextView largeTitle, subtitle;
    private final LinearLayout content;
    private final View shade;
    private final int touchSlop;
    private EntryHeader selectionBar;
    private FrameLayout searchBar;
    private EntrySearchField searchField;

    private RecyclerView list;
    private Runnable onHeightChanged, onScroll;
    private int topInset, contentHeight, extra, gap;
    private float scroll;
    private boolean searching, selecting;

    /** @param largeTitleShown false for an inner One UI screen with a small title only */
    public EntryListHeader(Context context, CharSequence title, Runnable onBack, boolean largeTitleShown) {
        super(context);
        setClipChildren(false);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        extra = largeTitleShown ? EntryStyle.pick(0, 164, 54) : 0;

        largeLayout = new LinearLayout(context);
        largeLayout.setOrientation(LinearLayout.VERTICAL);
        final int side = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
        final int gravity = MaktubSkin.isOneUi() ? Gravity.CENTER : side | Gravity.TOP;
        largeLayout.setGravity(gravity);
        largeTitle = new TextView(context);
        EntryStyle.text(largeTitle, 32, 40, EntryStyle.pick(600, 700, 500), EntryStyle.pick(0f, -.5f, -.4f));
        largeTitle.setText(title);
        largeTitle.setSingleLine();
        largeTitle.setEllipsize(TextUtils.TruncateAt.END);
        largeLayout.addView(largeTitle, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT));
        subtitle = new TextView(context);
        EntryStyle.text(subtitle, EntryStyle.pick(14, 15, 14), EntryStyle.pick(20, 20, 19), EntryStyle.pick(400, 600, 400), 0);
        subtitle.setSingleLine();
        subtitle.setVisibility(GONE);
        largeLayout.addView(subtitle, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, MaktubSkin.isOneUi() ? 4 : 2, 0, 0));
        largeLayout.setVisibility(extra > 0 ? VISIBLE : GONE);
        addView(largeLayout, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.TOP, EntryStyle.pick(20, 24, 28), 0, EntryStyle.pick(20, 24, 28), 0));

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        addView(content, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP));

        // covers the rows that go under the bar
        shade = new View(context) {
            private final Paint paint = new Paint();
            private int color, height;

            @Override
            protected void onDraw(Canvas canvas) {
                final int page = MaktubTokens.color(MaktubTokens.PAGE);
                if (color != page || height != getHeight() || paint.getShader() == null) {
                    color = page;
                    height = getHeight();
                    paint.setShader(new LinearGradient(0, height - dp(14), 0, height, page, Theme.multAlpha(page, 0f), Shader.TileMode.CLAMP));
                }
                canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            }
        };
        shade.setVisibility(fixed ? GONE : VISIBLE);
        addView(shade, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0, Gravity.TOP));

        bar = new EntryHeader(context, title, onBack);
        if (onBack == null) {
            bar.setRootTitle();
        }
        addView(bar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, EntryStyle.barHeight(), Gravity.TOP));
        updateColors();
        updateLayout();
    }

    /** The bar itself, for {@link EntryHeader#addAction}. */
    public EntryHeader getBar() {
        return bar;
    }

    /** Something of a known height under the title: tiles, a search box, segments. */
    public void addContent(View view, int heightDp, int topDp, int bottomDp, int sideDp) {
        content.addView(view, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, heightDp, sideDp, topDp, sideDp, bottomDp));
        contentHeight += dp(heightDp) + dp(topDp) + dp(bottomDp);
        updateLayout();
    }

    /** Shows or hides something added with {@link #addContent}. */
    public void setContentShown(View view, boolean shown) {
        if (view.getParent() != content || shown == (view.getVisibility() == VISIBLE)) {
            return;
        }
        final MarginLayoutParams lp = (MarginLayoutParams) view.getLayoutParams();
        final int height = lp.height + lp.topMargin + lp.bottomMargin;
        view.setVisibility(shown ? VISIBLE : GONE);
        contentHeight += shown ? height : -height;
        updateLayout();
    }

    public void setSubtitle(@Nullable CharSequence text) {
        final boolean empty = TextUtils.isEmpty(text);
        if (TextUtils.equals(subtitle.getText(), text) || empty && subtitle.getVisibility() == GONE) {
            return;
        }
        subtitle.setText(text);
        subtitle.setVisibility(empty ? GONE : VISIBLE);
        if (MaktubSkin.isHyperOs() && extra > 0) {
            extra = empty ? 54 : 75;
            updateLayout();
        }
    }

    /** The screen lays the list out again: see {@link #getListMargin} and {@link #getListPadding}. */
    public void setOnHeightChanged(Runnable listener) {
        onHeightChanged = listener;
    }

    public void setOnScroll(Runnable listener) {
        onScroll = listener;
    }

    public void setTopInset(int inset) {
        if (topInset != inset) {
            topInset = inset;
            updateLayout();
        }
    }

    /** Room under the bar for something of the screen itself, px: the panel of a running call. It moves with {@link #getBarShift}. */
    public void setGap(int height) {
        if (gap != height) {
            gap = height;
            updateLayout();
        }
    }

    public float getBarShift() {
        return bar.getTranslationY();
    }

    public int getBarBottom() {
        return topInset + dp(EntryStyle.barHeight());
    }

    public int getFullHeight() {
        return getBarBottom() + gap + (searching ? 0 : dp(extra) + contentHeight);
    }

    /** Where the list view starts. */
    public int getListMargin() {
        return fixed ? getFullHeight() : 0;
    }

    /** Where the first row stands in the list view. */
    public int getListPadding() {
        return fixed ? 0 : getFullHeight();
    }

    public void attach(RecyclerView list) {
        this.list = list;
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                updateScroll();
            }
        });
        list.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> updateScroll());
    }

    public void updateScroll() {
        if (fixed || list == null) {
            return;
        }
        final float max = getFullHeight();
        float value = 0;
        if (list.getVisibility() == VISIBLE && list.getChildCount() > 0 && list.getLayoutManager() instanceof LinearLayoutManager) {
            final View first = list.getLayoutManager().findViewByPosition(0);
            value = first == null ? max : Math.max(0, Math.min(max, list.getPaddingTop() - first.getTop()));
        }
        if (scroll != value) {
            scroll = value;
            applyScroll();
            if (onScroll != null) {
                onScroll.run();
            }
        }
    }

    private void applyScroll() {
        final float open = searching ? 0 : dp(extra);
        final float barShift = MaktubSkin.isOneUi() ? Math.max(0, open - scroll) : 0;
        bar.setTranslationY(barShift);
        if (selectionBar != null) {
            selectionBar.setTranslationY(barShift);
        }
        content.setTranslationY(-scroll);
        final float progress = open == 0 ? 1 : Math.min(1, scroll / open);
        largeLayout.setTranslationY(MaktubSkin.isOneUi() ? -scroll * .6f : -scroll);
        largeLayout.setAlpha(Math.max(0, 1 - progress * 1.8f));
        bar.getTitleView().setAlpha(open == 0 ? 1 : Math.max(0, (progress - .55f) / .45f));
        // in One UI nothing passes under the bar before it has reached the top
        shade.setAlpha(Math.max(0, Math.min(1, (scroll - (MaktubSkin.isOneUi() ? open : 0)) / dp(8))));
    }

    private void updateLayout() {
        final int barHeight = dp(EntryStyle.barHeight());
        place(bar, topInset, barHeight);
        place(selectionBar, topInset, barHeight);
        place(searchBar, topInset, barHeight);
        place(shade, 0, topInset + barHeight + gap + dp(10));
        if (MaktubSkin.isOneUi()) {
            place(largeLayout, topInset, dp(extra));
        } else {
            place(largeLayout, topInset + barHeight + gap, dp(extra));
        }
        final MarginLayoutParams lp = (MarginLayoutParams) content.getLayoutParams();
        lp.topMargin = topInset + barHeight + gap + dp(extra);
        content.setLayoutParams(lp);
        applyScroll();
        if (onHeightChanged != null) {
            onHeightChanged.run();
        }
    }

    private static void place(@Nullable View view, int top, int height) {
        if (view != null) {
            final MarginLayoutParams lp = (MarginLayoutParams) view.getLayoutParams();
            lp.topMargin = top;
            lp.height = height;
            view.setLayoutParams(lp);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(getFullHeight(), MeasureSpec.EXACTLY));
    }

    // search in place of the title

    public boolean isSearching() {
        return searching;
    }

    public void openSearch(CharSequence hint, Utilities.Callback<String> onText, Runnable onClose) {
        if (searching) {
            return;
        }
        if (searchBar == null) {
            searchBar = new FrameLayout(getContext());
            searchBar.setClipChildren(false);
            searchBar.addView(new EntryHeader(getContext(), "", onClose), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            searchField = new EntrySearchField(getContext(), text -> {
                if (searching) {
                    onText.run(text);
                }
            });
            final int start = EntryStyle.pick(56, 68, 56);
            searchBar.addView(searchField, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, EntryStyle.pick(48, 44, 42), Gravity.CENTER_VERTICAL,
                LocaleController.isRTL ? 16 : start, 0, LocaleController.isRTL ? start : 16, 0));
            addView(searchBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, EntryStyle.barHeight(), Gravity.TOP));
        }
        searchField.editText.setHint(hint);
        searchField.editText.setText("");
        setSearching(true);
        searchField.editText.requestFocus();
        AndroidUtilities.showKeyboard(searchField.editText);
    }

    public void setSearchText(CharSequence text) {
        searchField.editText.setText(text);
        searchField.editText.setSelection(searchField.editText.length());
    }

    public void closeSearch() {
        if (searching) {
            AndroidUtilities.hideKeyboard(searchField.editText);
            searchField.editText.clearFocus();
            setSearching(false);
        }
    }

    private void setSearching(boolean value) {
        searching = value;
        scroll = 0;
        searchBar.setVisibility(value ? VISIBLE : GONE);
        bar.setVisibility(value ? INVISIBLE : VISIBLE);
        largeLayout.setVisibility(!value && extra > 0 ? VISIBLE : GONE);
        content.setVisibility(value ? GONE : VISIBLE);
        updateLayout();
    }

    // selected rows

    public EntryHeader createSelection(Runnable onClose) {
        selectionBar = new EntryHeader(getContext(), "", onClose);
        selectionBar.setCloseIcon();
        selectionBar.setVisibility(GONE);
        addView(selectionBar, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, EntryStyle.barHeight(), Gravity.TOP));
        updateLayout();
        return selectionBar;
    }

    public boolean isSelecting() {
        return selecting;
    }

    public void setSelecting(boolean value) {
        if (selecting == value || selectionBar == null) {
            return;
        }
        selecting = value;
        final View normal = searching ? searchBar : bar;
        selectionBar.animate().cancel();
        normal.animate().cancel();
        selectionBar.setVisibility(VISIBLE);
        selectionBar.animate().alpha(value ? 1f : 0f).setDuration(160).withEndAction(() -> selectionBar.setVisibility(selecting ? VISIBLE : GONE)).start();
        normal.setVisibility(VISIBLE);
        normal.animate().alpha(value ? 0f : 1f).setDuration(160).withEndAction(() -> normal.setVisibility(selecting ? INVISIBLE : VISIBLE)).start();
    }

    public void setSelectedCount(int count) {
        selectionBar.setTitle(LocaleController.formatNumber(count, ' '));
    }

    // dragging a tile or a segment scrolls the list, as anywhere else on the open header

    private float downX, downY;
    private boolean dragging;

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (fixed || list == null) {
            return false;
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            dragging = false;
        } else if (ev.getActionMasked() == MotionEvent.ACTION_MOVE && !dragging) {
            final float dy = Math.abs(ev.getY() - downY);
            if (dy > touchSlop && dy > Math.abs(ev.getX() - downX)) {
                dragging = true;
                final MotionEvent down = MotionEvent.obtain(ev);
                down.setAction(MotionEvent.ACTION_DOWN);
                list.dispatchTouchEvent(down);
                down.recycle();
                return true;
            }
        }
        return false;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (dragging) {
            list.dispatchTouchEvent(ev);
            if (ev.getActionMasked() == MotionEvent.ACTION_UP || ev.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                dragging = false;
            }
            return true;
        }
        // the rows under the bar are not to be tapped through it
        return ev.getY() < topInset + dp(EntryStyle.barHeight()) && (fixed || shade.getAlpha() == 1f);
    }

    @Override
    public void updateColors() {
        largeTitle.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE));
        subtitle.setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT));
        shade.invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_windowBackgroundWhiteBlackText);
    }

    /** The lower part of the list fades out behind a floating search box or the tabs. */
    public static View bottomShade(Context context) {
        return new View(context) {
            private final Paint paint = new Paint();
            private int color, height;

            @Override
            protected void onDraw(Canvas canvas) {
                final int page = MaktubTokens.color(MaktubTokens.PAGE);
                if (color != page || height != getHeight() || paint.getShader() == null) {
                    color = page;
                    height = getHeight();
                    paint.setShader(new LinearGradient(0, 0, 0, height * .82f, Theme.multAlpha(page, 0f), page, Shader.TileMode.CLAMP));
                }
                canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            }
        };
    }
}
