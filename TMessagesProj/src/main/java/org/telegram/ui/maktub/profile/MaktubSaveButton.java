package org.telegram.ui.maktub.profile;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubSkin;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * "Save" at the bottom of an editing screen in One UI and HyperOS; the default skin keeps the check in the header.
 * It stands in for the header's button and follows its state, so a screen goes on driving that one.
 */
public class MaktubSaveButton extends FrameLayout implements ViewTreeObserver.OnPreDrawListener {

    private static final int MARGIN_TOP = 12, FADE = 28;

    private final BaseFragment fragment;
    private final SimpleActionBarDoneButton source;
    private final View list;
    private final FrameLayout button;
    private final TextView textView;
    private final RadialProgressView progressView;
    private final Paint buttonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fadePaint = new Paint();
    private int fadeColor, fadeHeight;
    private int shift = -4;
    private boolean active, loading, stateSet, ownLoading;

    /** Null in the default skin, where nothing changes. {@code save} is what the header's button does. */
    @Nullable
    public static MaktubSaveButton attach(BaseFragment fragment, FrameLayout container, View list, SimpleActionBarDoneButton source, CharSequence text, Runnable save) {
        if (MaktubSkin.current() == MaktubSkin.DEFAULT || source == null) {
            return null;
        }
        source.setShown(false, false);
        final MaktubSaveButton view = new MaktubSaveButton(container.getContext(), fragment, list, source, text, save);
        container.addView(view, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));
        return view;
    }

    /** For a screen with an old header: {@code headerButton} is hidden and the state comes from {@link #setLoading}. */
    @Nullable
    public static MaktubSaveButton attachToOldHeader(BaseFragment fragment, FrameLayout container, View list, View headerButton, CharSequence text, Runnable save) {
        if (MaktubSkin.current() == MaktubSkin.DEFAULT) {
            return null;
        }
        if (headerButton != null) {
            headerButton.setVisibility(GONE);
        }
        final MaktubSaveButton view = new MaktubSaveButton(container.getContext(), fragment, list, null, text, save);
        container.addView(view, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.BOTTOM));
        return view;
    }

    public void setLoading(boolean loading) {
        ownLoading = loading;
        invalidate();
    }

    private boolean isSourceActive() {
        return source == null || source.isActive();
    }

    private boolean isSourceLoading() {
        return source == null ? ownLoading : source.isLoading();
    }

    private MaktubSaveButton(Context context, BaseFragment fragment, View list, SimpleActionBarDoneButton source, CharSequence text, Runnable save) {
        super(context);
        this.fragment = fragment;
        this.list = list;
        this.source = source;
        setWillNotDraw(false);

        button = new FrameLayout(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                final float radius = dp(MaktubSkin.isOneUi() ? 28 : 18);
                buttonPaint.setColor(active || loading ? color(MaktubTokens.FILL) : Theme.multAlpha(color(MaktubTokens.ON_SURFACE), .12f));
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, buttonPaint);
            }

            @Override
            public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                info.setClassName(Button.class.getName());
                info.setEnabled(active);
            }
        };
        button.setWillNotDraw(false);
        button.setContentDescription(text);
        ScaleStateListAnimator.apply(button, .02f, 1.2f);
        button.setOnClickListener(v -> {
            if (isSourceLoading()) {
                return;
            }
            if (isSourceActive()) {
                save.run();
            } else {
                AndroidUtilities.shakeViewSpring(button, shift = -shift);
            }
        });

        textView = new TextView(context);
        textView.setText(text);
        textView.setSingleLine();
        textView.setGravity(Gravity.CENTER);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubSkin.isOneUi() ? 18 : 17);
        textView.setTypeface(MaktubFonts.weight(MaktubSkin.isOneUi() ? 600 : 500));
        button.addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 16, 0, 16, 0));

        progressView = new RadialProgressView(context);
        progressView.setSize(dp(24));
        progressView.setVisibility(GONE);
        button.addView(progressView, LayoutHelper.createFrame(40, 40, Gravity.CENTER));

        final int side = MaktubTokens.pageMargin();
        addView(button, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, buttonHeight(), Gravity.TOP, side, MARGIN_TOP, side, 0));
    }

    private static int buttonHeight() {
        return MaktubSkin.isOneUi() ? 56 : 54;
    }

    private int color(int token) {
        return MaktubTokens.color(token, MaktubRows.isDark(fragment.getResourceProvider()));
    }

    /** Same as a tap on the button, for the keyboard's "done". */
    public void click() {
        button.performClick();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(this);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onPreDraw() {
        final int below = Math.max(fragment.getBottomInset(), dp(12)) + dp(8);
        if (getPaddingBottom() != below) {
            setPadding(0, 0, 0, below);
        }
        // the header sets the padding of the list again with every change of the insets
        final int room = below + dp(MARGIN_TOP + buttonHeight());
        if (list.getPaddingBottom() != room) {
            if (list instanceof ViewGroup) {
                ((ViewGroup) list).setClipToPadding(false);
            }
            list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(), room);
        }
        if (!stateSet || active != isSourceActive() || loading != isSourceLoading()) {
            final boolean animated = stateSet && loading != isSourceLoading();
            stateSet = true;
            active = isSourceActive();
            loading = isSourceLoading();
            AndroidUtilities.updateViewVisibilityAnimated(progressView, loading, .5f, animated);
            AndroidUtilities.updateViewVisibilityAnimated(textView, !loading, .9f, animated);
            button.invalidate();
        }
        final int textColor = active || loading ? color(MaktubTokens.ON_FILL) : Theme.multAlpha(color(MaktubTokens.ON_SURFACE), .38f);
        if (textView.getCurrentTextColor() != textColor) {
            textView.setTextColor(textColor);
            progressView.setProgressColor(color(MaktubTokens.ON_FILL));
            button.invalidate();
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int page = color(MaktubTokens.PAGE);
        if (fadeColor != page || fadeHeight != getHeight()) {
            fadeColor = page;
            fadeHeight = getHeight();
            fadePaint.setShader(new LinearGradient(0, 0, 0, dp(FADE), page & 0xFFFFFF, page, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, getWidth(), getHeight(), fadePaint);
    }
}
