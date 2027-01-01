package ni.shikatu.re_extera.hooks.messagescontroller;

import androidx.collection.LongSparseArray;
import de.robv.android.xposed.XC_MethodHook;
import java.util.ArrayList;
import java.util.List;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.utils.AccountUtils;
import ni.shikatu.re_extera.utils.InternalUtils;
import ni.shikatu.re_extera.utils.MessageUtils;
import ni.shikatu.re_extera.utils.ServerReadTracker;
import ni.shikatu.re_extera.utils.ShadowbanCache;
import ni.shikatu.re_extera.utils.TlCompat;
import ni.shikatu.re_extera.hooks.userconfig.isPremium;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

public class ProcessUpdates extends XC_MethodHook {
    private final ReExteraDb redb = ReExteraDb.get();
    private static final java.util.concurrent.atomic.AtomicBoolean isStatusUpdateQueued = new java.util.concurrent.atomic.AtomicBoolean(false);
    public static final java.util.Set<Integer> serverDeletedMessageIds = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<Integer, Boolean>());

    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            if (param.args == null || param.args.length == 0 || param.args[0] == null) {
                return;
            }
            if (!TlCompat.is(param.args[0], "TLGen_Updates")) {
                return;
            }
            int currentAccount = AccountUtils.getCurrentAccount(param.thisObject);
            Object updates = param.args[0];
            LongSparseArray<ArrayList<Integer>> channelDeleted = new LongSparseArray<>();
            if (TlCompat.is(updates, "TLGen_Updates_updateShortMessage")) {
                long userId = TlCompat.l(updates, "user_id");
                int date = TlCompat.i(updates, "date");
                if (ni.shikatu.re_extera.settings.Settings.getSaveLastOnline() && userId > 0 && date > 0) {
                    ReExteraDb.get().saveLastOnlineAsync(userId, date);
                    triggerUIUpdate(currentAccount);
                }
            } else if (TlCompat.is(updates, "TLGen_Updates_updateShortChatMessage")) {
                long fromId = TlCompat.l(updates, "from_id");
                int date = TlCompat.i(updates, "date");
                if (ni.shikatu.re_extera.settings.Settings.getSaveLastOnline() && fromId > 0 && date > 0) {
                    ReExteraDb.get().saveLastOnlineAsync(fromId, date);
                    triggerUIUpdate(currentAccount);
                }
            } else {
                Object single = TlCompat.field(updates, "update");
                Object updatesList = TlCompat.field(updates, "updates");
                if (single != null) {
                    processSingleUpdate(single, channelDeleted, currentAccount, null);
                } else if (updatesList instanceof List) {
                    android.util.SparseArray<Long> midToDid = new android.util.SparseArray<>();
                    List list = (List) updatesList;
                    for (Object update : list) {
                        if (TlCompat.is(update, "TLGen_Update_updateNewMessage", "TLGen_Update_updateNewChannelMessage")) {
                            Object message = TlCompat.field(update, "message");
                            if (message != null) {
                                preserveOneTimeMessage(message);
                                int mid = TlCompat.i(message, "id");
                                midToDid.put(mid, Long.valueOf(MessageUtils.getDialogIdFromMessage((TLRPC.Message) message)));
                            }
                        }
                    }
                    for (Object update : list) {
                        processSingleUpdate(update, channelDeleted, currentAccount, midToDid);
                    }
                }
            }
            flushChannelDeleted(channelDeleted, currentAccount);
            param.args[0] = updates;
        } catch (Throwable t) {
            Main.log("ProcessUpdates.beforeHookedMethod error: %s", t.getMessage());
        }
    }

    @Override
    public void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            if (!ni.shikatu.re_extera.settings.Settings.getLocalPremium()) {
                return;
            }
            isPremium.refresh(AccountUtils.getCurrentAccount(param.thisObject));
        } catch (Throwable t) {
            Main.log("ProcessUpdates.afterHookedMethod error: %s", t.getMessage());
        }
    }

    public static void preserveOneTimeMessage(Object update) {
        if (!ni.shikatu.re_extera.settings.Settings.getSaveOneTimeMessages()) {
            return;
        }
        if (TlCompat.is(update, "TLGen_Update_updateNewMessage", "TLGen_Update_updateNewChannelMessage")) {
            preserveOneTimeMessage(TlCompat.field(update, "message"));
        } else if (update instanceof TLRPC.Message) {
            TLRPC.Message message = (TLRPC.Message) update;
            if (message.ttl > 0) {
                message.ttl = 0;
            }
            if (message.media != null && message.media.ttl_seconds > 0) {
                message.media.ttl_seconds = 0;
            }
        }
    }

    private void flushChannelDeleted(LongSparseArray<ArrayList<Integer>> channelDeleted, final int currentAccount) {
        for (int i = 0; i < channelDeleted.size(); i++) {
            final ArrayList<Integer> ids = (ArrayList) channelDeleted.valueAt(i);
            if (ids != null && !ids.isEmpty()) {
                serverDeletedMessageIds.addAll(ids);
            }
        }
    }

    private static void triggerUIUpdate(int currentAccount) {
        final int currentAccountFinal = currentAccount;
        if (isStatusUpdateQueued.compareAndSet(false, true)) {
            org.telegram.messenger.AndroidUtilities.runOnUIThread(new Runnable() {
                @Override
                public void run() {
                    isStatusUpdateQueued.set(false);
                    org.telegram.messenger.NotificationCenter.getInstance(currentAccountFinal).postNotificationName(
                            org.telegram.messenger.NotificationCenter.updateInterfaces,
                            Integer.valueOf(org.telegram.messenger.MessagesController.UPDATE_MASK_STATUS)
                    );
                }
            }, 1000);
        }
    }

    private boolean processSingleUpdate(Object update, LongSparseArray<ArrayList<Integer>> channelDeleted, int currentAccount, android.util.SparseArray<Long> midToDid) {
        if (TlCompat.is(update, "TLGen_Update_updateEditMessage", "TLGen_Update_updateEditChannelMessage")) {
            Object msg = TlCompat.field(update, "message");
            if (msg instanceof TLRPC.Message) {
                processEditedMessage((TLRPC.Message) msg, currentAccount);
            }
        } else if (TlCompat.is(update, "TLGen_Update_updateDeleteMessages")) {
            processDeleteMessages(update, currentAccount, midToDid);
        } else if (TlCompat.is(update, "TLGen_Update_updateDeleteChannelMessages")) {
            processDeleteChannelMessages(update, channelDeleted);
        } else if (TlCompat.is(update, "TLGen_Update_updateNewMessage", "TLGen_Update_updateNewChannelMessage")) {
            Object msg = TlCompat.field(update, "message");
            boolean hide = TlCompat.is(update, "TLGen_Update_updateNewMessage")
                    ? shadowbanFilterHideDialog(msg instanceof TLRPC.Message ? (TLRPC.Message) msg : null)
                    : shadowbanFilterHideInGroups(msg instanceof TLRPC.Message ? (TLRPC.Message) msg : null);
            if (hide && msg instanceof TLRPC.Message) {
                TLRPC.Message message = (TLRPC.Message) msg;
                TLRPC.TL_messageEmpty empty = new TLRPC.TL_messageEmpty();
                empty.id = message.id;
                TlCompat.set(empty, "peer_id", TlCompat.field(message, "peer_id"));
                TlCompat.set(update, "message", empty);
            }
        }

        if (TlCompat.is(update, "TLGen_Update_updateReadHistoryInbox", "TLGen_Update_updateReadHistoryOutbox")) {
            Object peer = TlCompat.field(update, "peer");
            long did = TlCompat.peerDialogId(peer);
            int maxId = TlCompat.i(update, "max_id");
            if (TlCompat.is(update, "TLGen_Update_updateReadHistoryInbox")) {
                ServerReadTracker.update(currentAccount, did, maxId);
                MessageUtils.forceUpdateAllVisibleViews(currentAccount, did);
            } else {
                if (ni.shikatu.re_extera.settings.Settings.getSaveReadDate()) {
                    ReExteraDb.get().saveReadEventAsync(did, maxId);
                }
                if (ni.shikatu.re_extera.settings.Settings.getSaveLastOnline() && did > 0) {
                    int now = (int) (System.currentTimeMillis() / 1000L);
                    ReExteraDb.get().saveLastOnlineAsync(did, now);
                    triggerUIUpdate(currentAccount);
                }
            }
        } else if (TlCompat.is(update, "TLGen_Update_updateReadChannelInbox", "TLGen_Update_updateReadChannelOutbox")) {
            long did = -TlCompat.l(update, "channel_id");
            int maxId = TlCompat.i(update, "max_id");
            if (TlCompat.is(update, "TLGen_Update_updateReadChannelInbox")) {
                ServerReadTracker.update(currentAccount, did, maxId);
                MessageUtils.forceUpdateAllVisibleViews(currentAccount, did);
            } else if (ni.shikatu.re_extera.settings.Settings.getSaveReadDate()) {
                ReExteraDb.get().saveReadEventAsync(did, maxId);
            }
        } else if (TlCompat.is(update, "TLGen_Update_updateEncryptedMessagesRead")) {
            if (ni.shikatu.re_extera.settings.Settings.getSaveLastOnline()) {
                int chatId = TlCompat.i(update, "chat_id");
                TLRPC.EncryptedChat chat = MessagesController.getInstance(currentAccount).getEncryptedChat(chatId);
                if (chat != null && chat.user_id > 0) {
                    int now = (int) (System.currentTimeMillis() / 1000L);
                    ReExteraDb.get().saveLastOnlineAsync(chat.user_id, now);
                    triggerUIUpdate(currentAccount);
                }
            }
        }
        recordLastOnlineFromUpdate(currentAccount, update);
        return true;
    }

    public static void recordLastOnlineFromUpdate(int currentAccount, Object update) {
        if (!ni.shikatu.re_extera.settings.Settings.getSaveLastOnline() || !TlCompat.is(update, "TLGen_Update")) {
            return;
        }
        if (TlCompat.is(update, "TLGen_Update_updateUserStatus")) {
            Object status = TlCompat.field(update, "status");
            long userId = TlCompat.l(update, "user_id");
            if (TlCompat.is(status, "TLGen_UserStatus_userStatusOffline")) {
                saveLastOnline(currentAccount, userId, TlCompat.i(status, "expires"));
            } else if (TlCompat.is(status, "TLGen_UserStatus_userStatusOnline")) {
                saveLastOnline(currentAccount, userId, (int) (System.currentTimeMillis() / 1000L));
            }
            return;
        }

        long onlineUserId = 0;
        int onlineDate = 0;
        if (TlCompat.is(update, "TLGen_Update_updateNewMessage", "TLGen_Update_updateNewChannelMessage")) {
            Object msgObj = TlCompat.field(update, "message");
            if (msgObj instanceof TLRPC.Message) {
                TLRPC.Message message = (TLRPC.Message) msgObj;
                if (isIncomingMessage(message)) {
                    onlineUserId = getFromId(message);
                    onlineDate = message.date;
                }
            }
        } else if (TlCompat.is(update, "TLGen_Update_updateEditMessage")) {
            Object msgObj = TlCompat.field(update, "message");
            if (msgObj instanceof TLRPC.Message) {
                TLRPC.Message message = (TLRPC.Message) msgObj;
                if (isIncomingMessage(message) && message.edit_date > 0) {
                    onlineUserId = getFromId(message);
                    onlineDate = message.edit_date;
                }
            }
        } else if (TlCompat.is(update, "TLGen_Update_updateUserTyping")) {
            onlineUserId = TlCompat.l(update, "user_id");
            onlineDate = (int) (System.currentTimeMillis() / 1000L);
        } else if (TlCompat.is(update, "TLGen_Update_updateChatUserTyping")) {
            Object fromId = TlCompat.field(update, "from_id");
            onlineUserId = fromId != null ? TlCompat.l(fromId, "user_id") : 0;
            onlineDate = (int) (System.currentTimeMillis() / 1000L);
        }
        saveLastOnline(currentAccount, onlineUserId, onlineDate);
    }

    private static boolean isIncomingMessage(TLRPC.Message message) {
        return message != null && !(message instanceof TLRPC.TL_messageEmpty) && !message.out;
    }

    private static void saveLastOnline(int currentAccount, long userId, int timestamp) {
        if (userId > 0 && timestamp > 0) {
            ReExteraDb.get().saveLastOnlineAsync(userId, timestamp);
            triggerUIUpdate(currentAccount);
        }
    }

    private boolean shadowbanFilterHideDialog(TLRPC.Message message) {
        if (message == null) {
            return false;
        }
        long fromId = getFromId(message);
        if (fromId <= 0 || !ShadowbanCache.shouldHideDialog(fromId)) {
            return false;
        }
        Main.log("ProcessUpdates: filtered new message from shadowbanned user %d", Long.valueOf(fromId));
        return true;
    }

    private boolean shadowbanFilterHideInGroups(TLRPC.Message message) {
        if (message == null) {
            return false;
        }
        long fromId = getFromId(message);
        if (fromId <= 0 || !ShadowbanCache.shouldHideInGroups(fromId)) {
            return false;
        }
        Main.log("ProcessUpdates: filtered channel message from shadowbanned user %d", Long.valueOf(fromId));
        return true;
    }

    private static long getFromId(TLRPC.Message message) {
        Object fromId = TlCompat.field(message, "from_id");
        if (TlCompat.is(fromId, "TLGen_Peer_peerUser")) {
            return TlCompat.l(fromId, "user_id");
        }
        return 0L;
    }

    private void processEditedMessage(final TLRPC.Message message, final int currentAccount) {
        if (message == null || message.out) {
            return;
        }
        final long did = MessageUtils.getDialogIdFromMessage(message);
        if (did == 0) {
            return;
        }
        if (!ni.shikatu.re_extera.settings.Settings.getSaveBotChats()) {
            Object user = TlCompat.getUser(currentAccount, did);
            if (user != null && TlCompat.b(user, "bot")) {
                return;
            }
        }
        this.redb.postToDbThread(new Runnable() {
            @Override
            public void run() {
                MessageObject oldObj = MessageUtils.getStoredMessage(currentAccount, did, message.id);
                if (oldObj != null && !oldObj.isOut() && oldObj.messageOwner != null) {
                    String oldText = oldObj.messageOwner.message != null ? oldObj.messageOwner.message : "";
                    String newText = message.message != null ? message.message : "";
                    boolean textChanged = !oldText.equals(newText);
                    boolean editDateChanged = message.edit_date != 0 && message.edit_date != oldObj.messageOwner.edit_date;
                    boolean mediaChanged = (oldObj.messageOwner.media == null && message.media != null) ||
                                           (oldObj.messageOwner.media != null && message.media == null);
                    if (textChanged || editDateChanged || mediaChanged) {
                        if (!redb.messageHasSavedEdits(did, message.id)) {
                            redb.saveOriginalMessageAsync(did, message.id, oldObj.messageOwner);
                        }
                        redb.saveNewVersionMessageAsync(did, message.id, message);
                    }
                }
            }
        });
    }

    private void processDeleteMessages(Object update, final int currentAccount, android.util.SparseArray<Long> midToDid) {
        Object messages = TlCompat.field(update, "messages");
        if (messages instanceof List) {
            serverDeletedMessageIds.addAll((List<Integer>) messages);
        }
    }

    private void processDeleteScheduledMessages(Object update, int currentAccount) {
        long dialogId = TlCompat.peerDialogId(TlCompat.field(update, "peer"));
        Object sent = TlCompat.field(update, "sent_messages");
        Object messages = TlCompat.field(update, "messages");
        if (sent instanceof List && !((List) sent).isEmpty()) {
            Main.log("processDeleteScheduledMessages: ignoring %d sent_messages (live) for did=%d",
                    ((List) sent).size(), dialogId);
        }
        if (!(messages instanceof List) || ((List) messages).isEmpty()) {
            return;
        }
        ArrayList<Integer> toDelete = new ArrayList<>((List<Integer>) messages);
        Main.log("processDeleteScheduledMessages: saving %d deleted scheduled ids for did=%d", toDelete.size(), dialogId);
        InternalUtils.deleteMessages(currentAccount, dialogId, toDelete, true);
    }

    private void processDeleteChannelMessages(Object update, LongSparseArray<ArrayList<Integer>> channelDeleted) {
        Object messages = TlCompat.field(update, "messages");
        if (!(messages instanceof List) || ((List) messages).isEmpty()) {
            return;
        }
        long did = -TlCompat.l(update, "channel_id");
        ArrayList<Integer> acc = (ArrayList) channelDeleted.get(did);
        if (acc == null) {
            acc = new ArrayList<>();
            channelDeleted.put(did, acc);
        }
        acc.addAll((List<Integer>) messages);
    }
}
