package ni.shikatu.re_extera.hooks.messagescontroller;

import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.Defaults;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.AccountUtils;
import ni.shikatu.re_extera.utils.ServerReadTracker;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessagesController;
import ni.shikatu.re_extera.utils.TlCompat;

/**
 * Runs before MessagesController.markDialogAsRead.
 *
 * Client-side reading in ghost mode is controlled by Settings.getClientSideRead()
 * (default true): when enabled, messages are marked read locally (the convenient
 * "read, exit, counter still unread" behavior) while the outgoing readHistory RPC
 * is still intercepted by SendRequest. When disabled, local reading is fully
 * blocked in ghost mode (per-dialog "Never read" also always blocks).
 *
 * Before any possible blocking we snapshot the persisted server read position
 * into ServerReadTracker so incoming-message read checkmarks stay accurate.
 */
public class MarkDialogAsRead extends XC_MethodHook {
    @Override
    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            long dialogId = (Long) param.args[0];
            int currentAccount = AccountUtils.getCurrentAccount(param.thisObject);
            boolean localReadEnabled = Settings.getClientSideRead();
            int status = ReExteraDb.get().getDialogReading(dialogId);
            boolean shouldBlock = shouldBlock(currentAccount, dialogId, status);
            Main.log("Read locally: did=%d enabled=%s policy=%d blocked=%s", dialogId, localReadEnabled, status, shouldBlock);

            if (shouldBlock && !localReadEnabled) {
                param.setResult(null);
                return;
            }

            int value = 0;
            MessagesController mc = MessagesController.getInstance(currentAccount);
            if (mc != null) {
                Object d = TlCompat.getDialog(currentAccount, dialogId);
                if (d != null && TlCompat.i(d, "read_inbox_max_id") > 0) {
                    value = TlCompat.i(d, "read_inbox_max_id");
                }
                Integer mapValue = mc.dialogs_read_inbox_max.get(dialogId);
                if (mapValue != null && mapValue.intValue() > value) {
                    value = mapValue.intValue();
                }
            }
            if (value > 0) {
                ServerReadTracker.seed(currentAccount, dialogId, value);
            }
        } catch (Throwable t) {
            Main.log("Read locally hook failed: %s", t.getMessage());
        }
    }

    @Override
    public void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            long dialogId = (Long) param.args[0];
            int currentAccount = AccountUtils.getCurrentAccount(param.thisObject);
            if (!Settings.getClientSideRead()) {
                return;
            }
            int status = ReExteraDb.get().getDialogReading(dialogId);
            if (!shouldBlock(currentAccount, dialogId, status)) {
                return;
            }
            long threadId = param.args.length > 5 && param.args[5] instanceof Long
                    ? (Long) param.args[5]
                    : 0L;
            long topicId = threadId != 0 ? threadId : 0L;
            MessagesController mc = MessagesController.getInstance(currentAccount);
            if (mc == null) {
                return;
            }
            Object dialog = TlCompat.getDialog(currentAccount, dialogId);
            if (topicId != 0 || (dialog != null && (TlCompat.i(dialog, "unread_mentions_count") > 0
                    || TlCompat.i(dialog, "unread_reactions_count") > 0
                    || TlCompat.i(dialog, "unread_poll_votes_count") > 0))) {
                invokeLocalRead(mc, "markMentionsAsRead", dialogId, topicId);
                invokeLocalRead(mc, "markReactionsAsRead", dialogId, topicId);
                invokeLocalRead(mc, "markPollVotesAsRead", dialogId, topicId);
            }
        } catch (Throwable t) {
            Main.log("Read locally reaction/mention hook failed: %s", t.getMessage());
        }
    }

    private void invokeLocalRead(MessagesController mc, String methodName, long dialogId, long topicId) {
        try {
            java.lang.reflect.Method method = mc.getClass().getMethod(methodName, Long.TYPE, Long.TYPE);
            method.invoke(mc, Long.valueOf(dialogId), Long.valueOf(topicId));
        } catch (NoSuchMethodException ignored) {
        } catch (Throwable t) {
            Main.log("Read locally %s failed: %s", methodName, t.getMessage());
        }
    }

    private boolean shouldBlock(int currentAccount, long dialogId, int status) {
        switch (status) {
            case Defaults.NEVER:
                return true;
            case Defaults.GLOBAL_VALUE:
            default:
                return !isExcludedGlobally(currentAccount, dialogId) && Settings.getHideReadingWithGhost();
            case Defaults.ALWAYS:
                return false;
        }
    }

    private boolean isExcludedGlobally(int currentAccount, long dialogId) {
        if (dialogId == 0) return false;
        if (dialogId > 0) {
            return Settings.getGhostExcludePMs();
        }
        Object chat = TlCompat.getChat(currentAccount, -dialogId);
        if (chat != null) {
            boolean isChannel = Boolean.TRUE.equals(TlCompat.callStatic(ChatObject.class, "isChannel", chat)) && !TlCompat.b(chat, "megagroup");
            if (isChannel) {
                return Settings.getGhostExcludeChannels();
            }
            return Settings.getGhostExcludeGroups();
        }
        return false;
    }
}
