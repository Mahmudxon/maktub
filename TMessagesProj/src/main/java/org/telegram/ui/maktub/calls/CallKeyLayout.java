package org.telegram.ui.maktub.calls;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.maktub.MaktubIcons;
import org.telegram.ui.maktub.entry.EntryStyle;

/** The "Encrypted" mark: a lock and the word, then a lock and the four pictures of the key once they are known. */
public class CallKeyLayout extends LinearLayout {

    private final ImageView lock;
    private final TextView label;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final AnimatedFloat expandedAnimated = new AnimatedFloat(this, 0, 200, CubicBezierInterpolator.DEFAULT);
    private boolean expanded, video;

    public CallKeyLayout(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setWillNotDraw(false);
        setClipToPadding(false);
        setClipChildren(false);
        setPadding(dp(10), 0, dp(14), 0);
        lock = new ImageView(context);
        lock.setImageDrawable(MaktubIcons.create(EntryStyle.ICON_LOCK, 18, 1.9f, 0xFFFFFFFF));
        addView(lock, LayoutHelper.createLinear(18, 18));
        label = new TextView(context);
        label.setText(LocaleController.getString(R.string.MaktubCallEncrypted));
        EntryStyle.text(label, EntryStyle.pick(13, 15, 14), 20, EntryStyle.pick(500, 400, 400), 0);
        addView(label, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 6, 0, 0, 0));
        updateColors(false);
    }

    public void setLoaded() {
        label.setVisibility(GONE);
    }

    /** The pictures grow and move down: the lock and the background go away. */
    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
        lock.animate().alpha(expanded ? 0f : 1f).setDuration(200).start();
        invalidate();
    }

    public void updateColors(boolean video) {
        this.video = video;
        final int color = CallStyle.isGrid() ? CallStyle.dim(video) : CallStyle.on(video);
        lock.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        label.setTextColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (CallStyle.isGrid()) {
            return;
        }
        paint.setColor(CallStyle.tile(video));
        paint.setAlpha((int) (paint.getAlpha() * (1f - expandedAnimated.set(expanded))));
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), getHeight() / 2f, getHeight() / 2f, paint);
    }
}
