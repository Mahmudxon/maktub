package org.telegram.ui;

import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import android.content.Context;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Delegates.MemberRequestsDelegate;

public class MemberRequestsActivity extends BaseFragment {

    private final MemberRequestsDelegate delegate;

    public MemberRequestsActivity(long chatId) {
        delegate = new MemberRequestsDelegate(this, getLayoutContainer(), chatId, true) {
            @Override
            protected void onImportersChanged(String query, boolean fromCache, boolean fromHide) {
                if (fromHide) {
                    simpleActionBar.setSearchFieldText("");
                } else {
                    super.onImportersChanged(query, fromCache, fromHide);
                }
            }

            @Override
            protected void setSearchItemVisible(boolean visible) {
                if (searchItem != null) {
                    searchItem.setShown(visible, true);
                }
            }

            @Override
            protected void closeSearch() {
                simpleActionBar.closeSearchField();
            }
        };
    }

    private SimpleActionBarMenuItem searchItem;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return delegate.getRecyclerView();
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    public void onInsets(int left, int top, int right, int bottom) {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) delegate.getLoadingView().getLayoutParams();
        lp.topMargin = top + ActionBar.getCurrentActionBarHeight() + (simpleActionBar.getLargeTitle() != null ? simpleActionBar.getLargeTitle().getExtra() : 0);
        delegate.getLoadingView().setLayoutParams(lp);
    }

    @Override
    public View createView(Context context) {
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle(delegate.isChannel ? LocaleController.getString(R.string.SubscribeRequests) : LocaleController.getString(R.string.MemberRequests));

        simpleActionBar.setLargeTitle(false);

        searchItem = simpleActionBar.createMenu().addItem(0, R.drawable.outline_header_search);
        searchItem.setIsSearchField(true)
                .setActionBarMenuItemSearchListener(new ActionBarMenuItem.ActionBarMenuItemSearchListener() {
                    @Override
                    public void onSearchExpand() {
                        super.onSearchExpand();
                        delegate.setSearchExpanded(true);
                    }
                    @Override
                    public void onSearchCollapse() {
                        super.onSearchCollapse();
                        delegate.setSearchExpanded(false);
                        delegate.setQuery(null);
                    }
                    @Override
                    public void onTextChanged(EditText editText) {
                        super.onTextChanged(editText);
                        delegate.setQuery(editText.getText().toString());
                    }
                });
        searchItem.setSearchFieldHint(LocaleController.getString(R.string.Search));
        searchItem.setShown(false, false);

        FrameLayout rootLayout = delegate.getRootLayout();
        delegate.loadMembers();

        return fragmentView = rootLayout;
    }

    @Override
    public boolean onBackPressed(boolean invoked) {
        return delegate.onBackPressed(invoked);
    }
}
