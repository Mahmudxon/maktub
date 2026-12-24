package org.telegram.ui.maktub.feed;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.ScaleStateListAnimator;

/** Pages without a post: loading, nothing to show, no connection, an error, the end of the feed. */
@SuppressLint("ViewConstructor")
final class FeedStatePage extends FeedPage {

    interface Delegate {
        void onFindChannels();

        void onRetry();

        void onShowSeen();

        void onBackToTop();
    }

    static final int END = 100;

    private static final String BELL_CHECK = "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM8 12.300l2.700 2.700 5.300-5.800";
    private static final String CARDS = "M6 8.500h12v11H6zM8 5.500h8M10 2.800h4";
    private static final String CLOUD = "M7.500 18.500a4 4 0 0 1-0.500-7.970A5.500 5.500 0 0 1 17.500 9.500a4.500 4.500 0 0 1 1.300 8.500M4 4l16 16";
    private static final String WARNING = "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7.500v5.500M12 16.300v0.200";

    private final Skeleton skeleton;
    private final LinearLayout box;
    private final Icon icon;
    private final TextView title, text, first, second;
    private final Delegate delegate;
    private int shown = -1;

    FeedStatePage(Context context, Delegate delegate) {
        super(context);
        this.delegate = delegate;
        setBackgroundColor(FeedStyle.BACKGROUND);
        skeleton = new Skeleton(context);
        addView(skeleton, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));

        box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(32), 0, dp(32), 0);
        icon = new Icon(context);
        box.addView(icon, LayoutHelper.createLinear(88, 88));
        title = label(context, 24, FeedStyle.TEXT);
        title.setTypeface(FeedStyle.title());
        title.setLetterSpacing(-0.01f);
        box.addView(title, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 24, 0, 0));
        text = label(context, 15, 0xFFB9C0CC);
        text.setTypeface(FeedStyle.regular());
        text.setLineSpacing(dp(4), 1f);
        box.addView(text, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 10, 0, 0));
        first = button(context, true);
        box.addView(first, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 52, 0, 28, 0, 0));
        second = button(context, false);
        box.addView(second, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, 52, 0, 10, 0, 0));
        addView(box, LayoutHelper.createFrame(340, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
    }

    private static TextView label(Context context, int size, int color) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private static TextView button(Context context, boolean main) {
        final TextView view = label(context, 16, main ? 0xFF0B1B33 : FeedStyle.TEXT);
        view.setTypeface(FeedStyle.semibold());
        view.setPadding(dp(26), 0, dp(26), 0);
        final int radius = FeedStyle.buttonRadius() + 6;
        view.setBackground(FeedStyle.pressable(main ? FeedStyle.round(0xFFFFFFFF, radius) : FeedStyle.round(0x26FFFFFF, radius), main ? 0x22000000 : 0x33FFFFFF, radius));
        ScaleStateListAnimator.apply(view, 0.04f, 1.2f);
        return view;
    }

    @Override
    void bind(FeedItem item) {
        super.bind(item);
        show(END);
    }

    /** {@code state}: one of {@link FeedSource}'s, or {@link #END}. */
    void show(int state) {
        if (shown == state) return;
        shown = state;
        final boolean loading = state == FeedSource.LOADING;
        skeleton.setVisibility(loading ? VISIBLE : GONE);
        box.setVisibility(loading ? GONE : VISIBLE);
        setContentDescription(loading ? getString(R.string.MaktubFeedLoading) : null);
        second.setVisibility(GONE);
        switch (state) {
            case FeedSource.EMPTY:
                set(CARDS, R.string.MaktubFeedEmptyTitle, R.string.MaktubFeedEmptyText, R.string.MaktubFeedFindChannels, delegate::onFindChannels);
                break;
            case FeedSource.OFFLINE:
                set(CLOUD, R.string.MaktubFeedOfflineTitle, R.string.MaktubFeedOfflineText, R.string.MaktubFeedRetry, delegate::onRetry);
                break;
            case FeedSource.ERROR:
                set(WARNING, R.string.MaktubFeedErrorTitle, R.string.MaktubFeedErrorText, R.string.MaktubFeedRetry, delegate::onRetry);
                break;
            case END:
                set(BELL_CHECK, R.string.MaktubFeedEndTitle, R.string.MaktubFeedEndText, R.string.MaktubFeedBackToTop, delegate::onBackToTop);
                second.setVisibility(VISIBLE);
                second.setText(getString(R.string.MaktubFeedShowSeen));
                second.setOnClickListener(v -> delegate.onShowSeen());
                break;
        }
    }

    private void set(String path, int titleText, int bodyText, int button, Runnable action) {
        icon.path = path;
        icon.invalidate();
        title.setText(getString(titleText));
        text.setText(getString(bodyText));
        first.setText(getString(button));
        first.setOnClickListener(v -> action.run());
    }

    @Override
    protected void onInsets() {
        ((LayoutParams) box.getLayoutParams()).topMargin = insetTop / 2;
        ((LayoutParams) box.getLayoutParams()).bottomMargin = insetBottom / 2;
        skeleton.top = insetTop;
        skeleton.bottom = insetBottom;
        skeleton.invalidate();
        box.requestLayout();
    }

    private static final class Icon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String path = CARDS;

        Icon(Context context) {
            super(context);
            setBackground(FeedStyle.round(0x1FFFFFFF, 30));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            FeedStyle.drawIcon(canvas, path, dp(24), dp(24), dp(40), 0xFFFFFFFF, false, 1.7f, paint);
        }
    }

    /** The outline of a page to come, with light passing over it. */
    private static final class Skeleton extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Matrix matrix = new Matrix();
        private LinearGradient shine;
        int top, bottom;

        Skeleton(Context context) {
            super(context);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            shine = new LinearGradient(0, 0, w, 0, new int[] {0x14FFFFFF, 0x2EFFFFFF, 0x14FFFFFF}, new float[] {0.2f, 0.5f, 0.8f}, Shader.TileMode.CLAMP);
            paint.setShader(shine);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (shine == null) return;
            final boolean still = FeedStyle.reducedMotion();
            if (!still) {
                matrix.setTranslate(((SystemClock.uptimeMillis() % 1600) / 1600f * 2.4f - 1.2f) * getWidth(), 0);
                shine.setLocalMatrix(matrix);
            }
            final float w = getWidth(), left = dp(16), y = top + dp(8);
            canvas.drawCircle(left + dp(20), y + dp(24), dp(20), paint);
            bar(canvas, left + dp(50), y + dp(9), dp(130), dp(14));
            bar(canvas, left + dp(50), y + dp(29), dp(80), dp(11));
            final float base = getHeight() - bottom - dp(22);
            bar(canvas, left, base - dp(14), (w - dp(104)) * 0.6f, dp(12));
            bar(canvas, left, base - dp(37), (w - dp(104)) * 0.92f, dp(12));
            bar(canvas, left, base - dp(60), (w - dp(104)) * 0.85f, dp(12));
            bar(canvas, left, base - dp(96), (w - dp(104)) * 0.7f, dp(22));
            for (int i = 0; i < 4; i++) {
                final float at = base - dp(56) - i * dp(64), r = dp(FeedStyle.actionRadius());
                canvas.drawRoundRect(w - dp(72), at, w - dp(16), at + dp(56), r, r, paint);
            }
            if (!still && isShown()) postInvalidateOnAnimation();
        }

        private void bar(Canvas canvas, float x, float y, float width, float height) {
            canvas.drawRoundRect(x, y, x + width, y + height, height / 2, height / 2, paint);
        }
    }
}
