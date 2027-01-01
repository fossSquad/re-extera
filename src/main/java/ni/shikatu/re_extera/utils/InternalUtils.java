package ni.shikatu.re_extera.utils;

import android.view.View;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.hooks.chatactivity.ProcessDeletedMessages;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.LaunchActivity;

public final class InternalUtils {
    public static final int COUNTER_MENTIONS = 1;
    public static final int COUNTER_REACTIONS = 2;
    public static final int COUNTER_POLL_VOTES = 4;

    private static final Method markMessagesAsDeleted;
    public static final Method sendSecretMessageRead;
    private static final Method updateDialogs;
    private static final Map<Integer, Map<Long, Integer>> pendingReadCounters = new HashMap<>();

    private InternalUtils() {
    }

    public static synchronized void markPendingReadCounters(int currentAccount, long dialogId, int mask) {
        if (dialogId == 0 || mask == 0) {
            return;
        }
        Map<Long, Integer> map = pendingReadCounters.get(currentAccount);
        if (map == null) {
            map = new HashMap<>();
            pendingReadCounters.put(currentAccount, map);
        }
        Integer current = map.get(dialogId);
        map.put(dialogId, Integer.valueOf((current != null ? current.intValue() : 0) | mask));
    }

    public static synchronized int getPendingReadCounters(int currentAccount, long dialogId) {
        Map<Long, Integer> map = pendingReadCounters.get(currentAccount);
        if (map == null) {
            return 0;
        }
        Integer value = map.get(dialogId);
        return value != null ? value.intValue() : 0;
    }

    public static synchronized void clearPendingReadCounters(int currentAccount, long dialogId, int mask) {
        Map<Long, Integer> map = pendingReadCounters.get(currentAccount);
        if (map == null) {
            return;
        }
        Integer current = map.get(dialogId);
        if (current == null) {
            return;
        }
        int remaining = current.intValue() & ~mask;
        if (remaining == 0) {
            map.remove(dialogId);
            if (map.isEmpty()) {
                pendingReadCounters.remove(currentAccount);
            }
        } else {
            map.put(dialogId, Integer.valueOf(remaining));
        }
    }

    /**
     * Clears unread mention/reaction/poll counters on the device without sending
     * read requests to the server. Returns a bitmask of cleared counter types.
     */
    public static int clearUnreadCountersLocally(int currentAccount, long dialogId, long topicId) {
        int mask = 0;
        try {
            MessagesController mc = MessagesController.getInstance(currentAccount);
            if (mc == null) {
                return 0;
            }
            Object dialog = TlCompat.getDialog(currentAccount, dialogId);
            Object topicsController = TlCompat.call(mc, "getTopicsController");
            Object source = dialog;
            if (topicId != 0 && topicsController != null) {
                source = TlCompat.call(topicsController, "findTopic", Long.valueOf(-dialogId), Long.valueOf(topicId));
            }
            if (source != null) {
                if (TlCompat.i(source, "unread_mentions_count") > 0) {
                    mask |= COUNTER_MENTIONS;
                }
                if (TlCompat.i(source, "unread_reactions_count") > 0) {
                    mask |= COUNTER_REACTIONS;
                }
                if (TlCompat.i(source, "unread_poll_votes_count") > 0) {
                    mask |= COUNTER_POLL_VOTES;
                }
            } else if (topicId != 0) {
                mask |= COUNTER_MENTIONS | COUNTER_REACTIONS | COUNTER_POLL_VOTES;
            }
            if (mask == 0) {
                return 0;
            }
            Object storage = MessagesStorage.getInstance(currentAccount);
            if ((mask & COUNTER_MENTIONS) != 0) {
                TlCompat.call(storage, "resetMentionsCount", Long.valueOf(dialogId), Long.valueOf(topicId), Integer.valueOf(0));
            }
            if ((mask & COUNTER_REACTIONS) != 0) {
                if (topicId == 0 && dialog != null) {
                    TlCompat.set(dialog, "unread_reactions_count", Integer.valueOf(0));
                }
                if (topicsController != null) {
                    if (topicId != 0) {
                        TlCompat.call(topicsController, "markAllReactionsAsRead", Long.valueOf(-dialogId), Long.valueOf(topicId));
                    } else {
                        TlCompat.call(topicsController, "markAllReactionsAsRead", Long.valueOf(-dialogId));
                    }
                }
                TlCompat.call(storage, "updateUnreadReactionsCount", Long.valueOf(dialogId), Long.valueOf(topicId), Integer.valueOf(0));
            }
            if ((mask & COUNTER_POLL_VOTES) != 0) {
                if (topicId == 0 && dialog != null) {
                    TlCompat.set(dialog, "unread_poll_votes_count", Integer.valueOf(0));
                }
                if (topicsController != null) {
                    if (topicId != 0) {
                        TlCompat.call(topicsController, "markAllPollVotesAsRead", Long.valueOf(-dialogId), Long.valueOf(topicId));
                    } else {
                        TlCompat.call(topicsController, "markAllPollVotesAsRead", Long.valueOf(-dialogId));
                    }
                }
                TlCompat.call(storage, "updateUnreadPollVotesCount", Long.valueOf(dialogId), Long.valueOf(topicId), Integer.valueOf(0));
            }
            if ((mask & (COUNTER_REACTIONS | COUNTER_POLL_VOTES)) != 0) {
                NotificationCenter.getInstance(currentAccount).postNotificationName(
                        NotificationCenter.updateInterfaces,
                        Integer.valueOf(MessagesController.UPDATE_MASK_REACTIONS_READ));
            }
        } catch (Throwable t) {
            Main.log("clearUnreadCountersLocally failed: %s", t.getMessage());
        }
        return mask;
    }

    static {
        Method mark = null;
        Method update = null;
        Method secret = null;
        try {
            mark = MessagesStorage.class.getDeclaredMethod("markMessagesAsDeletedInternal", Long.TYPE, ArrayList.class, Boolean.TYPE, Integer.TYPE, Integer.TYPE);
            update = MessagesStorage.class.getDeclaredMethod("updateDialogsWithDeletedMessagesInternal", Long.TYPE, Long.TYPE, ArrayList.class, ArrayList.class);
            secret = ChatActivity.class.getDeclaredMethod("sendSecretMessageRead", MessageObject.class, Boolean.TYPE);
        } catch (NoSuchMethodException e) {
            Main.log("InternalUtils: method not found: %s", e.getMessage());
        }
        markMessagesAsDeleted = mark;
        updateDialogs = update;
        sendSecretMessageRead = secret;
    }

    public static void deleteMessages(int currentAccount, long did, List<Integer> messagesIds, boolean shouldNotify) {
        deleteMessages(currentAccount, did, messagesIds, null, shouldNotify);
    }

    public static void deleteMessages(final int currentAccount, final long did, final List<Integer> messagesIds, Long channelId, boolean shouldNotify) {
        if (!messagesIds.isEmpty() && markMessagesAsDeleted != null) {
            Main.log("Deleting messages in %d: %s", Long.valueOf(did), messagesIds);
            final long rChannelId = channelId != null ? channelId.longValue() : 0L;
            final MessagesStorage storage = MessagesStorage.getInstance(currentAccount);
            final ArrayList<Integer> copy = new ArrayList<>(messagesIds);
            ReflectionUtils.invokeOriginalMethod(markMessagesAsDeleted, storage, new Object[]{Long.valueOf(did), copy, false, 0, 0});
            if (shouldNotify) {
                for (Integer msgId : copy) {
                    ProcessDeletedMessages.onRequestToDelete.offer(msgId);
                }
                Main.log("deleteMessages: queued %d ids for did=%d", copy.size(), did);
                AndroidUtilities.runOnUIThread(new Runnable() {
                    @Override
                    public final void run() {
                        InternalUtils.lambda$deleteMessages$1(currentAccount, did, copy, storage, rChannelId, messagesIds);
                    }
                });
            }
            ReExteraDb.get().clearMessages(did, copy);
        }
    }

    static void lambda$deleteMessages$1(int currentAccount, long did, ArrayList copy, MessagesStorage storage, long rChannelId, List messagesIds) {
        org.telegram.ui.ActionBar.BaseFragment lastFragment = LaunchActivity.getLastFragment();
        if (lastFragment instanceof ChatActivity) {
            final ChatActivity chat = (ChatActivity) lastFragment;
            if (chat.getCurrentAccount() == currentAccount && chat.getDialogId() == did) {
                Iterator it = copy.iterator();
                while (it.hasNext()) {
                    final int mid = ((Integer) it.next()).intValue();
                    Main.log("Removing in %d mid: %d", Long.valueOf(did), Integer.valueOf(mid));
                    Optional optionalFindFirst = chat.messages.stream().filter(new Predicate() {
                        @Override
                        public final boolean test(Object obj) {
                            return InternalUtils.lambda$deleteMessages$0(mid, (MessageObject) obj);
                        }
                    }).findFirst();
                    chat.getClass();
                    optionalFindFirst.ifPresent(new Consumer() {
                        @Override
                        public final void accept(Object obj) {
                            chat.removeMessageWithThanos((MessageObject) obj);
                        }
                    });
                }
            }
        }
        ReflectionUtils.invokeOriginalMethod(updateDialogs, storage, new Object[]{Long.valueOf(did), Long.valueOf(rChannelId), copy, null});
        NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.messagesDeleted, new Object[]{messagesIds, Long.valueOf(rChannelId), false, false, false, 0});
    }

    static boolean lambda$deleteMessages$0(int mid, MessageObject m) {
        return m.getId() == mid;
    }

    public static void deleteAllMessages(int currentAccount, long did) {
        deleteMessages(currentAccount, did, ReExteraDb.get().allMessageIdsByDid(did), true);
    }

    public static void clearSavedMessages(int currentAccount) {
        ReExteraDb db = ReExteraDb.get();
        List<Long> dids = db.getDialogIdWithSavedMessages();
        ArrayList<ArrayList<Integer>> allToDelete = new ArrayList<>(dids.size());
        Iterator<Long> it = dids.iterator();
        while (it.hasNext()) {
            long did = it.next().longValue();
            allToDelete.add(db.allMessageIdsByDid(did));
        }
        for (int i = 0; i < dids.size(); i++) {
            ArrayList<Integer> toDelete = allToDelete.get(i);
            if (!toDelete.isEmpty()) {
                deleteMessages(currentAccount, dids.get(i).longValue(), toDelete, true);
            }
        }
        db.clearDatabaseOnly();
    }

    public static void sendSecretMessageRead(MessageObject mo) {
        if (mo == null || mo.getDialogId() == 0) {
            return;
        }
        int currentAccount = mo.currentAccount;
        if (!DialogObject.isEncryptedDialog(mo.getDialogId()) && mo.isSecretMedia()) {
            Object req = TlCompat.create("TLMethod_messages_readMessageContents");
            List idList = (List) TlCompat.field(req, "id");
            if (idList != null) {
                idList.add(Integer.valueOf(mo.getId()));
            }
            Main.addIgnoredRequest((TLObject) req);
            Object cm = ConnectionsManager.getInstance(currentAccount);
            TlCompat.sendRequest(cm, req, (RequestDelegate) null);
            mo.setContentIsRead();
            if (mo.messageOwner.ttl > 0 && mo.messageOwner.ttl != Integer.MAX_VALUE) {
                mo.messageOwner.destroyTime = mo.messageOwner.ttl + ConnectionsManager.getInstance(currentAccount).getCurrentTime();
                NotificationCenter.getInstance(currentAccount).postNotificationName(NotificationCenter.updateMessageMedia, new Object[]{mo.messageOwner});
            }
        }
    }

    public static void createShortVibration() {
        try {
            if (LaunchActivity.instance != null) {
                View view = LaunchActivity.instance.getWindow().getDecorView();
                view.performHapticFeedback(3, 1);
            }
        } catch (Exception e) {
        }
    }

    public static void sendReadMessage(int currentAccount, Object peer, int maxId, final boolean vibrate) {
        if (peer == null) {
            return;
        }
        Object r;
        final long did;
        long channelId = TlCompat.l(peer, "channel_id");
        if (channelId != 0) {
            did = -channelId;
            r = TlCompat.create("TLMethod_channels_readHistory");
            TlCompat.set(r, "channel", TlCompat.callStatic(MessagesController.class, "getInputChannel", peer));
            TlCompat.set(r, "max_id", Integer.valueOf(maxId));
        } else {
            long chatId = TlCompat.l(peer, "chat_id");
            did = chatId != 0 ? -chatId : TlCompat.l(peer, "user_id");
            r = TlCompat.create("TLMethod_messages_readHistory");
            TlCompat.set(r, "peer", peer);
            TlCompat.set(r, "max_id", Integer.valueOf(maxId));
        }
        if (maxId > 0 && did != 0) {
            MessagesController mc = MessagesController.getInstance(currentAccount);
            if (mc != null) {
                Integer currentMax = mc.dialogs_read_inbox_max.get(did);
                mc.dialogs_read_inbox_max.put(did, Math.max(currentMax != null ? currentMax : 0, maxId));
            }
            ServerReadTracker.update(currentAccount, did, maxId);
            MessageUtils.forceUpdateAllVisibleViews(currentAccount, did);
        }
        Main.addIgnoredRequest((TLObject) r);
        Object cm = ConnectionsManager.getInstance(currentAccount);
        TlCompat.sendRequest(cm, r, (RequestDelegate) (tLObject, tL_error) -> {
            if (vibrate) {
                createShortVibration();
            }
        });
    }

    public static void sendReadMessage(MessageObject messageObject, final boolean vibrate) {
        if (messageObject == null) {
            return;
        }
        final int currentAccount = messageObject.currentAccount;
        final long did = messageObject.getDialogId();
        final int mid = messageObject.getId();
        MessagesController controller = MessagesController.getInstance(currentAccount);
        messageObject.setIsRead();
        messageObject.setContentIsRead();
        Object peer = TlCompat.call(controller, "getInputPeer", Long.valueOf(messageObject.getDialogId()));
        Object r;
        if (messageObject.isFromChannel()) {
            r = TlCompat.create("TLMethod_channels_readHistory");
            TlCompat.set(r, "channel", TlCompat.callStatic(MessagesController.class, "getInputChannel", peer));
            TlCompat.set(r, "max_id", Integer.valueOf(messageObject.getId()));
        } else {
            r = TlCompat.create("TLMethod_messages_readHistory");
            TlCompat.set(r, "peer", peer);
            TlCompat.set(r, "max_id", Integer.valueOf(messageObject.getId()));
        }
        if (mid > 0 && did != 0 && controller != null) {
            Integer currentMax = controller.dialogs_read_inbox_max.get(did);
            controller.dialogs_read_inbox_max.put(did, Math.max(currentMax != null ? currentMax : 0, mid));
            ServerReadTracker.update(currentAccount, did, mid);
            MessageUtils.forceUpdateAllVisibleViews(currentAccount, did);
        }
        Main.addIgnoredRequest((TLObject) r);
        Object cm = ConnectionsManager.getInstance(currentAccount);
        TlCompat.sendRequest(cm, r, (RequestDelegate) (tLObject, tL_error) -> {
            if (vibrate) {
                createShortVibration();
            }
        });
        if (messageObject.isSecret() || messageObject.isSecretMedia() || messageObject.isRoundOnce() || messageObject.isVoiceOnce()) {
            sendSecretMessageRead(messageObject);
            if (vibrate) {
                createShortVibration();
            }
        }
    }
}
