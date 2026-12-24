package org.telegram.messenger.ads;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.List;

/** One loaded native ad. Owned by whoever polled it; call {@link #destroy()} when its page is gone. */
public abstract class FeedAd {

    /** The user hid this ad; its page stays empty if it is bound again. */
    boolean hidden;

    /** Releases the network's ad object. Idempotent; call on the UI thread. */
    public abstract void destroy();

    /** Network name shown to the user. */
    abstract String networkName();

    /** The network's own container; every asset must be inside it. */
    abstract ViewGroup createContainer(Context context);

    /** The network's own media view. */
    abstract View createMediaView(Context context);

    /** Width / height of the media, or 0 if unknown. */
    abstract float mediaAspectRatio();

    /** Fills the assets and registers them with the network. The views are fresh and already laid into the container. */
    abstract void bind(ViewGroup container, FeedAdViews views);

    /** Undoes {@link #bind}. */
    abstract void unbind();

    /** Picture used only to pick the page's background tone. */
    @Nullable
    abstract Drawable toneSource();

    /** Reasons the network accepts for "report this ad". Empty: only its own ad information icon takes reports. */
    List<String> reportReasons() {
        return Collections.emptyList();
    }

    void report(int reason) {
    }
}
