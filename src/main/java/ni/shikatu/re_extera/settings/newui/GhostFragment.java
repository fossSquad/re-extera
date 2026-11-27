package ni.shikatu.re_extera.settings.newui;

import android.content.Context;
import ni.shikatu.re_extera.utils.Res;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import ni.shikatu.re_extera.utils.SettingsRegistryHelper;
import ni.shikatu.re_extera.utils.UItemUtils;
import com.exteragram.messenger.utils.system.VibratorUtils;
import java.util.ArrayList;
import ni.shikatu.re_extera.Defaults;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.localization.Localization;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.ui.ExclusionsFragment;
import ni.shikatu.re_extera.utils.GhostMenuHelper;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.RadioColorCell;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

public class GhostFragment extends BasePreferencesActivityExtended {
    private boolean isGhostExpanded;

    private enum GhostIds {
        GHOST_ID,
        GHOST_HIDE_ONLINE_ID,
        GHOST_IMMEDIATE_OFFLINE_ID,
        GHOST_HIDE_TYPING_ID,
        GHOST_HIDE_READING_ID,
        GHOST_NO_READ_STORIES_ID,
        READ_ON_INTERACT_ID,
        SEND_SILENCE_ID,
        ADD_GHOST_TO_DRAWER_ID,
        USE_SCHEDULE_ID,
        SERVER_READ_STATUS_ID,
        SERVER_READ_STATUS_STYLE_ID,
        EXCLUSIONS_BUTTON_ID,
        CLIENT_SIDE_READ_ID,
        STORY_GHOST_MODE_ID;

        public int getId() {
            return ordinal() + 1;
        }
    }

    private UItem ghostUItem() {
        UItem ghostItem = UItemUtils.asExpandableSwitch(GhostIds.GHOST_ID.getId(), Localization.GHOST_MODE, String.format("%d/5", Integer.valueOf(Settings.countOfGhost())), new View.OnClickListener() { 
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                lambda$ghostUItem$0(view);
            }
        });
        ghostItem.setChecked(Settings.getGhostModeEnabledGlobal());
        ghostItem.setCollapsed(!this.isGhostExpanded);
        ghostItem.clickCallback = new View.OnClickListener() { 
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                lambda$ghostUItem$1(view);
            }
        };
        return ghostItem;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$ghostUItem$0(View v) {
        boolean enabled = !Settings.getGhostModeEnabledGlobal();
        Settings.setGhostModeEnabledGlobal(enabled);
        if (enabled && Settings.countOfGhost() == 0) {
            Settings.setHideOnline(true);
            Settings.setHideTyping(true);
            Settings.setHideReading(true);
            Settings.setNoReadStories(true);
        }
        GhostMenuHelper.syncOnlineStatus();
        GhostMenuHelper.notifyGhostStateChanged();
        this.listView.adapter.update(true);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$ghostUItem$1(View v) {
        this.isGhostExpanded = !this.isGhostExpanded;
        this.listView.adapter.update(true);
    }

    public String getTitle() {
        return Localization.GHOST_MODE;
    }

    public static String getSilenceString() {
        switch (Settings.getSendSilence()) {
            case Defaults.ALWAYS /* 1 */:
                return Localization.ALWAYS;
            case 2:
                return Localization.ONLY_WITH_GHOST;
            default:
                return Localization.NEVER;
        }
    }

    public static String getScheduleString() {
        switch (Settings.getUseSchedule()) {
            case Defaults.ALWAYS /* 1 */:
                return Localization.ALWAYS;
            case 2:
                return Localization.ONLY_WITH_GHOST;
            default:
                return Localization.NEVER;
        }
    }

    public static String getServerReadStatusString() {
        switch (Settings.getShowServerReadStatus()) {
            case 1:
                return Localization.ONLY_WITH_GHOST;
            case 2:
                return Localization.ALWAYS;
            default:
                return Localization.NEVER;
        }
    }

    public static String getServerReadStatusStyleString() {
        switch (Settings.getServerReadStatusStyle()) {
            case 1:
                return Localization.SERVER_READ_STATUS_BOTH;
            default:
                return Localization.SERVER_READ_STATUS_UNREAD_ONLY;
        }
    }

    public static String getStoryGhostModeString() {
        switch (Settings.getStoryGhostMode()) {
            case 1:
                return Localization.ASK;
            case 2:
                return Localization.ALWAYS;
            default:
                return Localization.NEVER;
        }
    }

    public void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItemUtils.setLinkAlias(ghostUItem(), "reExteraGhostMode", this));
        if (this.isGhostExpanded) {
            items.add(UItem.asRoundCheckbox(GhostIds.GHOST_HIDE_ONLINE_ID.getId(), Localization.HIDE_ONLINE_STATUS)
                    .setChecked(Settings.getHideOnline())
                    .setLocked(Settings.getHideOnlineLocked())
                    .pad());
            items.add(UItem.asRoundCheckbox(GhostIds.GHOST_IMMEDIATE_OFFLINE_ID.getId(), Localization.IMMEDIATE_OFFLINE)
                    .setChecked(Settings.getImmediateOffline())
                    .setLocked(Settings.getImmediateOfflineLocked())
                    .pad());
            items.add(UItem.asRoundCheckbox(GhostIds.GHOST_HIDE_TYPING_ID.getId(), Localization.HIDE_TYPING_STATUS)
                    .setChecked(Settings.getHideTyping())
                    .setLocked(Settings.getHideTypingLocked())
                    .pad());
            items.add(UItem.asRoundCheckbox(GhostIds.GHOST_HIDE_READING_ID.getId(), Localization.HIDE_READING_MESSAGE)
                    .setChecked(Settings.getHideReading())
                    .setLocked(Settings.getHideReadingLocked())
                    .pad());
            items.add(UItem.asRoundCheckbox(GhostIds.GHOST_NO_READ_STORIES_ID.getId(), Localization.NO_READ_STORIES)
                    .setChecked(Settings.getNoReadStories())
                    .setLocked(Settings.getNoReadStoriesLocked())
                    .pad());
            items.add(UItem.asShadow(Localization.GHOST_LONG_PRESS_HINT));
        } else {
            items.add(UItemUtils.asShadow());
        }
        items.add(UItemUtils.setLinkAlias(UItem.asCheck(GhostIds.READ_ON_INTERACT_ID.getId(), Localization.READ_ON_INTERACT).setChecked(Settings.getReadOnInteract()), "reExteraReadOnInteract", this));
        items.add(UItemUtils.setLinkAlias(UItem.asCheck(GhostIds.CLIENT_SIDE_READ_ID.getId(), Localization.CLIENT_SIDE_READ).setChecked(Settings.getClientSideRead()), "reExteraClientSideRead", this));
        items.add(UItem.asShadow(Localization.CLIENT_SIDE_READ_ABOUT));
        items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.SERVER_READ_STATUS_ID.getId(), Localization.SERVER_READ_STATUS, getServerReadStatusString()), "reExteraServerReadStatus", this));
        if (Settings.getShowServerReadStatus() != 0) {
            items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.SERVER_READ_STATUS_STYLE_ID.getId(), Localization.SERVER_READ_STATUS_STYLE, getServerReadStatusStyleString()), "reExteraServerReadStatusStyle", this));
        }
        items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.USE_SCHEDULE_ID.getId(), Localization.USE_SCHEDULE, getScheduleString()), "reExteraUseSchedule", this));
        items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.SEND_SILENCE_ID.getId(), Localization.SEND_SILENCE, getSilenceString()), "reExteraSendSilence", this));
        items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.STORY_GHOST_MODE_ID.getId(), Localization.STORY_GHOST_MODE, getStoryGhostModeString()), "reExteraStoryGhostMode", this));
        items.add(UItemUtils.setLinkAlias(UItem.asCheck(GhostIds.ADD_GHOST_TO_DRAWER_ID.getId(), Localization.GHOST_IN_DRAWER).setChecked(GhostMenuHelper.isGhostMenuVisible()), "reExteraGhostInDrawer", this));
        items.add(UItemUtils.asShadow());
        items.add(UItemUtils.setLinkAlias(UItem.asButton(GhostIds.EXCLUSIONS_BUTTON_ID.getId(), Localization.EXCLUSIONS), "reExteraExclusions", this));
    }

    public void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id <= 0 || item.id > GhostIds.values().length) {
            return;
        }
        GhostIds clicked = GhostIds.values()[item.id - 1];
        switch (AnonymousClass1.$SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[clicked.ordinal()]) {
            case Defaults.ALWAYS /* 1 */:
                UItemUtils.bindSwitch(item.id, view);
                this.isGhostExpanded = !this.isGhostExpanded;
                this.listView.adapter.update(true);
                break;
            case 2:
                Settings.setHideOnline(!Settings.getHideOnline());
                GhostMenuHelper.syncOnlineStatus();
                refreshCheckBox(item, position, Settings.getHideOnline(), true);
                break;
            case 3:
                Settings.setImmediateOffline(!Settings.getImmediateOffline());
                refreshCheckBox(item, position, Settings.getImmediateOffline(), true);
                break;
            case 4:
                Settings.setHideTyping(!Settings.getHideTyping());
                refreshCheckBox(item, position, Settings.getHideTyping(), true);
                break;
            case 5:
                Settings.setHideReading(!Settings.getHideReading());
                refreshCheckBox(item, position, Settings.getHideReading(), true);
                break;
            case 6:
                Settings.setNoReadStories(!Settings.getNoReadStories());
                refreshCheckBox(item, position, Settings.getNoReadStories(), true);
                break;
            case 7:
                new UseScheduleDialog(getParentActivity(), new Runnable() { 
                    @Override // java.lang.Runnable
                    public final void run() {
                        lambda$onClick$2();
                    }
                }).show();
                break;
            case 8:
                presentFragment(new ExclusionsFragment());
                break;
            case 9:
                new SendSilenceDialog(getParentActivity(), new Runnable() { 
                    @Override // java.lang.Runnable
                    public final void run() {
                        lambda$onClick$2();
                    }
                }).show();
                break;
            case 10:
                GhostMenuHelper.setGhostMenuVisible(!GhostMenuHelper.isGhostMenuVisible());
                refreshCheckBox(item, position, GhostMenuHelper.isGhostMenuVisible());
                GhostMenuHelper.notifyGhostStateChanged();
                getNotificationCenter().postNotificationName(NotificationCenter.mainUserInfoChanged, new Object[0]);
                break;
            case 11:
                Settings.setReadOnInteract(!Settings.getReadOnInteract());
                refreshCheckBox(item, position, Settings.getReadOnInteract());
                break;
            case 12:
                new ServerReadStatusDialog(getParentActivity(), new Runnable() {
                    @Override
                    public final void run() {
                        lambda$onClick$2();
                    }
                }).show();
                break;
            case 13:
                new ServerReadStatusStyleDialog(getParentActivity(), new Runnable() {
                    @Override
                    public final void run() {
                        lambda$onClick$2();
                    }
                }).show();
                break;
            case 14:
                Settings.setClientSideRead(!Settings.getClientSideRead());
                refreshCheckBox(item, position, Settings.getClientSideRead());
                break;
            case 15:
                new StoryGhostModeDialog(getParentActivity(), new Runnable() {
                    @Override
                    public final void run() {
                        lambda$onClick$2();
                    }
                }).show();
                break;
        }
    }

    /* JADX INFO: renamed from: ni.shikatu.re_extera.settings.newui.GhostFragment$1, reason: invalid class name */
    static /* synthetic */ class AnonymousClass1 {
        static final /* synthetic */ int[] $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds = new int[GhostIds.values().length];

        static {
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_ID.ordinal()] = 1;
            } catch (NoSuchFieldError e) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_HIDE_ONLINE_ID.ordinal()] = 2;
            } catch (NoSuchFieldError e2) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_IMMEDIATE_OFFLINE_ID.ordinal()] = 3;
            } catch (NoSuchFieldError e3) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_HIDE_TYPING_ID.ordinal()] = 4;
            } catch (NoSuchFieldError e4) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_HIDE_READING_ID.ordinal()] = 5;
            } catch (NoSuchFieldError e5) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.GHOST_NO_READ_STORIES_ID.ordinal()] = 6;
            } catch (NoSuchFieldError e6) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.USE_SCHEDULE_ID.ordinal()] = 7;
            } catch (NoSuchFieldError e7) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.EXCLUSIONS_BUTTON_ID.ordinal()] = 8;
            } catch (NoSuchFieldError e8) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.SEND_SILENCE_ID.ordinal()] = 9;
            } catch (NoSuchFieldError e9) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.ADD_GHOST_TO_DRAWER_ID.ordinal()] = 10;
            } catch (NoSuchFieldError e10) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.READ_ON_INTERACT_ID.ordinal()] = 11;
            } catch (NoSuchFieldError e11) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.SERVER_READ_STATUS_ID.ordinal()] = 12;
            } catch (NoSuchFieldError e12) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.SERVER_READ_STATUS_STYLE_ID.ordinal()] = 13;
            } catch (NoSuchFieldError e13) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.CLIENT_SIDE_READ_ID.ordinal()] = 14;
            } catch (NoSuchFieldError e14) {
            }
            try {
                $SwitchMap$ni$shikatu$re_extera$settings$newui$GhostFragment$GhostIds[GhostIds.STORY_GHOST_MODE_ID.ordinal()] = 15;
            } catch (NoSuchFieldError e15) {
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onClick$2() {
        this.listView.adapter.update(true);
    }

    public boolean onLongClick(UItem item, View view, int position, float x, float y) {
        if (item.id > 0 && item.id <= GhostIds.values().length) {
            GhostIds clicked = GhostIds.values()[item.id - 1];
            boolean toggled = false;
            boolean newLocked = false;
            switch (clicked) {
                case GHOST_HIDE_ONLINE_ID:
                    newLocked = !Settings.getHideOnlineLocked();
                    Settings.setHideOnlineLocked(newLocked);
                    GhostMenuHelper.syncOnlineStatus();
                    toggled = true;
                    break;
                case GHOST_IMMEDIATE_OFFLINE_ID:
                    newLocked = !Settings.getImmediateOfflineLocked();
                    Settings.setImmediateOfflineLocked(newLocked);
                    toggled = true;
                    break;
                case GHOST_HIDE_TYPING_ID:
                    newLocked = !Settings.getHideTypingLocked();
                    Settings.setHideTypingLocked(newLocked);
                    toggled = true;
                    break;
                case GHOST_HIDE_READING_ID:
                    newLocked = !Settings.getHideReadingLocked();
                    Settings.setHideReadingLocked(newLocked);
                    toggled = true;
                    break;
                case GHOST_NO_READ_STORIES_ID:
                    newLocked = !Settings.getNoReadStoriesLocked();
                    Settings.setNoReadStoriesLocked(newLocked);
                    toggled = true;
                    break;
            }
            if (toggled) {
                view.performHapticFeedback(VibratorUtils.getType(3), 1);
                item.setLocked(newLocked);
                if (view instanceof org.telegram.ui.Cells.CheckBoxCell) {
                    ((org.telegram.ui.Cells.CheckBoxCell) view).setIcon(newLocked ? Res.drawable("permission_locked", R.drawable.permission_locked) : 0);
                }
                this.listView.adapter.update(false);
                org.telegram.ui.Components.BulletinFactory.of(this).createSimpleBulletin(
                        newLocked ? Res.drawable("permission_locked", R.drawable.permission_locked) : Res.drawable("menu_unlock", R.drawable.menu_unlock),
                        newLocked ? Localization.GHOST_OPTION_PINNED : Localization.GHOST_OPTION_UNPINNED
                ).show();
                return true;
            }
        }

        final String settingLink = SettingsRegistryHelper.getFirstSettingLink(getClass(), item);
        if (TextUtils.isEmpty(settingLink)) {
            return false;
        }
        view.performHapticFeedback(VibratorUtils.getType(3), 1);
        ItemOptions.makeOptions(this, view).add(Res.drawable("msg_copy", R.drawable.msg_copy), LocaleController.getString(Res.string("CopyLink", R.string.CopyLink)), new Runnable() { 
            @Override // java.lang.Runnable
            public final void run() {
                AndroidUtilities.addToClipboard(settingLink);
            }
        }).show();
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    static class SendSilenceDialog {
        private RadioColorCell always;
        private Context context;
        private LinearLayout layout;
        private RadioColorCell never;
        private Runnable onSelect;
        private RadioColorCell onlyWithGhost;

        SendSilenceDialog(Context context, Runnable onSelect) {
            this.context = context;
            this.onSelect = onSelect;
            prepare();
        }

        private void prepare() {
            this.layout = new LinearLayout(this.context);
            this.layout.setOrientation(1);
            this.always = new RadioColorCell(this.context);
            this.always.setTextAndValue(Localization.ALWAYS, Settings.getSendSilence() == Settings.SendSilence.YES.getType());
            this.always.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$0(view);
                }
            });
            this.onlyWithGhost = new RadioColorCell(this.context);
            this.onlyWithGhost.setTextAndValue(Localization.ONLY_WITH_GHOST, Settings.getSendSilence() == Settings.SendSilence.ONLY_WITH_GHOST.getType());
            this.onlyWithGhost.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$1(view);
                }
            });
            this.never = new RadioColorCell(this.context);
            this.never.setTextAndValue(Localization.NEVER, Settings.getSendSilence() == Settings.SendSilence.NO.getType());
            this.never.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$2(view);
                }
            });
            this.layout.addView(this.always);
            this.layout.addView(this.onlyWithGhost);
            this.layout.addView(this.never);
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$prepare$0(View v) {
            Settings.setSendSilence(Settings.SendSilence.YES);
            this.always.setChecked(true, true);
            this.onlyWithGhost.setChecked(false, true);
            this.never.setChecked(false, true);
            this.onSelect.run();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$prepare$1(View v) {
            Settings.setSendSilence(Settings.SendSilence.ONLY_WITH_GHOST);
            this.always.setChecked(false, true);
            this.onlyWithGhost.setChecked(true, true);
            this.never.setChecked(false, true);
            this.onSelect.run();
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$prepare$2(View v) {
            Settings.setSendSilence(Settings.SendSilence.NO);
            this.always.setChecked(false, true);
            this.onlyWithGhost.setChecked(false, true);
            this.never.setChecked(true, true);
            this.onSelect.run();
        }

        public void show() {
            AlertDialog.Builder builder = new AlertDialog.Builder(this.context);
            builder.setView(this.layout);
            builder.setTitle(Localization.SEND_SILENCE);
            builder.show();
        }
    }

    static class UseScheduleDialog {
        private RadioColorCell always;
        private Context context;
        private LinearLayout layout;
        private RadioColorCell never;
        private Runnable onSelect;
        private RadioColorCell onlyWithGhost;

        UseScheduleDialog(Context context, Runnable onSelect) {
            this.context = context;
            this.onSelect = onSelect;
            prepare();
        }

        private void prepare() {
            this.layout = new LinearLayout(this.context);
            this.layout.setOrientation(1);
            this.always = new RadioColorCell(this.context);
            this.always.setTextAndValue(Localization.ALWAYS, Settings.getUseSchedule() == Settings.UseScheduleMode.YES.getType());
            this.always.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$0(view);
                }
            });
            this.onlyWithGhost = new RadioColorCell(this.context);
            this.onlyWithGhost.setTextAndValue(Localization.ONLY_WITH_GHOST, Settings.getUseSchedule() == Settings.UseScheduleMode.ONLY_WITH_GHOST.getType());
            this.onlyWithGhost.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$1(view);
                }
            });
            this.never = new RadioColorCell(this.context);
            this.never.setTextAndValue(Localization.NEVER, Settings.getUseSchedule() == Settings.UseScheduleMode.NO.getType());
            this.never.setOnClickListener(new View.OnClickListener() { 
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    lambda$prepare$2(view);
                }
            });
            this.layout.addView(this.always);
            this.layout.addView(this.onlyWithGhost);
            this.layout.addView(this.never);
        }

        private /* synthetic */ void lambda$prepare$0(View v) {
            Settings.setUseSchedule(Settings.UseScheduleMode.YES);
            this.always.setChecked(true, true);
            this.onlyWithGhost.setChecked(false, true);
            this.never.setChecked(false, true);
            this.onSelect.run();
        }

        private /* synthetic */ void lambda$prepare$1(View v) {
            Settings.setUseSchedule(Settings.UseScheduleMode.ONLY_WITH_GHOST);
            this.always.setChecked(false, true);
            this.onlyWithGhost.setChecked(true, true);
            this.never.setChecked(false, true);
            this.onSelect.run();
        }

        private /* synthetic */ void lambda$prepare$2(View v) {
            Settings.setUseSchedule(Settings.UseScheduleMode.NO);
            this.always.setChecked(false, true);
            this.onlyWithGhost.setChecked(false, true);
            this.never.setChecked(true, true);
            this.onSelect.run();
        }

        public void show() {
            AlertDialog.Builder builder = new AlertDialog.Builder(this.context);
            builder.setView(this.layout);
            builder.setTitle(Localization.USE_SCHEDULE);
            builder.show();
        }
    }

    static class ServerReadStatusDialog {
        private RadioColorCell always;
        private Context context;
        private LinearLayout layout;
        private RadioColorCell never;
        private Runnable onSelect;
        private RadioColorCell onlyWithGhost;

        ServerReadStatusDialog(Context context, Runnable onSelect) {
            this.context = context;
            this.onSelect = onSelect;
            prepare();
        }

        private void prepare() {
            this.layout = new LinearLayout(this.context);
            this.layout.setOrientation(1);
            this.onlyWithGhost = new RadioColorCell(this.context);
            this.onlyWithGhost.setTextAndValue(Localization.ONLY_WITH_GHOST, Settings.getShowServerReadStatus() == 1);
            this.onlyWithGhost.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setShowServerReadStatus(1);
                    onlyWithGhost.setChecked(true, true);
                    always.setChecked(false, true);
                    never.setChecked(false, true);
                    onSelect.run();
                }
            });
            this.always = new RadioColorCell(this.context);
            this.always.setTextAndValue(Localization.ALWAYS, Settings.getShowServerReadStatus() == 2);
            this.always.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setShowServerReadStatus(2);
                    always.setChecked(true, true);
                    onlyWithGhost.setChecked(false, true);
                    never.setChecked(false, true);
                    onSelect.run();
                }
            });
            this.never = new RadioColorCell(this.context);
            this.never.setTextAndValue(Localization.NEVER, Settings.getShowServerReadStatus() == 0);
            this.never.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setShowServerReadStatus(0);
                    never.setChecked(true, true);
                    onlyWithGhost.setChecked(false, true);
                    always.setChecked(false, true);
                    onSelect.run();
                }
            });
            this.layout.addView(this.onlyWithGhost);
            this.layout.addView(this.always);
            this.layout.addView(this.never);
        }

        public void show() {
            AlertDialog.Builder builder = new AlertDialog.Builder(this.context);
            builder.setView(this.layout);
            builder.setTitle(Localization.SERVER_READ_STATUS);
            builder.show();
        }
    }

    static class ServerReadStatusStyleDialog {
        private Context context;
        private LinearLayout layout;
        private Runnable onSelect;
        private RadioColorCell unreadOnly;
        private RadioColorCell both;

        ServerReadStatusStyleDialog(Context context, Runnable onSelect) {
            this.context = context;
            this.onSelect = onSelect;
            prepare();
        }

        private void prepare() {
            this.layout = new LinearLayout(this.context);
            this.layout.setOrientation(1);
            this.unreadOnly = new RadioColorCell(this.context);
            this.unreadOnly.setTextAndValue(Localization.SERVER_READ_STATUS_UNREAD_ONLY, Settings.getServerReadStatusStyle() == 0);
            this.unreadOnly.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setServerReadStatusStyle(0);
                    unreadOnly.setChecked(true, true);
                    both.setChecked(false, true);
                    onSelect.run();
                }
            });
            this.both = new RadioColorCell(this.context);
            this.both.setTextAndValue(Localization.SERVER_READ_STATUS_BOTH, Settings.getServerReadStatusStyle() == 1);
            this.both.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setServerReadStatusStyle(1);
                    both.setChecked(true, true);
                    unreadOnly.setChecked(false, true);
                    onSelect.run();
                }
            });
            this.layout.addView(this.unreadOnly);
            this.layout.addView(this.both);
        }

        public void show() {
            AlertDialog.Builder builder = new AlertDialog.Builder(this.context);
            builder.setView(this.layout);
            builder.setTitle(Localization.SERVER_READ_STATUS_STYLE);
            builder.show();
        }
    }

    static class StoryGhostModeDialog {
        private RadioColorCell never;
        private RadioColorCell ask;
        private RadioColorCell always;
        private Context context;
        private LinearLayout layout;
        private Runnable onSelect;

        StoryGhostModeDialog(Context context, Runnable onSelect) {
            this.context = context;
            this.onSelect = onSelect;
            prepare();
        }

        private void prepare() {
            this.layout = new LinearLayout(this.context);
            this.layout.setOrientation(1);
            int current = Settings.getStoryGhostMode();

            this.never = new RadioColorCell(this.context);
            this.never.setTextAndValue(Localization.NEVER, current == 0);
            this.never.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setStoryGhostMode(0);
                    never.setChecked(true, true);
                    ask.setChecked(false, true);
                    always.setChecked(false, true);
                    if (onSelect != null) onSelect.run();
                }
            });

            this.ask = new RadioColorCell(this.context);
            this.ask.setTextAndValue(Localization.ASK, current == 1);
            this.ask.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setStoryGhostMode(1);
                    never.setChecked(false, true);
                    ask.setChecked(true, true);
                    always.setChecked(false, true);
                    if (onSelect != null) onSelect.run();
                }
            });

            this.always = new RadioColorCell(this.context);
            this.always.setTextAndValue(Localization.ALWAYS, current == 2);
            this.always.setOnClickListener(new View.OnClickListener() {
                @Override
                public final void onClick(View view) {
                    Settings.setStoryGhostMode(2);
                    never.setChecked(false, true);
                    ask.setChecked(false, true);
                    always.setChecked(true, true);
                    if (onSelect != null) onSelect.run();
                }
            });

            this.layout.addView(this.never);
            this.layout.addView(this.ask);
            this.layout.addView(this.always);
        }

        public void show() {
            AlertDialog.Builder builder = new AlertDialog.Builder(this.context);
            builder.setView(this.layout);
            builder.setTitle(Localization.STORY_GHOST_MODE);
            builder.show();
        }
    }
}
