package org.telegram.ui.maktub.purchase;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubTokens;

/**
 * The plain text that stands where Telegram has a purchase button: this app sells nothing, only the official one does.
 * It is not a button: no background, no click. Everything is under {@link BuildVars#IS_BILLING_UNAVAILABLE}.
 */
public class OfficialAppNote extends TextView {

    public OfficialAppNote(Context context, int text, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        setText(getString(text));
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, MaktubTokens.textBody());
        setGravity(Gravity.CENTER);
        setLineSpacing(dp(2), 1f);
        setMinHeight(dp(48));
        setPadding(dp(12), dp(8), dp(12), dp(8));
        ThemeBind.textColor(this, Theme.key_dialogTextBlack, resourcesProvider);
    }

    /** True while purchases are off in this app. */
    public static boolean needed() {
        return BuildVars.IS_BILLING_UNAVAILABLE;
    }

    /** The height a view has, or will have at this width before its first layout. */
    public static int heightOf(View view, int width) {
        if (view.getHeight() > 0 && !view.isLayoutRequested()) {
            return view.getHeight();
        }
        view.measure(MeasureSpec.makeMeasureSpec(Math.max(0, width), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return view.getMeasuredHeight();
    }

    /** For a purchase that is still reached some way: says the same and never opens a payment. */
    public static void showAlert(Context context, int text, Theme.ResourcesProvider resourcesProvider) {
        if (context == null) {
            final BaseFragment lastFragment = LaunchActivity.getSafeLastFragment();
            if (lastFragment == null || lastFragment.getContext() == null) {
                return;
            }
            context = lastFragment.getContext();
            resourcesProvider = lastFragment.getResourceProvider();
        }
        new AlertDialog.Builder(context, resourcesProvider)
            .setMessage(getString(text))
            .setPositiveButton(getString(R.string.OK), null)
            .show();
    }
}
