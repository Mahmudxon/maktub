package org.telegram.ui.maktub.basics;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BackDrawable;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.NotificationsCheckCell;
import org.telegram.ui.Cells.RadioCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextCheckCell;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Cells.TextSettingsCell;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.maktub.MaktubPreview;

import java.util.ArrayList;

/**
 * Debug builds only: the shared rows, dialogs, sheets and menus on one screen, see "Shared components" in .maktub/FOUNDATION.md.
 * adb shell am start -n PACKAGE/org.telegram.ui.maktub.basics.BasicsSampleActivity --es screen rows|dialog|danger|sheet|menu
 * The app has to run with maktub_preview.
 */
public class BasicsSampleActivity extends Activity {

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String screen = getIntent().getStringExtra("screen");
        finish();
        overridePendingTransition(0, 0);
        if (!MaktubPreview.active || LaunchActivity.instance == null) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            final INavigationLayout layout = LaunchActivity.instance.getActionBarLayout();
            final Rows rows = new Rows();
            layout.presentFragment(new INavigationLayout.NavigationParams(rows).setNoAnimation(true));
            AndroidUtilities.runOnUIThread(() -> rows.open(screen), 700);
        }, 300);
    }

    private static class Rows extends BaseFragment {
        private final ArrayList<View> views = new ArrayList<>();

        void open(String what) {
            final Context context = getParentActivity();
            if ("dialog".equals(what) || "danger".equals(what)) {
                final boolean danger = "danger".equals(what);
                final AlertDialog dialog = new AlertDialog.Builder(context)
                    .setTitle(danger ? "Suhbat o'chirilsinmi?" : "Sana aniqlansinmi?")
                    .setMessage(danger ? "Barcha xabarlar ikkala tomonda ham o'chadi. Buni qaytarib bo'lmaydi." : "Xabar tanlangan vaqtda yuboriladi.")
                    .setNegativeButton("Bekor", null)
                    .setPositiveButton(danger ? "O'chirish" : "Davom etish", null)
                    .create();
                showDialog(dialog);
                if (danger) dialog.redPositive();
            } else if ("sheet".equals(what)) {
                showDialog(new BottomSheet.Builder(context).setTitle("Xabarni o'chirish", true)
                    .setItems(new CharSequence[] {"Ulashish", "Havolani nusxalash", "O'chirish"}, new int[] {R.drawable.msg_share, R.drawable.msg_link, R.drawable.msg_delete}, null).create());
            } else if ("menu".equals(what)) {
                ItemOptions.makeOptions(this, views.get(1))
                    .add(R.drawable.msg_search, "Qidirish", () -> {})
                    .add(R.drawable.msg_mute, "Ovozsiz qilish", () -> {})
                    .add(R.drawable.msg_delete, "Suhbatni o'chirish", true, () -> {})
                    .show();
            }
        }

        private void header(Context c, String text) {
            final HeaderCell cell = new HeaderCell(c);
            cell.setText(text);
            views.add(cell);
        }

        @Override
        public View createView(Context c) {
            actionBar.setBackButtonDrawable(new BackDrawable(false));
            actionBar.setTitle("Maxfiylik");
            actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
                @Override
                public void onItemClick(int id) {
                    if (id == -1) finishFragment();
                }
            });
            actionBar.createMenu().addItem(1, R.drawable.outline_header_search);
            final FrameLayout root = new FrameLayout(c);
            root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
            views.clear();
            header(c, "Umumiy");
            TextCell cell = new TextCell(c);
            cell.setTextAndValueAndColorfulIcon("Ma'lumot va xotira", "1,2 GB", false, R.drawable.msg_download, 0xFF55AA33, 0xFF55AA33, true);
            views.add(cell);
            cell = new TextCell(c);
            cell.setTextAndIcon("Papkalar", R.drawable.msg_folders, true);
            cell.setSubtitle("Suhbatlarni guruhlash");
            views.add(cell);
            cell = new TextCell(c);
            cell.setTextAndIcon("Chiqish", R.drawable.msg_leave, false);
            cell.setColors(Theme.key_text_RedRegular, Theme.key_text_RedRegular);
            views.add(cell);
            final TextInfoPrivacyCell info = new TextInfoPrivacyCell(c);
            info.setText("Bu izoh karta ostida turadi va bir necha qatorga bo'linishi mumkin.");
            views.add(info);
            header(c, "Qo'ng'iroqlar");
            TextSettingsCell settings = new TextSettingsCell(c);
            settings.setTextAndValue("Telefon raqami", "Kontaktlarim", true);
            views.add(settings);
            TextCheckCell check = new TextCheckCell(c);
            check.setTextAndCheck("Bildirishnomalar", true, true);
            views.add(check);
            check = new TextCheckCell(c);
            check.setTextAndValueAndCheck("Tebranish", "Faqat yopiq ekranda", false, false, true);
            views.add(check);
            final NotificationsCheckCell notifications = new NotificationsCheckCell(c, 21, 64, true);
            notifications.setTextAndValueAndIconAndCheck("Shaxsiy suhbatlar", "Yoqilgan", R.drawable.msg_contacts, true, 0, false, false);
            views.add(notifications);
            views.add(new ShadowSectionCell(c));
            RadioCell radio = new RadioCell(c);
            radio.setText("Hamma", false, true);
            views.add(radio);
            radio = new RadioCell(c);
            radio.setText("Kontaktlarim", true, true);
            views.add(radio);
            final TextDetailSettingsCell detail = new TextDetailSettingsCell(c);
            detail.setTextAndValue("Yuklash papkasi", "/storage/emulated/0/Maktub", false);
            views.add(detail);

            final RecyclerListView list = new RecyclerListView(c);
            list.setSections();
            list.setLayoutManager(new LinearLayoutManager(c));
            list.setAdapter(new RecyclerListView.SelectionAdapter() {
                @Override
                public boolean isEnabled(RecyclerView.ViewHolder holder) {
                    return true;
                }

                @Override
                public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
                    final View view = views.get(type);
                    if (view.getParent() != null) ((ViewGroup) view.getParent()).removeView(view);
                    view.setLayoutParams(new RecyclerView.LayoutParams(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
                    return new RecyclerListView.Holder(view);
                }

                @Override
                public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {
                }

                @Override
                public int getItemViewType(int position) {
                    return position;
                }

                @Override
                public int getItemCount() {
                    return views.size();
                }
            });
            root.addView(list, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
            return fragmentView = root;
        }
    }
}
