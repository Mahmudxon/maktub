package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RadialProgressView;
import org.telegram.ui.Components.ScaleStateListAnimator;
import org.telegram.ui.maktub.MaktubTokens;

/** The filled button at the end of a sheet; shows a spinner in place of the text while a request runs. */
public class EntryButton extends FrameLayout implements Theme.Colorable {

    private final TextView textView;
    private final RadialProgressView progressView;
    private boolean progress;

    public EntryButton(Context context, CharSequence text) {
        super(context);
        setBackground(new EntryStyle.Fill(MaktubTokens.FILL, EntryStyle.buttonRadius()));
        ScaleStateListAnimator.apply(this, .02f, 1.2f);

        textView = new TextView(context);
        textView.setText(text);
        textView.setSingleLine();
        textView.setGravity(Gravity.CENTER);
        EntryStyle.text(textView, EntryStyle.pick(18, 18, 17), 24, EntryStyle.pick(600, 600, 500), 0);
        addView(textView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER, 16, 0, 16, 0));

        progressView = new RadialProgressView(context);
        progressView.setSize(dp(24));
        progressView.setAlpha(0f);
        progressView.setVisibility(GONE);
        addView(progressView, LayoutHelper.createFrame(40, 40, Gravity.CENTER));
        updateColors();
    }

    public void setText(CharSequence text) {
        textView.setText(text);
    }

    public void setProgressVisible(boolean show, boolean animated) {
        if (progress == show && animated) {
            return;
        }
        progress = show;
        AndroidUtilities.updateViewVisibilityAnimated(progressView, show, .5f, animated);
        AndroidUtilities.updateViewVisibilityAnimated(textView, !show, .9f, animated);
    }

    @Override
    public void updateColors() {
        final int color = MaktubTokens.color(MaktubTokens.ON_FILL);
        textView.setTextColor(color);
        progressView.setProgressColor(color);
        invalidate();
    }

    @Override
    public void addColorKeys(java.util.HashSet<Integer> colors) {
        colors.add(Theme.key_featuredStickers_addButton);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName(Button.class.getName());
        info.setContentDescription(textView.getText());
    }
}
