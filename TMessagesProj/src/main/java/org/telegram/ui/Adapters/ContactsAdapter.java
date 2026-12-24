/*
 * This is the source code of Telegram for Android v. 1.3.x.
 * It is licensed under GNU GPL v. 2 or later.
 * You should have received a copy of the license in this archive (see LICENSE).
 *
 * Copyright Nikolai Kudashov, 2013-2018.
 */

package org.telegram.ui.Adapters;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.collection.LongSparseArray;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ContactsController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.DividerCell;
import org.telegram.ui.Cells.InviteUserCell;
import org.telegram.ui.Cells.ShadowSectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.UserCell;
import org.telegram.ui.Components.ContactsEmptyView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.maktub.MaktubTokens;
import org.telegram.ui.maktub.entry.EntryCards;
import org.telegram.ui.maktub.entry.EntryLetterCell;
import org.telegram.ui.maktub.entry.EntryStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Objects;

public class ContactsAdapter extends RecyclerListView.SectionsAdapter {

    public boolean includeSearch;
    private final int currentAccount = UserConfig.selectedAccount;
    private final Context mContext;
    private final int onlyUsers;
    private final boolean needPhonebook;
    private final LongSparseArray<TLRPC.User> ignoreUsers;
    private final LongSparseArray<TLRPC.User> selectedContacts;
    private ArrayList<TLRPC.TL_contact> onlineContacts;
    private final boolean isAdmin;
    private int sortType;
    private final boolean isChannel;
    private boolean disableSections;
    private boolean isEmpty;
    private boolean hasPhonebook;
    public boolean isEmptyWithMainTabs;

    BaseFragment fragment;

    public ContactsAdapter(Context context, BaseFragment fragment, int onlyUsersType, boolean showPhoneBook, LongSparseArray<TLRPC.User> usersToIgnore, LongSparseArray<TLRPC.User> selectedContacts, int flags) {
        mContext = context;
        onlyUsers = onlyUsersType;
        needPhonebook = showPhoneBook;
        ignoreUsers = usersToIgnore;
        this.selectedContacts = selectedContacts;
        isAdmin = flags != 0;
        isChannel = flags == 2;
        this.fragment = fragment;
    }

    private float sectionLettersProgress = 1f;

    /** Appearance of the section letters, animated by the screen when the sorting changes. */
    public void setSectionLettersProgress(float progress) {
        sectionLettersProgress = progress;
        // header views are cached by the list and drawn without rebinding
        for (int i = 0; i < letterCells.size(); i++) {
            letterCells.get(i).setAlpha(progress);
        }
    }

    private final ArrayList<EntryLetterCell> letterCells = new ArrayList<>();

    private boolean showSorting = true;

    /** The line about the order of the list; without it the line is only there when the order cannot be seen by the letters. */
    public void setShowSorting(boolean value) {
        showSorting = value;
    }

    private boolean isSortingShown() {
        return !isEmpty && sortType != SORT_TYPE_NONE && (showSorting || sortType == SORT_TYPE_BY_TIME);
    }

    /** The letter is the first row of a section, the people come after it. */
    private int letterRows(int section) {
        if (isEmpty || isEmptyWithMainTabs || disableSections || sortType == SORT_TYPE_BY_TIME) {
            return 0;
        }
        return onlyUsers != 0 && !isAdmin || section > 0 ? 1 : 0;
    }

    /** Rows with the same number lie on one card, see {@link EntryCards}. */
    public int groupOf(int position) {
        if (disableSections) {
            return 0;
        }
        final int section = getSectionForPosition(position);
        if (section < 0) {
            return -1;
        }
        final int type = getItemViewType(section, getPositionInSectionForPosition(position));
        return type == USER_CELL || type == INVITE_CELL || type == TEXT_CELL ? section : -1;
    }

    public int getSortType() {
        return sortType;
    }

    public void setDisableSections(boolean value) {
        disableSections = value;
    }

    public static final int SORT_TYPE_NONE = 0;
    public static final int SORT_TYPE_BY_NAME = 1;
    public static final int SORT_TYPE_BY_TIME = 2;

    public void setSortType(int value, boolean force) {
        sortType = value;
        if (sortType == SORT_TYPE_BY_TIME) {
            if (onlineContacts == null || force) {
                onlineContacts = new ArrayList<>(ContactsController.getInstance(currentAccount).contacts);
                long selfId = UserConfig.getInstance(currentAccount).clientUserId;
                for (int a = 0, N = onlineContacts.size(); a < N; a++) {
                    if (onlineContacts.get(a).user_id == selfId) {
                        onlineContacts.remove(a);
                        break;
                    }
                }
            }
            sortOnlineContacts();
        } else {
            notifyDataSetChanged();
        }
    }

    public boolean isEmpty() {
        return isEmpty;
    }

    public void sortOnlineContacts() {
        if (onlineContacts == null) {
            return;
        }
        try {
            int currentTime = ConnectionsManager.getInstance(currentAccount).getCurrentTime();
            MessagesController messagesController = MessagesController.getInstance(currentAccount);
            Collections.sort(onlineContacts, (o1, o2) -> {
                TLRPC.User user1 = messagesController.getUser(o2.user_id);
                TLRPC.User user2 = messagesController.getUser(o1.user_id);
                int status1 = 0;
                int status2 = 0;
                if (user1 != null) {
                    if (user1.self) {
                        status1 = currentTime + 50000;
                    } else if (user1.status != null) {
                        status1 = user1.status.expires;
                    }
                }
                if (user2 != null) {
                    if (user2.self) {
                        status2 = currentTime + 50000;
                    } else if (user2.status != null) {
                        status2 = user2.status.expires;
                    }
                }
                if (status1 > 0 && status2 > 0) {
                    if (status1 > status2) {
                        return 1;
                    } else if (status1 < status2) {
                        return -1;
                    }
                    return 0;
                } else if (status1 < 0 && status2 < 0) {
                    if (status1 > status2) {
                        return 1;
                    } else if (status1 < status2) {
                        return -1;
                    }
                    return 0;
                } else if (status1 < 0 && status2 > 0 || status1 == 0 && status2 != 0) {
                    return -1;
                } else if (status2 < 0 && status1 > 0 || status2 == 0 && status1 != 0) {
                    return 1;
                }
                return 0;
            });
            notifyDataSetChanged();
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    public Object getItem(int section, int position) {
        if (isEmptyWithMainTabs && section == 1 && position > 1) {
            final int index = position - 2;
            if (index < ContactsController.getInstance(currentAccount).phoneBookContacts.size()) {
                return ContactsController.getInstance(currentAccount).phoneBookContacts.get(index);
            }
        }

        if (position < letterRows(section)) {
            return "Header";
        }
        position -= letterRows(section);

        HashMap<String, ArrayList<TLRPC.TL_contact>> usersSectionsDict = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).usersMutualSectionsDict : ContactsController.getInstance(currentAccount).usersSectionsDict;
        ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;

        if (onlyUsers != 0 && !isAdmin) {
            if (section < sortedUsersSectionsArray.size()) {
                ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section));
                if (position < arr.size()) {
                    return MessagesController.getInstance(currentAccount).getUser(arr.get(position).user_id);
                }
            }
            return null;
        } else {
            if (section == 0) {
                return null;
            } else {
                if (sortType == SORT_TYPE_BY_TIME) {
                    if (section == 1) {
                        if (position < onlineContacts.size()) {
                            return MessagesController.getInstance(currentAccount).getUser(onlineContacts.get(position).user_id);
                        }
                        return null;
                    }
                } else {
                    if (section - 1 < sortedUsersSectionsArray.size()) {
                        ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section - 1));
                        if (position < arr.size()) {
                            return MessagesController.getInstance(currentAccount).getUser(arr.get(position).user_id);
                        }
                        return null;
                    }
                }
            }
        }
        if (needPhonebook && position >= 0 && position < ContactsController.getInstance(currentAccount).phoneBookContacts.size()) {
            return ContactsController.getInstance(currentAccount).phoneBookContacts.get(position);
        }
        return null;
    }


    public int getHash(int section, int position) {
        int sectionIndex = section;
        Object item = getItem(section, position);
        return Objects.hash(sectionIndex * -49612, item);
    }

    @Override
    public boolean isEnabled(RecyclerView.ViewHolder holder, int section, int row) {
        if (isEmptyWithMainTabs) {
            return section == 1 && row > 1;
        }
        if (row < letterRows(section)) {
            return false;
        }
        row -= letterRows(section);

        HashMap<String, ArrayList<TLRPC.TL_contact>> usersSectionsDict = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).usersMutualSectionsDict : ContactsController.getInstance(currentAccount).usersSectionsDict;
        ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;

        if (onlyUsers != 0 && !isAdmin) {
            if (isEmpty) {
                return false;
            }
            ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section));
            return row < arr.size();
        } else {
            if (section == 0) {
                return isAdmin && row < 1;
            } else {
                if (isEmpty) {
                    return false;
                }
                if (sortType == SORT_TYPE_BY_TIME) {
                    if (section == 1) {
                        return row < onlineContacts.size();
                    }
                } else {
                    if (section - 1 < sortedUsersSectionsArray.size()) {
                        ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section - 1));
                        return row < arr.size();
                    }
                }
            }
        }
        return true;
    }

    @Override
    public int getSectionCount() {
        int count;
        isEmpty = false;
        if (sortType == SORT_TYPE_BY_TIME) {
            count = 1;
            isEmpty = onlineContacts.isEmpty();
        } else {
            ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ?
                ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray :
                ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;

            count = sortedUsersSectionsArray.size();
            if (count == 0) {
                isEmpty = true;
                count = 1;
            }
        }
        if (onlyUsers == 0) {
            count++;
        }
        if (isAdmin) {
            count++;
        }
        if (needPhonebook) {
            //count++;
        }

        hasPhonebook = !ContactsController.getInstance(currentAccount).phoneBookContacts.isEmpty();
        isEmptyWithMainTabs = isEmpty && needPhonebook && !isAdmin && onlyUsers == 0;
        if (isEmptyWithMainTabs) {
            // empty + invite friends
            return hasPhonebook ? 2 : 1;
        }

        return count;
    }

    @Override
    public int getCountForSection(int section) {
        return getCountForSectionInternal(section);
    }

    private int getCountForSectionInternal(int section) {
        if (isEmptyWithMainTabs) {
            if (section == 0) { // empty
                return (includeSearch ? 1 : 0) + 1;
            } else if (section == 1) {  // invite contacts
                return 2 + ContactsController.getInstance(currentAccount).phoneBookContacts.size();
            }
            return 0;
        }

        HashMap<String, ArrayList<TLRPC.TL_contact>> usersSectionsDict = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).usersMutualSectionsDict : ContactsController.getInstance(currentAccount).usersSectionsDict;
        ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;

        if (onlyUsers != 0 && !isAdmin) {
            if (isEmpty) {
                return 1;
            }
            if (section < sortedUsersSectionsArray.size()) {
                ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section));
                return arr.size() + letterRows(section);
            }
        } else {
            if (section == 0) {
                return (includeSearch ? 1 : 0) + (isAdmin ? 1 : 0) + (isSortingShown() ? 1 : 0);
            } else {
                if (isEmpty) {
                    return 1;
                }
                if (sortType == SORT_TYPE_BY_TIME) {
                    if (section == 1) {
                        return onlineContacts.isEmpty() ? 0 : onlineContacts.size(); // + 1;
                    }
                } else {
                    if (section - 1 < sortedUsersSectionsArray.size()) {
                        ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section - 1));
                        return arr.size() + letterRows(section);
                    }
                }
            }
        }
        if (needPhonebook) {
            return ContactsController.getInstance(currentAccount).phoneBookContacts.size();
        }
        return 0;
    }

    @Override
    public View getSectionHeaderView(int section, View view) {
        return null;
    }

    private String letterOf(int section) {
        final ContactsController controller = ContactsController.getInstance(currentAccount);
        final ArrayList<String> letters = onlyUsers == 2 ? controller.sortedUsersMutualSectionsArray : controller.sortedUsersSectionsArray;
        final int index = onlyUsers != 0 && !isAdmin ? section : section - 1;
        return index >= 0 && index < letters.size() ? letters.get(index) : "";
    }

    public static final int ID_SEARCH = 9;

    private static final int USER_CELL = 0;
    private static final int TEXT_CELL = 1;
    private static final int DIVIDER_CELL = 3;
    private static final int EMPTY_CELL = 4;
    private static final int SHADOW_CELL = 5;
    private static final int HEADER_CELL = 7;
    private static final int INVITE_CELL = 8;
    private static final int SEARCH_CELL = 9;
    private static final int LETTER_CELL = 10;

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view;
        switch (viewType) {
            case INVITE_CELL: {
                view = new InviteUserCell(mContext, false);
                break;
            }
            case HEADER_CELL: {
                view = new SortingCell(mContext);
                break;
            }
            case LETTER_CELL: {
                final EntryLetterCell cell = new EntryLetterCell(mContext);
                cell.setAlpha(sectionLettersProgress);
                letterCells.add(cell);
                view = cell;
                break;
            }
            case SEARCH_CELL: {
                view = new View(mContext) {
                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        super.onMeasure(
                            MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(dp(52), MeasureSpec.EXACTLY)
                        );
                    }
                };
                view.setId(ID_SEARCH);
                view.setTag(RecyclerListView.TAG_NOT_SECTION);
                break;
            }
            case USER_CELL: {
                view = new UserCell(mContext, AVATAR_PADDING, 1, false) {
                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                        setMeasuredDimension(getMeasuredWidth(), getMeasuredHeight() + dp(4));
                    }
                };
                view.setPadding(0, dp(2), 0, dp(2));
                break;
            }
            case TEXT_CELL: {
                view = new TextCell(mContext);
                break;
            }
            case DIVIDER_CELL:
                view = new DividerCell(mContext);
                view.setPadding(AndroidUtilities.dp(LocaleController.isRTL ? 28 : 72), AndroidUtilities.dp(8), AndroidUtilities.dp(LocaleController.isRTL ? 72 : 28), AndroidUtilities.dp(8));
                break;
            case EMPTY_CELL:
                FrameLayout frameLayout = new FrameLayout(mContext) {
                    @Override
                    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                        if (isEmptyWithMainTabs && hasPhonebook) {
                            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                            return;
                        }

                        int height = MeasureSpec.getSize(heightMeasureSpec);
                        if (height == 0) {
                            height = parent.getMeasuredHeight();
                        }
                        if (height == 0) {
                            height = AndroidUtilities.displaySize.y - ActionBar.getCurrentActionBarHeight() - AndroidUtilities.statusBarHeight;
                        }
                        int cellHeight = AndroidUtilities.dp(50);
                        int totalHeight = onlyUsers != 0 ? 0 : cellHeight + AndroidUtilities.dp(30);
                        if (!isAdmin && !needPhonebook) {
                            totalHeight += cellHeight;
                        }

                        height -= parent.getPaddingTop();
                        height -= parent.getPaddingBottom();

                        if (totalHeight < height) {
                            height = height - totalHeight;
                        } else {
                            height = 0;
                        }
                        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
                    }
                };
                ContactsEmptyView emptyView = new ContactsEmptyView(mContext);
                frameLayout.addView(emptyView, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER));
                frameLayout.setLayoutParams(new RecyclerView.LayoutParams(LayoutHelper.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                frameLayout.setTag(RecyclerListView.TAG_NOT_SECTION);
                view = frameLayout;
                break;
            case SHADOW_CELL:
            default:
                view = new ShadowSectionCell(mContext);
                break;

        }
        return new RecyclerListView.Holder(view);
    }

    @Override
    public void onBindViewHolder(int section, int position, RecyclerView.ViewHolder holder) {
        if (section == 0 && includeSearch) {
            if (position == 0) return;
            position--;
        }
        switch (holder.getItemViewType()) {
            case EMPTY_CELL:
                holder.itemView.setPadding(0, dp(!hasPhonebook ? 96 : 25), 0, dp(18));
                break;
            case INVITE_CELL:
                InviteUserCell inviteUserCell = (InviteUserCell) holder.itemView;
                final int index = position - 2;
                if (index >= 0 && index < ContactsController.getInstance(currentAccount).phoneBookContacts.size()) {
                    ContactsController.Contact contact = ContactsController.getInstance(currentAccount).phoneBookContacts.get(index);
                    inviteUserCell.setUser(contact, null);
                }
                break;
            case USER_CELL:
                UserCell userCell = (UserCell) holder.itemView;
                userCell.storyParams.drawSegments = false;
                userCell.setAvatarPadding(AVATAR_PADDING, EntryStyle.pick(5, 3, 3));
                position -= letterRows(section);
                ArrayList<TLRPC.TL_contact> arr;
                if (sortType == SORT_TYPE_BY_TIME) {
                    arr = onlineContacts;
                } else {
                    HashMap<String, ArrayList<TLRPC.TL_contact>> usersSectionsDict = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).usersMutualSectionsDict : ContactsController.getInstance(currentAccount).usersSectionsDict;
                    ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;
                    arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section - (onlyUsers != 0 && !isAdmin ? 0 : 1)));
                }
                TLRPC.User user = MessagesController.getInstance(currentAccount).getUser(arr.get(position).user_id);
                userCell.setData(user, null, null, 0);
                userCell.setChecked(selectedContacts.indexOfKey(user.id) >= 0, false);
                if (ignoreUsers != null) {
                    if (ignoreUsers.indexOfKey(user.id) >= 0) {
                        userCell.setAlpha(0.5f);
                    } else {
                        userCell.setAlpha(1.0f);
                    }
                }
                break;
            case TEXT_CELL:
                TextCell textCell = (TextCell) holder.itemView;
                if (needPhonebook || !isAdmin) {
                    textCell.setColors(Theme.key_windowBackgroundWhiteBlackText, Theme.key_windowBackgroundWhiteBlackText);
                } else {
                    textCell.setColors(Theme.key_telegram_color_text, Theme.key_telegram_color_text);
                }
                if (section == 0) {
                    textCell.setTextAndIcon(getString(isChannel ? R.string.ChannelInviteViaLink : R.string.InviteToGroupByLink), R.drawable.msg_link2, false);
                } else {
                    ContactsController.Contact contact = ContactsController.getInstance(currentAccount).phoneBookContacts.get(position);
                    if (contact.first_name != null && contact.last_name != null) {
                        textCell.setText(contact.first_name + " " + contact.last_name, false);
                    } else if (contact.first_name != null && contact.last_name == null) {
                        textCell.setText(contact.first_name, false);
                    } else {
                        textCell.setText(contact.last_name, false);
                    }
                }
                break;
            case HEADER_CELL:
                TextView cell = (TextView) holder.itemView;
                if (isEmptyWithMainTabs && position == 1 && section == 1) {
                    cell.setText(getString(R.string.InviteFriends));
                } else if (sortType == SORT_TYPE_BY_NAME) {
                    cell.setText(getString(R.string.SortedByName));
                } else {
                    cell.setText(getString(R.string.SortedByLastSeen));
                }
                break;
            case LETTER_CELL:
                ((EntryLetterCell) holder.itemView).setText(letterOf(section));
                holder.itemView.setAlpha(sectionLettersProgress);
                break;
        }
    }

    @Override
    public int getItemViewType(int section, int position) {
        if (section == 0 && includeSearch) {
            if (position == 0) return SEARCH_CELL;
            position--;
        }
        if (isEmptyWithMainTabs) {
            if (section == 0) {
                return EMPTY_CELL;
            }
            if (section == 1) {
                if (position == 0) {
                    return SHADOW_CELL;
                } else if (position == 1) {
                    return HEADER_CELL;
                }
            }
            return INVITE_CELL;
        }
        if (position < letterRows(section)) {
            return LETTER_CELL;
        }
        position -= letterRows(section);

        HashMap<String, ArrayList<TLRPC.TL_contact>> usersSectionsDict = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).usersMutualSectionsDict : ContactsController.getInstance(currentAccount).usersSectionsDict;
        ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;
        if (onlyUsers != 0 && !isAdmin) {
            if (isEmpty) {
                return EMPTY_CELL;
            }
            ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section));
            return position < arr.size() ? USER_CELL : DIVIDER_CELL;
        } else {
            if (section == 0) {
                return isAdmin && position == 0 ? TEXT_CELL : HEADER_CELL;
            } else {
                if (isEmpty) {
                    return EMPTY_CELL;
                }
                if (sortType == SORT_TYPE_BY_TIME) {
                    if (section == 1) {
                        return position < onlineContacts.size() ? USER_CELL : DIVIDER_CELL;
                    }
                } else {
                    if (section - 1 < sortedUsersSectionsArray.size()) {
                        ArrayList<TLRPC.TL_contact> arr = usersSectionsDict.get(sortedUsersSectionsArray.get(section - 1));
                        return position < arr.size() ? USER_CELL : DIVIDER_CELL;
                    }
                }
            }
        }
        return TEXT_CELL;
    }

    @Override
    public String getLetter(int position) {
        if (includeSearch) {
            if (position == 0) return null;
            position--;
        }
        if (sortType == SORT_TYPE_BY_TIME || isEmpty) {
            return null;
        }
        ArrayList<String> sortedUsersSectionsArray = onlyUsers == 2 ? ContactsController.getInstance(currentAccount).sortedUsersMutualSectionsArray : ContactsController.getInstance(currentAccount).sortedUsersSectionsArray;
        int section = getSectionForPosition(position);
        if (section == -1) {
            section = sortedUsersSectionsArray.size() - 1;
        }
        if (onlyUsers != 0 && !isAdmin) {
            if (section >= 0 && section < sortedUsersSectionsArray.size()) {
                return sortedUsersSectionsArray.get(section);
            }
        } else {
            if (section > 0 && section <= sortedUsersSectionsArray.size()) {
                return sortedUsersSectionsArray.get(section - 1);
            }
        }
        return null;
    }

    @Override
    public void getPositionForScrollProgress(RecyclerListView listView, float progress, int[] position) {
        position[0] = (int) (getItemCount() * progress);
        position[1] = 0;
    }

    private static final int AVATAR_PADDING = 9; // the avatar stands 7dp further

    private static class SortingCell extends TextView implements Theme.Colorable {
        SortingCell(Context context) {
            super(context);
            EntryStyle.text(this, 13, 18, 400, 0);
            final int side = dp(EntryStyle.pick(20, 20, 16));
            setPadding(side, dp(EntryStyle.pick(4, 16, 16)), side, dp(EntryStyle.pick(2, 8, 8)));
            setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
            updateColors();
        }

        @Override
        public void updateColors() {
            setTextColor(MaktubTokens.color(MaktubTokens.ON_SURFACE_VARIANT));
        }

        @Override
        public void addColorKeys(java.util.HashSet<Integer> colors) {
            colors.add(Theme.key_windowBackgroundWhiteGrayText);
        }
    }
}
