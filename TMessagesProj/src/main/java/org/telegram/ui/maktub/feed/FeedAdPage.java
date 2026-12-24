package org.telegram.ui.maktub.feed;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.ViewGroup;

import org.telegram.messenger.ads.FeedAdCardView;

/** An ad between posts. Nothing of ours is drawn over it; the insets are the card's padding. */
@SuppressLint("ViewConstructor")
final class FeedAdPage extends FeedPage {

    interface Delegate {
        /** The user hid or reported this ad. */
        void onAdHidden(FeedItem item);
    }

    private final FeedAdCardView card;

    FeedAdPage(Context context, Delegate delegate) {
        super(context);
        setBackgroundColor(FeedStyle.BACKGROUND);
        card = new FeedAdCardView(context);
        card.setOnHideListener(() -> {
            if (item != null) delegate.onAdHidden(item);
        });
        addView(card, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    void bind(FeedItem item) {
        if (this.item == item) return;
        super.bind(item);
        card.bind(item.ad);
    }

    @Override
    void unbind() {
        super.unbind();
        card.unbind();
    }

    @Override
    protected void onInsets() {
        card.setPadding(0, insetTop, 0, insetBottom);
    }
}
