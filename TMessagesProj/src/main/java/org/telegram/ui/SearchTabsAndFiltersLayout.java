package org.telegram.ui;

import android.graphics.Paint;
import org.telegram.ui.maktub.MaktubRows;
import org.telegram.ui.maktub.MaktubTokens;
import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;

import org.telegram.ui.ActionBar.Theme;

public class SearchTabsAndFiltersLayout extends FrameLayout implements Theme.Colorable {
    private final Path clipPath = new Path();
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme.ResourcesProvider resourcesProvider;

    public SearchTabsAndFiltersLayout(@NonNull Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setWillNotDraw(false);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clipPath.rewind();
        clipPath.addRoundRect(0, dp(7), w, h - dp(7),
                dp(MaktubTokens.radiusSegment()), dp(MaktubTokens.radiusSegment()), Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        canvas.save();
        trackPaint.setColor(MaktubTokens.color(MaktubTokens.SEG, MaktubRows.isDark(resourcesProvider)));
        canvas.drawPath(clipPath, trackPaint);
        canvas.clipPath(clipPath);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    @Override
    public void updateColors() {
        invalidate();
    }
}
