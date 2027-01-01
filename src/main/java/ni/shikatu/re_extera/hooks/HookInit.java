package ni.shikatu.re_extera.hooks;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import androidx.collection.LongSparseArray;
import com.exteragram.messenger.pillstack.core.PillRegistry;
import com.exteragram.messenger.plugins.Plugin;
import com.exteragram.messenger.plugins.PythonPluginsEngine;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.localization.Localization;
import ni.shikatu.re_extera.hooks.chatactivity.AddToSelectedMessagesHook;
import ni.shikatu.re_extera.hooks.chatactivity.HasSelectedNoForwardsMessage;
import ni.shikatu.re_extera.hooks.chatactivity.IsPeerNoForwards;
import ni.shikatu.re_extera.hooks.chatactivity.NotificationCenterDidLoad;
import ni.shikatu.re_extera.hooks.chatactivity.ProcessDeletedMessages;
import ni.shikatu.re_extera.hooks.chatactivity.ProcessNewMessages;
import ni.shikatu.re_extera.hooks.chatactivity.exclusions.FragmentCreate;
import ni.shikatu.re_extera.hooks.chatactivity.menuhook.CreateMenuHook;
import ni.shikatu.re_extera.hooks.chatactivity.menuhook.FillMessageMenu;
import ni.shikatu.re_extera.hooks.chatactivity.menuhook.ProcessSelectedOption;
import ni.shikatu.re_extera.hooks.chatactivity.secretmedia.SendSecretMediaDelete;
import ni.shikatu.re_extera.hooks.chatactivity.secretmedia.SendSecretMessageRead;
import ni.shikatu.re_extera.hooks.chatmessagecell.DidPressButton;
import ni.shikatu.re_extera.hooks.chatmessagecell.MeasureTime;
import ni.shikatu.re_extera.hooks.chatmessagecell.SecretVoicePlayerDismiss;
import ni.shikatu.re_extera.hooks.connectionsmanager.SendRequest;
import ni.shikatu.re_extera.hooks.dialogcell.FilterDialogCellPreview;
import ni.shikatu.re_extera.hooks.dialogsactivity.DialogsActivityHook;
import ni.shikatu.re_extera.hooks.dialogsactivity.GetDialogsArray;
import ni.shikatu.re_extera.hooks.fileloader.PreventDeletedStreamLoop;
import ni.shikatu.re_extera.hooks.messagesstorage.DeleteDialogHook;
import ni.shikatu.re_extera.hooks.messagescontroller.DeleteDialogControllerHook;
import ni.shikatu.re_extera.hooks.messagesstorage.DeleteMessagesRangeHook;
import ni.shikatu.re_extera.hooks.messagesstorage.MarkMessagesAsDeletedInternal;
import ni.shikatu.re_extera.hooks.messagesstorage.MarkMessagesAsDeletedInternalRange;
import ni.shikatu.re_extera.hooks.messagesstorage.UpdateDialogsWithDeletedMessages;
import ni.shikatu.re_extera.hooks.flagsecure.FlagSecureReasonAttach;
import ni.shikatu.re_extera.hooks.flagsecure.WindowManagerImpl;
import ni.shikatu.re_extera.hooks.flagsecure.WindowSetFlags;
import ni.shikatu.re_extera.hooks.messageobject.CanDeleteMessage;
import ni.shikatu.re_extera.hooks.messageobject.CanForwardMessage;
import ni.shikatu.re_extera.hooks.messagescontroller.CheckDeletingTask;
import ni.shikatu.re_extera.hooks.messagescontroller.DeleteMessages;
import ni.shikatu.re_extera.hooks.messagescontroller.FilterShadowbannedDialogs;
import ni.shikatu.re_extera.hooks.messagescontroller.IsChatNoForwards;
import ni.shikatu.re_extera.hooks.messagescontroller.IsUserNoForwards;
import ni.shikatu.re_extera.hooks.messagescontroller.ProcessLoadedDialogs;
import ni.shikatu.re_extera.hooks.messagescontroller.ProcessUpdates;
import ni.shikatu.re_extera.hooks.messagescontroller.PreserveOneTimeMessages;
import ni.shikatu.re_extera.hooks.messagescontroller.SortDialogsHook;
import ni.shikatu.re_extera.hooks.navigation.AppNavigationGhostEditorHook;
import ni.shikatu.re_extera.hooks.navigation.DrawerMenuGhostHook;
import ni.shikatu.re_extera.hooks.notificationmanager.FilterShadowbannedNotifications;
import ni.shikatu.re_extera.hooks.notificationmanager.RemoveDeletedMessagesFromNotification;
import ni.shikatu.re_extera.hooks.pluginsengine.OpenSettingsHook;
import ni.shikatu.re_extera.hooks.profileactivity.ProfileMenuShadowban;
import ni.shikatu.re_extera.hooks.profileactivity.UpdateProfileData;
import ni.shikatu.re_extera.hooks.sendmessageshelper.SendMessage;
import ni.shikatu.re_extera.hooks.sendmessageshelper.SendMessageForwardHook;
import ni.shikatu.re_extera.hooks.userconfig.isPremium;
import ni.shikatu.re_extera.hooks.usercell.HideOwnOnlineStatus;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.GhostMenuHelper;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.FileStreamLoadOperation;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.FlagSecureReason;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessageSuggestionParams;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.R;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.ui.Cells.ManageChatUserCell;
import org.telegram.ui.Cells.UserCell;
import org.telegram.ui.Cells.UserCell2;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.ProfileActivity;
import org.telegram.ui.SecretVoicePlayer;

public final class HookInit {
    private final ArrayList<XC_MethodHook.Unhook> hooks = new ArrayList<>();
    public XC_MethodHook.Unhook sendRequestHook;
    private NotificationCenter.NotificationCenterDelegate activeAccountObserver;
    private NotificationCenter.NotificationCenterDelegate fileLoadedObserver;
    private final ArrayList<Integer> fileLoadedAccounts = new ArrayList<>();

    /* JADX INFO: Access modifiers changed from: private */
    @FunctionalInterface
    interface HookRegistrar {
        XC_MethodHook.Unhook register() throws Throwable;
    }

    public static boolean isActive = true;

    public void init() {
        isActive = true;
        try {
            startIntercepting();
        } catch (Exception e) {
            Main.log("Fail on startIntercepting: %s", e.getMessage());
        }
    }

    private void addHook(XC_MethodHook.Unhook hook) {
        if (hook != null) {
            this.hooks.add(hook);
        }
    }

    private void tryAddHook(String name, HookRegistrar registrar) {
        try {
            addHook(registrar.register());
        } catch (Throwable e) {
            Main.log("Failed to hook %s: %s", name, e.getMessage());
        }
    }

    private void tryHook(String name, final Class<?> clazz, final String methodName, final XC_MethodHook hook, final Class<?>... parameterTypes) {
        tryAddHook(name, new HookRegistrar() { 
            @Override // ni.shikatu.re_extera.hooks.HookInit.HookRegistrar
            public final XC_MethodHook.Unhook register() {
                try {
                    return XposedBridge.hookMethod(clazz.getDeclaredMethod(methodName, parameterTypes), hook);
                } catch (NoSuchMethodException e) {
                    throw new RuntimeException(e);
                }
            }
        });
    }

    private void tryHookByArgCount(String name, final Class<?> clazz, final String methodName, final int paramCount, final XC_MethodHook hook) {
        tryAddHook(name, new HookRegistrar() {
            @Override
            public final XC_MethodHook.Unhook register() {
                java.lang.reflect.Method m = ni.shikatu.re_extera.utils.HookLookup.findByArgCount(clazz, methodName, paramCount);
                if (m == null) {
                    ni.shikatu.re_extera.utils.HookLookup.logMiss(name, clazz, methodName);
                    throw new RuntimeException(new NoSuchMethodException(clazz.getName() + "." + methodName + " with " + paramCount + " args"));
                }
                return XposedBridge.hookMethod(m, hook);
            }
        });
    }

    private void tryHookByMinArgCount(String name, final Class<?> clazz, final String methodName, final int minParamCount, final XC_MethodHook hook) {
        tryAddHook(name, new HookRegistrar() {
            @Override
            public final XC_MethodHook.Unhook register() {
                java.lang.reflect.Method m = ni.shikatu.re_extera.utils.HookLookup.findByMinArgCount(clazz, methodName, minParamCount);
                if (m == null) {
                    ni.shikatu.re_extera.utils.HookLookup.logMiss(name, clazz, methodName);
                    throw new RuntimeException(new NoSuchMethodException(clazz.getName() + "." + methodName + " with >= " + minParamCount + " args"));
                }
                return XposedBridge.hookMethod(m, hook);
            }
        });
    }

    private void tryHookByTypes(String name, final Class<?> clazz, final String methodName, final XC_MethodHook hook, final String... specs) {
        tryAddHook(name, new HookRegistrar() {
            @Override
            public final XC_MethodHook.Unhook register() {
                for (java.lang.reflect.Method m : clazz.getDeclaredMethods()) {
                    if (!m.getName().equals(methodName)) continue;
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length != specs.length) continue;
                    boolean ok = true;
                    for (int i = 0; i < pts.length; i++) {
                        if (!ni.shikatu.re_extera.utils.TlCompat.parameterMatches(pts[i], specs[i])) {
                            ok = false;
                            break;
                        }
                    }
                    if (ok) {
                        m.setAccessible(true);
                        return XposedBridge.hookMethod(m, hook);
                    }
                }
                ni.shikatu.re_extera.utils.HookLookup.logMiss(name, clazz, methodName);
                throw new RuntimeException(new NoSuchMethodException(clazz.getName() + "." + methodName + " by types"));
            }
        });
    }

    public void startSendRequestHook() {
        int hooked = 0;
        for (java.lang.reflect.Method method : ConnectionsManager.class.getDeclaredMethods()) {
            Class<?>[] parameterTypes = method.getParameterTypes();
            if (!"sendRequestInternal".equals(method.getName()) || parameterTypes.length == 0 || !TLObject.class.isAssignableFrom(parameterTypes[0])) {
                continue;
            }
            try {
                method.setAccessible(true);
                XC_MethodHook.Unhook unhook = XposedBridge.hookMethod(method, new SendRequest());
                addHook(unhook);
                if (this.sendRequestHook == null) {
                    this.sendRequestHook = unhook;
                }
                hooked++;
            } catch (Throwable e) {
                Main.log("Failed to hook ConnectionsManager.%s: %s", method.getName(), e.getMessage());
            }
        }
        if (hooked == 0) {
            Main.log("Failed to find ConnectionsManager.sendRequestInternal", new Object[0]);
        }
    }

    public void startIntercepting() {
        startSendRequestHook();
        tryHookByTypes("MessagesController.processUpdates", MessagesController.class, "processUpdates", new ProcessUpdates(), "TLGen_Updates", "boolean");
        tryHook("MessagesController.processUpdateArray", MessagesController.class, "processUpdateArray", new PreserveOneTimeMessages(), ArrayList.class, ArrayList.class, ArrayList.class, Boolean.TYPE, Integer.TYPE);
        tryHook("MessagesController.putUsers", MessagesController.class, "putUsers", new ni.shikatu.re_extera.hooks.messagescontroller.PutUsers(), ArrayList.class, Boolean.TYPE);
        tryHook("MessagesController.putUsers(3arg)", MessagesController.class, "putUsers", new ni.shikatu.re_extera.hooks.messagescontroller.PutUsers(), ArrayList.class, Boolean.TYPE, Integer.TYPE);
        tryHookByTypes("MessagesController.isChatNoForwards(Chat)", MessagesController.class, "isChatNoForwards", new IsChatNoForwards(), "TLGen_Chat");
        tryHook("MessagesController.isChatNoForwards(long)", MessagesController.class, "isChatNoForwards", new IsChatNoForwards(), Long.TYPE);
        tryHookByTypes("MessagesController.isUserNoForwards", MessagesController.class, "isUserNoForwards", new IsUserNoForwards(), "TLGen_UserFull");
        tryHook("MessagesController.isUserNoForwards(long)", MessagesController.class, "isUserNoForwards", new IsUserNoForwards(), Long.TYPE);
        tryHook("MessagesController.isPeerNoForwards(long)", MessagesController.class, "isPeerNoForwards", new IsPeerNoForwards(), Long.TYPE);
        tryHook("MessagesController.checkDeletingTask", MessagesController.class, "checkDeletingTask", new CheckDeletingTask(), Boolean.TYPE);
        tryHookByMinArgCount("MessagesController.deleteMessages", MessagesController.class, "deleteMessages", 7, new DeleteMessages());
        tryHook("MessagesController.getDialogs", MessagesController.class, "getDialogs", new FilterShadowbannedDialogs(), Integer.TYPE);
        tryHook("MessagesController.sortDialogs", MessagesController.class, "sortDialogs", new SortDialogsHook(), LongSparseArray.class);
        tryHookByTypes("MessagesController.processLoadedDialogs", MessagesController.class, "processLoadedDialogs", new ProcessLoadedDialogs(), "TLGen_messages_Dialogs", "java.util.ArrayList", "java.util.ArrayList", "int", "int", "int", "int", "boolean", "boolean", "boolean");
        tryHook("SecretVoicePlayer.dismiss", SecretVoicePlayer.class, "dismiss", new SecretVoicePlayerDismiss(), new Class[0]);
        // Telegram 12.9.0 changed method signatures and obfuscated internal methods.
        // markMessagesAsDeleted: (long, ArrayList, boolean, boolean, int, int)
        tryHook("MessagesStorage.markMessagesAsDeleted", MessagesStorage.class, "markMessagesAsDeleted", new MarkMessagesAsDeletedInternal(), Long.TYPE, ArrayList.class, Boolean.TYPE, Boolean.TYPE, Integer.TYPE, Integer.TYPE);
        // Fallbacks for older Telegram versions
        tryHook("MessagesStorage.markMessagesAsDeletedInternal", MessagesStorage.class, "markMessagesAsDeletedInternal", new MarkMessagesAsDeletedInternal(), Long.TYPE, ArrayList.class, Boolean.TYPE, Integer.TYPE, Integer.TYPE);
        // Range deletions: markMessagesAsDeleted(long did, int maxMid, boolean isChannel, boolean isTopic)
        tryHook("MessagesStorage.markMessagesAsDeleted(range)", MessagesStorage.class, "markMessagesAsDeleted", new MarkMessagesAsDeletedInternalRange(), Long.TYPE, Integer.TYPE, Boolean.TYPE, Boolean.TYPE);
        tryHook("MessagesStorage.markMessagesAsDeletedInternal(range)", MessagesStorage.class, "markMessagesAsDeletedInternal", new MarkMessagesAsDeletedInternalRange(), Long.TYPE, Integer.TYPE, Boolean.TYPE);
        // Set ThreadLocal flag for entire deleteMessagesRange call to skip stack trace scanning in range hooks
        tryHook("MessagesController.deleteMessagesRange", MessagesController.class, "deleteMessagesRange", new DeleteMessagesRangeHook(), Long.TYPE, Long.TYPE, Integer.TYPE, Integer.TYPE, Boolean.TYPE, Runnable.class);
        tryHook("MessagesController.deleteDialog", MessagesController.class, "deleteDialog", new DeleteDialogControllerHook(), Long.TYPE, Integer.TYPE, Boolean.TYPE);
        tryHook("MessagesStorage.deleteDialog", MessagesStorage.class, "deleteDialog", new DeleteDialogHook(), Long.TYPE, Integer.TYPE);

        // updateDialogsWithDeletedMessages: (long, long, ArrayList, ArrayList)
        tryHook("MessagesStorage.updateDialogsWithDeletedMessages", MessagesStorage.class, "updateDialogsWithDeletedMessages", new UpdateDialogsWithDeletedMessages(), Long.TYPE, Long.TYPE, ArrayList.class, ArrayList.class);
        // Fallbacks for older Telegram versions
        tryHook("MessagesStorage.updateDialogsWithDeletedMessages_old", MessagesStorage.class, "updateDialogsWithDeletedMessages", new UpdateDialogsWithDeletedMessages(), Long.TYPE, Long.TYPE, ArrayList.class, ArrayList.class, Boolean.TYPE);
        tryHook("MessagesStorage.updateDialogsWithDeletedMessagesInternal", MessagesStorage.class, "updateDialogsWithDeletedMessagesInternal", new UpdateDialogsWithDeletedMessages(), Long.TYPE, Long.TYPE, ArrayList.class, ArrayList.class);
        tryHook("ChatMessageCell.didPressButton", ChatMessageCell.class, "didPressButton", new DidPressButton(), Boolean.TYPE, Boolean.TYPE);
        tryHook("ChatMessageCell.measureTime", ChatMessageCell.class, "measureTime", new MeasureTime(), MessageObject.class);
        tryHookByArgCount("FileLoader.loadStreamFile", FileLoader.class, "loadStreamFile", 8, new PreventDeletedStreamLoop.LoadStreamFileHook());
        tryHookByArgCount("FileStreamLoadOperation.open", FileStreamLoadOperation.class, "open", 1, new PreventDeletedStreamLoop.OpenHook());
        tryHook("UserConfig.isPremium", UserConfig.class, "isPremium", new isPremium(), new Class[0]);
        tryHookByArgCount("UserConfig.setCurrentUser", UserConfig.class, "setCurrentUser", 1, new isPremium.SetCurrentUserHook());
        tryHookByArgCount("MessagesController.putUser(2arg)", MessagesController.class, "putUser", 2, new isPremium.PutUserHook());
        tryHookByArgCount("MessagesController.putUser(3arg)", MessagesController.class, "putUser", 3, new isPremium.PutUserHook());
        tryHookByArgCount("MessagesController.putUsers(premium)", MessagesController.class, "putUsers", 2, new isPremium.PutUsersHook());
        tryHookByArgCount("MessagesController.putUsers(premium,3arg)", MessagesController.class, "putUsers", 3, new isPremium.PutUsersHook());
        tryHookByArgCount("MessagesStorage.putUsersInternal", MessagesStorage.class, "putUsersInternal", 1, new isPremium.PutUsersInternalHook());
        for (final java.lang.reflect.Method saveConfigLambda : isPremium.findSaveConfigLambdas()) {
            tryAddHook("UserConfig." + saveConfigLambda.getName(), new HookRegistrar() {
                @Override
                public XC_MethodHook.Unhook register() {
                    return XposedBridge.hookMethod(saveConfigLambda, new isPremium.SaveConfigHook());
                }
            });
        }
        try {
            Class<?> clazz = Class.forName("android.view.WindowManagerImpl");
            tryHook("WindowManagerImpl.addView", clazz, "addView", new WindowManagerImpl(), View.class, ViewGroup.LayoutParams.class);
        } catch (ClassNotFoundException e) {
            Main.log("WindowManagerImpl not found: %s", e.getMessage());
        }
        tryHook("Window.setFlags", Window.class, "setFlags", new WindowSetFlags(), Integer.TYPE, Integer.TYPE);
        tryHook("FlagSecureReason.attach", FlagSecureReason.class, "attach", new FlagSecureReasonAttach(), new Class[0]);
        tryHook("SendMessagesHelper.sendMessage(params)", SendMessagesHelper.class, "sendMessage", new SendMessage(), SendMessagesHelper.SendMessageParams.class);
        tryHook("SendMessagesHelper.sendMessage(forwards)", SendMessagesHelper.class, "sendMessage", new SendMessageForwardHook(), ArrayList.class, Long.TYPE, Boolean.TYPE, Boolean.TYPE, Boolean.TYPE, Integer.TYPE, Integer.TYPE, MessageObject.class, Integer.TYPE, Long.TYPE, Long.TYPE, MessageSuggestionParams.class);
        tryHook("NotificationsController.removeDeletedMessagesFromNotifications", NotificationsController.class, "removeDeletedMessagesFromNotifications", new RemoveDeletedMessagesFromNotification(), LongSparseArray.class, Boolean.TYPE);
        tryHook("NotificationsController.processNewMessages", NotificationsController.class, "processNewMessages", new FilterShadowbannedNotifications(), ArrayList.class, Boolean.TYPE, Boolean.TYPE, CountDownLatch.class);
        tryHookByTypes("MessageObject.canDeleteMessage", MessageObject.class, "canDeleteMessage", new CanDeleteMessage(), "boolean", "TLGen_Chat");
        tryHook("MessageObject.canForwardMessage", MessageObject.class, "canForwardMessage", new CanForwardMessage(), new Class[0]);
        tryHook("ChatActivity.isPeerNoForwards", ChatActivity.class, "isPeerNoForwards", new IsPeerNoForwards(), new Class[0]);
        tryHookByMinArgCount("ChatActivity.createMenu", ChatActivity.class, "createMenu", 6, new CreateMenuHook());
        tryHookByMinArgCount("ChatActivity.addToSelectedMessages", ChatActivity.class, "addToSelectedMessages", 2, new AddToSelectedMessagesHook());
        tryHook("ChatActivity.fillMessageMenu", ChatActivity.class, "fillMessageMenu", new FillMessageMenu(), MessageObject.class, ArrayList.class, ArrayList.class, ArrayList.class);
        tryHook("ChatActivity.processSelectedOption", ChatActivity.class, "processSelectedOption", new ProcessSelectedOption(), Integer.TYPE);
        tryHookByTypes("LocaleController.formatUserStatus", LocaleController.class, "formatUserStatus", new ni.shikatu.re_extera.hooks.localecontroller.FormatUserStatus(), "int", "TLGen_User", "boolean[]", "boolean[]", "boolean[]");
        tryHookByTypes("LocaleController.formatUserStatus(4arg)", LocaleController.class, "formatUserStatus", new ni.shikatu.re_extera.hooks.localecontroller.FormatUserStatus(), "int", "TLGen_User", "boolean[]", "boolean[]");
        tryHook("ChatActivity.createView", ChatActivity.class, "createView", new FragmentCreate(), Context.class);
        tryHook("ChatActivity.hasSelectedNoforwardsMessage", ChatActivity.class, "hasSelectedNoforwardsMessage", new HasSelectedNoForwardsMessage(), new Class[0]);
        tryHook("ChatActivity.sendSecretMediaDelete", ChatActivity.class, "sendSecretMediaDelete", new SendSecretMediaDelete(), MessageObject.class);
        tryHook("ChatActivity.sendSecretMessageRead", ChatActivity.class, "sendSecretMessageRead", new SendSecretMessageRead(), MessageObject.class, Boolean.TYPE);
        tryHook("MessagesController.markMentionMessageAsRead", MessagesController.class, "markMentionMessageAsRead", new ni.shikatu.re_extera.hooks.messagescontroller.MarkMentionMessageAsReadHook(), Integer.TYPE, Long.TYPE, Long.TYPE);
        tryHook("ChatActivity.processDeletedMessages", ChatActivity.class, "processDeletedMessages", new ProcessDeletedMessages(), ArrayList.class, Long.TYPE, Boolean.TYPE, Boolean.TYPE);
        tryHook("ChatActivity.processNewMessages", ChatActivity.class, "processNewMessages", new ProcessNewMessages(), ArrayList.class, Boolean.TYPE);
        tryHook("ChatActivity.didReceivedNotification", ChatActivity.class, "didReceivedNotification", new NotificationCenterDidLoad(), Integer.TYPE, Integer.TYPE, Object[].class);
        tryHook("DialogCell.update", DialogCell.class, "update", new FilterDialogCellPreview(), Integer.TYPE, Boolean.TYPE);
        tryHook("ManageChatUserCell.update", ManageChatUserCell.class, "update", new HideOwnOnlineStatus(), Integer.TYPE);
        tryHook("UserCell.update", UserCell.class, "update", new HideOwnOnlineStatus(), Integer.TYPE);
        tryHook("UserCell2.update", UserCell2.class, "update", new HideOwnOnlineStatus(), Integer.TYPE);
        tryHook("DialogsActivity.getDialogsArray", DialogsActivity.class, "getDialogsArray", new GetDialogsArray(), Integer.TYPE, Integer.TYPE, Integer.TYPE, Boolean.TYPE);
        tryHook("DialogsActivity.addMainMenuConfiguredItems", DialogsActivity.class, "addMainMenuConfiguredItems", new DialogsActivityHook(DialogsActivityHook.Mode.ADD_ITEMS), ItemOptions.class);
        tryHook("DialogsActivity.addMainMenuConfiguredItem", DialogsActivity.class, "addMainMenuConfiguredItem", new DialogsActivityHook(DialogsActivityHook.Mode.ADD_ITEM), ItemOptions.class, Integer.TYPE);
        
        // exteraGram 13.2.2 moved MainMenuHelper from utils.chats to drawer.
        // Keep the legacy package as a fallback for older clients.
        Class<?> mainMenuHelperClass = null;
        String[] mainMenuHelperPackages = {
                "com.exteragram.messenger.drawer.MainMenuHelper",
                "com.exteragram.messenger.utils.chats.MainMenuHelper"
        };
        for (String packageName : mainMenuHelperPackages) {
            try {
                mainMenuHelperClass = Class.forName(packageName);
                break;
            } catch (ClassNotFoundException ignored) {
            }
        }
        if (mainMenuHelperClass != null) {
            try {
                Class<?> menuContextClass = Class.forName(mainMenuHelperClass.getName() + "$MenuContext");

                // Hook 2-argument version
                tryHook("MainMenuHelper.addConfiguredItemOptions", mainMenuHelperClass, "addConfiguredItemOptions", new DialogsActivityHook(DialogsActivityHook.Mode.ADD_ITEMS), ItemOptions.class, menuContextClass);
                // Hook 3-argument version (used by MainTabsActivity)
                tryHook("MainMenuHelper.addConfiguredItemOptions(IntPredicate)", mainMenuHelperClass, "addConfiguredItemOptions", new DialogsActivityHook(DialogsActivityHook.Mode.ADD_ITEMS), ItemOptions.class, menuContextClass, java.util.function.IntPredicate.class);

                tryHook("MainMenuHelper.addConfiguredItemOption", mainMenuHelperClass, "addConfiguredItemOption", new DialogsActivityHook(DialogsActivityHook.Mode.ADD_ITEM), ItemOptions.class, menuContextClass, Integer.TYPE);
            } catch (ClassNotFoundException e) {
                Main.log("MainMenuHelper$MenuContext not found: %s", e.getMessage());
            }
        } else {
            Main.log("MainMenuHelper not found, using legacy DialogsActivity hooks only");
        }

        // exteraGram 13.2.2 moved the menu layout to MainMenuLayout and sanitizes
        // unknown ids on load. Restore the virtual ghost entry after sanitizing.
        try {
            Class<?> mainMenuLayoutClass = Class.forName("com.exteragram.messenger.drawer.MainMenuLayout");
            tryHook("MainMenuLayout.sanitizeMenu", mainMenuLayoutClass, "sanitizeMenu", new XC_MethodHook() {
                @Override
                public void afterHookedMethod(MethodHookParam param) {
                    GhostMenuHelper.onMenuSanitized();
                }
            }, new Class[0]);
        } catch (ClassNotFoundException ignored) {
        }
        try {
            Class<?> exteraConfigClass = Class.forName("com.exteragram.messenger.ExteraConfig");
            tryHook("ExteraConfig.sanitizeMenu", exteraConfigClass, "sanitizeMenu", new XC_MethodHook() {
                @Override
                public void afterHookedMethod(MethodHookParam param) {
                    GhostMenuHelper.onMenuSanitized();
                }
            }, new Class[0]);
        } catch (ClassNotFoundException ignored) {
        }
        tryHook("ProfileActivity.updateProfileData", ProfileActivity.class, "updateProfileData", new UpdateProfileData(), Boolean.TYPE);
        tryHook("MessagesController.getSponsoredMessages", MessagesController.class, "getSponsoredMessages", new ni.shikatu.re_extera.hooks.messagescontroller.DisableAds(), Long.TYPE);
        
        tryHookByTypes("UserObject.getColorId", org.telegram.messenger.UserObject.class, "getColorId", new ni.shikatu.re_extera.hooks.peercolor.DisableColoredReplies.UserColorId(), "TLGen_User");
        tryHookByTypes("UserObject.getEmojiId", org.telegram.messenger.UserObject.class, "getEmojiId", new ni.shikatu.re_extera.hooks.peercolor.DisableColoredReplies.UserEmojiId(), "TLGen_User");
        tryHookByTypes("ChatObject.getColorId", org.telegram.messenger.ChatObject.class, "getColorId", new ni.shikatu.re_extera.hooks.peercolor.DisableColoredReplies.ChatColorId(), "TLGen_Chat");
        tryHookByTypes("ChatObject.getEmojiId", org.telegram.messenger.ChatObject.class, "getEmojiId", new ni.shikatu.re_extera.hooks.peercolor.DisableColoredReplies.ChatEmojiId(), "TLGen_Chat");
        
        tryHook("ChatMessageCell.setMessageObject", org.telegram.ui.Cells.ChatMessageCell.class, "setMessageObject", new ni.shikatu.re_extera.hooks.chatmessagecell.TransparentDeletedMessages(), MessageObject.class, MessageObject.GroupedMessages.class, Boolean.TYPE, Boolean.TYPE, Boolean.TYPE, Boolean.TYPE);
        tryHook("ChatMessageCell.onMeasure", org.telegram.ui.Cells.ChatMessageCell.class, "onMeasure", new ni.shikatu.re_extera.hooks.chatmessagecell.HideFilteredCell(), Integer.TYPE, Integer.TYPE);
        tryHook("ChatMessageCell.setAlpha", org.telegram.ui.Cells.ChatMessageCell.class, "setAlpha", new ni.shikatu.re_extera.hooks.chatmessagecell.TransparentDeletedMessagesAlpha(), Float.TYPE);
        
        tryHookByArgCount("StoryViewer.open(9)", org.telegram.ui.Stories.StoryViewer.class, "open", 9, new ni.shikatu.re_extera.hooks.storyviewer.StoryViewerHook.OpenHook());
        tryHookByArgCount("StoryViewer.open(8)", org.telegram.ui.Stories.StoryViewer.class, "open", 8, new ni.shikatu.re_extera.hooks.storyviewer.StoryViewerHook.OpenHook());
        tryHook("StoryViewer.close", org.telegram.ui.Stories.StoryViewer.class, "close", new ni.shikatu.re_extera.hooks.storyviewer.StoryViewerHook.CloseHook(), Boolean.TYPE);
        tryHook("StoryViewer.instantClose", org.telegram.ui.Stories.StoryViewer.class, "instantClose", new ni.shikatu.re_extera.hooks.storyviewer.StoryViewerHook.CloseHook(), new Class[0]);
        tryHook("StoryViewer.allowScreenshots", org.telegram.ui.Stories.StoryViewer.class, "allowScreenshots", new ni.shikatu.re_extera.hooks.storyviewer.StorySaveHooks.AllowScreenshotsHook(), Boolean.TYPE);
        tryHook("StoryItemHolder.allowScreenshots", org.telegram.ui.Stories.PeerStoriesView.StoryItemHolder.class, "allowScreenshots", new ni.shikatu.re_extera.hooks.storyviewer.StorySaveHooks.HolderAllowScreenshotsHook(), new Class[0]);
        tryHook("PeerStoriesView.saveToGallery", org.telegram.ui.Stories.PeerStoriesView.class, "saveToGallery", new ni.shikatu.re_extera.hooks.storyviewer.StorySaveHooks.SaveToGalleryHook(), new Class[0]);
        registerFileLoadedObserver();
        
        tryHook("MessagesController.markDialogAsRead", MessagesController.class, "markDialogAsRead", new ni.shikatu.re_extera.hooks.messagescontroller.MarkDialogAsRead(), Long.TYPE, Integer.TYPE, Integer.TYPE, Integer.TYPE, Boolean.TYPE, Long.TYPE, Integer.TYPE, Boolean.TYPE, Integer.TYPE);
        
        tryHook("ConnectionsManager.setAppPaused", org.telegram.tgnet.ConnectionsManager.class, "setAppPaused", new ni.shikatu.re_extera.hooks.connectionsmanager.WorkInBackground(), Boolean.TYPE, Boolean.TYPE);
        
        tryHook("ProfileActivity.createActionBarMenu", ProfileActivity.class, "createActionBarMenu", new ProfileMenuShadowban(), Boolean.TYPE);
        GhostMenuHelper.registerPluginMenuItem();
        registerGhostPill();

        try {
            Class<?> drawerMenuViewClass = Class.forName("com.exteragram.messenger.drawer.DrawerMenuView");
            tryHook("DrawerMenuView.rebuildMenu", drawerMenuViewClass, "rebuildMenu", new DrawerMenuGhostHook(), Integer.TYPE, BaseFragment.class);
        } catch (ClassNotFoundException ignored) {
        }

        try {
            Class<?> drawerMenuItemViewClass = Class.forName("com.exteragram.messenger.drawer.DrawerMenuItemView");
            tryHook("DrawerMenuItemView.setMenuItem", drawerMenuItemViewClass, "setMenuItem", new XC_MethodHook() {
                @Override
                public void afterHookedMethod(MethodHookParam param) {
                    try {
                        int id = (Integer) param.args[0];
                        if (id == GhostMenuHelper.GHOST_MENU_ITEM_ID) {
                            GhostMenuHelper.fixGhostIconScale((View) param.thisObject);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }, Integer.TYPE, Integer.TYPE, Integer.TYPE, CharSequence.class);
        } catch (ClassNotFoundException ignored) {
        }

        try {
            Class<?> appNavClass = Class.forName("com.exteragram.messenger.preferences.appearance.AppNavigationPreferencesActivity");
            tryHook("AppNavigationPreferencesActivity.initItemDetails", appNavClass, "initItemDetails", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.INIT_ITEM_DETAILS), new Class[0]);
            tryHook("AppNavigationPreferencesActivity.addMenuSection", appNavClass, "addMenuSection", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.ADD_MENU_SECTION), ArrayList.class, UniversalAdapter.class, String.class, ArrayList.class, Boolean.TYPE);
            tryHook("AppNavigationPreferencesActivity.fillItems", appNavClass, "fillItems", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.FILL_ITEMS), ArrayList.class, UniversalAdapter.class);
            tryHook("AppNavigationPreferencesActivity.onClick", appNavClass, "onClick", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.ON_CLICK), UItem.class, View.class, Integer.TYPE, Float.TYPE, Float.TYPE);
            tryHook("AppNavigationPreferencesActivity.updateConfigFromReorder", appNavClass, "updateConfigFromReorder", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.UPDATE_REORDER), Integer.TYPE, ArrayList.class);
            tryHook("AppNavigationPreferencesActivity.resetToDefault", appNavClass, "resetToDefault", new AppNavigationGhostEditorHook(AppNavigationGhostEditorHook.Mode.RESET_TO_DEFAULT), new Class[0]);
        } catch (ClassNotFoundException ignored) {
        }

        try {
            activeAccountObserver = new NotificationCenter.NotificationCenterDelegate() {
                @Override
                public void didReceivedNotification(int id, int account, Object... args) {
                    if (id == NotificationCenter.activeAccountChanged) {
                        try {
                            int newAccount = account >= 0 ? account : UserConfig.selectedAccount;
                            ConnectionsManager cm = ConnectionsManager.getInstance(newAccount);
                            if (cm != null) {
                                cm.checkConnection();
                                cm.resumeNetworkMaybe();
                            }
                            if (Settings.getHideOnlineWithGhost()) {
                                GhostMenuHelper.syncOnlineStatus(newAccount);
                            }
                        } catch (Throwable t) {
                            Main.log("activeAccountChanged observer error: %s", t.getMessage());
                        }
                    }
                }
            };
            NotificationCenter.getGlobalInstance().addObserver(activeAccountObserver, NotificationCenter.activeAccountChanged);
        } catch (Throwable t) {
            Main.log("Failed to register activeAccountObserver: %s", t.getMessage());
        }
    }

    private void registerGhostPill() {
        if (!ni.shikatu.re_extera.utils.ForkCompat.isExteraGram()) {
            return;
        }
        try {
            PillRegistry.register(new PillRegistry.PillInfo(
                    ni.shikatu.re_extera.ui.pills.GhostPill.PILL_ID,
                    Localization.GHOST_MODE,
                    ni.shikatu.re_extera.utils.Res.drawable("ghost", R.drawable.ghost),
                    org.telegram.ui.Components.IconBackgroundColors.PURPLE.top,
                    org.telegram.ui.Components.IconBackgroundColors.PURPLE.bottom,
                    ni.shikatu.re_extera.ui.pills.GhostPill::new
            ));
        } catch (Throwable t) {
            Main.log("Failed to register ghost pill: %s", t.getMessage());
        }
    }

    private void registerFileLoadedObserver() {
        try {
            fileLoadedObserver = new NotificationCenter.NotificationCenterDelegate() {
                @Override
                public void didReceivedNotification(int id, int account, Object... args) {
                    if (id != NotificationCenter.fileLoaded || args == null || args.length < 2) {
                        return;
                    }
                    if (args[0] instanceof String && args[1] instanceof java.io.File) {
                        ni.shikatu.re_extera.hooks.storyviewer.StorySaveHooks.onFileLoaded(
                                (String) args[0], (java.io.File) args[1]);
                    }
                }
            };
            for (int account = 0; account < UserConfig.MAX_ACCOUNT_COUNT; account++) {
                if (!UserConfig.getInstance(account).isClientActivated()) {
                    continue;
                }
                try {
                    NotificationCenter.getInstance(account).addObserver(fileLoadedObserver, NotificationCenter.fileLoaded);
                    fileLoadedAccounts.add(account);
                } catch (Throwable t) {
                    Main.log("registerFileLoadedObserver(%d) failed: %s", account, t.getMessage());
                }
            }
        } catch (Throwable t) {
            Main.log("registerFileLoadedObserver failed: %s", t.getMessage());
        }
    }

    private void unregisterFileLoadedObserver() {
        if (fileLoadedObserver != null) {
            for (Integer account : fileLoadedAccounts) {
                try {
                    NotificationCenter.getInstance(account).removeObserver(fileLoadedObserver, NotificationCenter.fileLoaded);
                } catch (Throwable ignored) {
                }
            }
            fileLoadedObserver = null;
        }
        fileLoadedAccounts.clear();
    }

    public void onUnload() {
        isActive = false;
        unregisterFileLoadedObserver();
        if (this.activeAccountObserver != null) {
            try {
                NotificationCenter.getGlobalInstance().removeObserver(this.activeAccountObserver, NotificationCenter.activeAccountChanged);
            } catch (Throwable ignored) {
            }
            this.activeAccountObserver = null;
        }
        if (this.sendRequestHook != null) {
            try {
                this.sendRequestHook.unhook();
            } catch (Throwable e) {
                Main.log("Failed to unhook sendRequestHook: %s", e.getMessage());
            }
            this.sendRequestHook = null;
        }
        for (XC_MethodHook.Unhook hook : this.hooks) {
            try {
                hook.unhook();
            } catch (Throwable e) {
                Main.log("Failed to unhook: %s", e.getMessage());
            }
        }
        this.hooks.clear();
        PreventDeletedStreamLoop.clear();
        GhostMenuHelper.unregisterPluginMenuItem();
        try {
            PillRegistry.unregister(ni.shikatu.re_extera.ui.pills.GhostPill.PILL_ID);
        } catch (Throwable ignored) {
        }
    }
}
