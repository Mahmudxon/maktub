package org.telegram.ui.maktub.feed;

import org.telegram.ui.LaunchActivity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.DrawerLayoutContainer;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.BasePermissionsActivity;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.maktub.MaktubTabsView;
import org.telegram.ui.maktub.MaktubTokens;

import java.util.ArrayList;

/**
 * Debug builds only: the Feed with sample data, no login needed.
 * adb shell am start -S -n PACKAGE/org.telegram.ui.maktub.feed.FeedSampleActivity
 *   --es state ready|loading|empty|offline|error|chip|fresh  --ei page N  --ez night true
 */
public class FeedSampleActivity extends BasePermissionsActivity implements INavigationLayout.INavigationLayoutDelegate, NotificationCenter.NotificationCenterDelegate {

    private boolean hosted;


    private final ArrayList<BaseFragment> stack = new ArrayList<>();
    private INavigationLayout layout;
    private MaktubTabsView tabs;

    @Override
    protected void onCreate(Bundle state) {
        ApplicationLoader.postInitApplication();
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setTheme(R.style.Theme_TMessages);
        super.onCreate(state);
        AndroidUtilities.checkDisplaySize(this, getResources().getConfiguration());
        AndroidUtilities.fillStatusBarHeight(this, false);
        final boolean night = getIntent().getBooleanExtra("night", false);
        Theme.applyTheme(Theme.getTheme(night ? "Dark Blue" : "Blue"), false, night);
        Theme.createDialogsResources(this);
        Theme.createChatResources(this, false);

        layout = INavigationLayout.newLayout(this, false);
        final DrawerLayoutContainer container = new DrawerLayoutContainer(this);
        AndroidUtilities.enableEdgeToEdge(getWindow());
        setContentView(container, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.addView(layout.getView(), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        container.setParentActionBarLayout(layout);
        layout.setDrawerLayoutContainer(container);
        layout.setFragmentStack(stack);
        layout.setDelegate(this);
        NotificationCenter.getGlobalInstance().addObserver(this, NotificationCenter.needCheckSystemBarColors);

        if (getIntent().getBooleanExtra("host", false)) {
            // The sample posts in the real tab bar, next to the made-up chats.
            final int first = getIntent().getIntExtra("page", 0);
            FeedActivity.sourceFactory = account -> new SampleFeedSource(null, first);
            hosted = true;
            startActivity(new Intent(this, LaunchActivity.class).putExtra("maktub_preview", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        FeedActivity.sourceFactory = account -> new SampleFeedSource(getIntent().getStringExtra("state"), 0);
        final FeedActivity feed = new FeedActivity();
        feed.startPage = getIntent().getIntExtra("page", 0);
        layout.addFragmentToStack(feed);
        layout.rebuildFragments(INavigationLayout.REBUILD_FLAG_REBUILD_LAST);
        addTabs(feed);
    }

    /** The bottom bar as the real tab host lays it out, only to look at. */
    private void addTabs(FeedActivity feed) {
        final FrameLayout root = (FrameLayout) feed.getFragmentView();
        if (root == null) return;
        tabs = new MaktubTabsView(this, new CharSequence[] {"Chatlar", "Kontaktlar", "Feed", "Sozlamalar"}, new MaktubTabsView.Delegate() {
            @Override
            public void onTabClick(int index) {
                if (index == 2) feed.onParentScrollToTop();
            }

            @Override
            public boolean onTabLongClick(int index, View view) {
                return false;
            }
        });
        tabs.select(2, false);
        tabs.setBackground(FeedStyle.round(ColorUtils.compositeColors(MaktubTokens.color(MaktubTokens.NAV), MaktubTokens.color(MaktubTokens.SHEET)), MaktubTabsView.HEIGHT / 2f));
        final FrameLayout.LayoutParams params = LayoutHelper.createFrame(MaktubTabsView.WIDTH, MaktubTabsView.HEIGHT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        root.addView(tabs, params);
        ViewCompat.setOnApplyWindowInsetsListener(tabs, (v, insets) -> {
            params.bottomMargin = AndroidUtilities.getDefaultWindowInsets(insets, false).bottom + AndroidUtilities.dp(DialogsActivity.MAIN_TABS_MARGIN);
            tabs.requestLayout();
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        layout.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        layout.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        NotificationCenter.getGlobalInstance().removeObserver(this, NotificationCenter.needCheckSystemBarColors);
        for (BaseFragment fragment : new ArrayList<>(stack)) fragment.onFragmentDestroy();
        if (!hosted) FeedActivity.sourceFactory = null;
    }

    @Override
    public void onConfigurationChanged(@NonNull android.content.res.Configuration configuration) {
        AndroidUtilities.checkDisplaySize(this, configuration);
        super.onConfigurationChanged(configuration);
    }

    /** What the main activity does for the fragment on top. */
    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (!stack.isEmpty()) AndroidUtilities.setLightStatusBar(this, stack.get(stack.size() - 1).isLightStatusBar());
    }

    @Override
    public void onBackPressed() {
        if (stack.size() == 1) {
            if (stack.get(0).onBackPressed(true)) super.onBackPressed();
        }
        else layout.onBackPressed();
    }

    @Override
    public boolean needCloseLastFragment(INavigationLayout target) {
        if (target.getFragmentStack().size() <= 1) {
            finish();
            return false;
        }
        return true;
    }
}
