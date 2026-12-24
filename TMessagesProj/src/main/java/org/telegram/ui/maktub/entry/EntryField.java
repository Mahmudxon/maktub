package org.telegram.ui.maktub.entry;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.ViewSwitcher;

import androidx.annotation.NonNull;

import org.telegram.messenger.LocaleController;
import org.telegram.ui.Components.AnimatedFloat;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.OutlineTextContainerView;
import org.telegram.ui.maktub.MaktubFonts;
import org.telegram.ui.maktub.MaktubTokens;

/** Telegram's outlined text field with the design's look: label above a filled box, a ring for focus and errors. */
public class EntryField extends OutlineTextContainerView {

    private static final int LABEL_HEIGHT = 28;

    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AnimatedFloat focus = new AnimatedFloat(this, 200, CubicBezierInterpolator.EASE_OUT_QUINT);
    private final AnimatedFloat error = new AnimatedFloat(this, 200, CubicBezierInterpolator.EASE_OUT_QUINT);
    private String label = "";
    private float focusTarget, errorTarget;
    private boolean drawBox = true;
    private int labelEndInset;
    private View labelEndView;

    public EntryField(Context context) {
        super(context);
        labelPaint.setTextSize(dp(14));
        labelPaint.setTypeface(MaktubFonts.weight(600));
        setPadding(0, dp(LABEL_HEIGHT), 0, 0);
        setClipToPadding(false);
    }

    /** The children draw their own boxes. */
    public void setDrawBox(boolean drawBox) {
        this.drawBox = drawBox;
        invalidate();
    }

    /** A view at the end of the label row, e.g. the country name. */
    public void addToLabelRow(View view, int maxWidthDp) {
        final LayoutParams lp = new LayoutParams(dp(maxWidthDp), dp(LABEL_HEIGHT), Gravity.TOP | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT));
        lp.topMargin = -dp(LABEL_HEIGHT);
        super.addView(view, -1, lp);
        labelEndInset = dp(maxWidthDp);
        labelEndView = view;
    }

    @Override
    public void setText(@NonNull String text) {
        super.setText(text);
        label = text;
        invalidate();
    }

    @Override
    public void attachEditText(EditText editText) {
        super.attachEditText(editText);
        editText.setPadding(dp(20), 0, dp(20), 0);
        editText.setGravity((LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        final ViewGroup.LayoutParams lp = editText.getLayoutParams();
        if (lp != null) {
            lp.height = LayoutParams.MATCH_PARENT;
        }
    }

    @Override
    public void onViewAdded(View child) {
        super.onViewAdded(child);
        if (child.getLayoutParams() != null && child.getLayoutParams().height == LayoutParams.WRAP_CONTENT && (child instanceof EditText || child instanceof ViewGroup)) {
            child.getLayoutParams().height = LayoutParams.MATCH_PARENT;
        }
    }

    @Override
    public void animateSelection(float selected, float title, boolean animate) {
        super.animateSelection(selected, title, animate);
        focusTarget = selected;
        invalidate();
    }

    @Override
    public void animateError(float newValue) {
        super.animateError(newValue);
        errorTarget = newValue;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(LABEL_HEIGHT + EntryStyle.fieldHeight()), MeasureSpec.EXACTLY));
    }

    /** Room the view at the end of the label row really takes. */
    private int labelEndInset() {
        final View view = labelEndView instanceof ViewSwitcher ? ((ViewSwitcher) labelEndView).getCurrentView() : labelEndView;
        if (!(view instanceof TextView)) {
            return labelEndInset;
        }
        final TextView textView = (TextView) view;
        final CharSequence text = TextUtils.isEmpty(textView.getText()) ? textView.getHint() : textView.getText();
        if (text == null) {
            return 0;
        }
        return Math.min(labelEndInset, (int) Math.ceil(textView.getPaint().measureText(text, 0, text.length())) + textView.getPaddingLeft() + textView.getPaddingRight());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final float errorProgress = error.set(errorTarget), focusProgress = focus.set(focusTarget);
        labelPaint.setColor(androidx.core.graphics.ColorUtils.blendARGB(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT), MaktubTokens.color(MaktubTokens.ERROR), errorProgress));
        final CharSequence text = TextUtils.ellipsize(label, labelPaint, Math.max(0, getWidth() - dp(16) - labelEndInset()), TextUtils.TruncateAt.END);
        final float x = LocaleController.isRTL ? getWidth() - dp(8) - labelPaint.measureText(text, 0, text.length()) : dp(8);
        canvas.drawText(text, 0, text.length(), x, dp(10) - (labelPaint.ascent() + labelPaint.descent()) / 2f, labelPaint);

        rect.set(0, getPaddingTop(), getWidth(), getHeight());
        final float radius = dpf2(EntryStyle.fieldRadius());
        if (drawBox) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(MaktubTokens.color(MaktubTokens.FIELD));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        final float ring = Math.max(errorProgress, drawBox ? focusProgress : 0);
        if (ring > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(androidx.core.graphics.ColorUtils.blendARGB(MaktubTokens.color(MaktubTokens.PRIMARY), MaktubTokens.color(MaktubTokens.ERROR), errorProgress));
            paint.setAlpha((int) (255 * ring));
            rect.inset(dp(1), dp(1));
            canvas.drawRoundRect(rect, radius - dp(1), radius - dp(1), paint);
        }
    }
}
