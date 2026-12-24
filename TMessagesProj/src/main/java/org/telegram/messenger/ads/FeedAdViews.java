package org.telegram.messenger.ads;

import android.text.TextUtils;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Asset views of one ad page, built by {@link FeedAdCardView} and filled by the network's {@link FeedAd}. */
final class FeedAdViews {
    ImageView icon;
    TextView advertiser;
    /** Our own "Ad" label; never hidden or changed. */
    TextView label;
    /** Extra line parts next to the label that some networks demand. */
    LinearLayout labelRow;
    TextView headline;
    TextView body;
    /** Between the text and the button: price, rating, legal warning. */
    LinearLayout extras;
    TextView callToAction;
    View media;
    /** Top right corner: the network's ad information icon. */
    FrameLayout options;

    static void setText(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }
}
