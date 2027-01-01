package ni.shikatu.re_extera.hooks.connectionsmanager;

import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.Defaults;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.AccountUtils;
import ni.shikatu.re_extera.utils.CompatQueues;
import ni.shikatu.re_extera.utils.InternalUtils;
import ni.shikatu.re_extera.utils.MessageUtils;
import ni.shikatu.re_extera.utils.ServerReadTracker;
import ni.shikatu.re_extera.utils.TlCompat;
import ni.shikatu.re_extera.hooks.userconfig.isPremium;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.RequestDelegateTimestamp;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;

public class SendRequest extends XC_MethodHook {
    private static final Object OFFLINE_STATUS = TlCompat.create("TLMethod_account_updateStatus");
    private static volatile int currentReadingStatus;
    private static volatile int currentTypingStatus;

    static {
        TlCompat.set(OFFLINE_STATUS, "offline", Boolean.TRUE);
    }

    public static void notifyDialogIdChanged(long dialogId) {
        currentReadingStatus = ReExteraDb.get().getDialogReading(dialogId);
        currentTypingStatus = ReExteraDb.get().getDialogTyping(dialogId);
    }

    public static int getCurrentReadingStatus() {
        return currentReadingStatus;
    }

    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            if (param.args == null || param.args.length == 0 || param.args[0] == null) {
                return;
            }
            int currentAccount = AccountUtils.getCurrentAccount(param.thisObject);
            TLObject request = (TLObject) param.args[0];
            if (Main.ignoredRequests.remove(request)) {
                return;
            }
            if (TlCompat.is(request, "TLMethod_account_updateStatus")) {
                if (Settings.getHideOnlineWithGhost()) {
                    TlCompat.set(request, "offline", Boolean.TRUE);
                }
            }
            if (TlCompat.is(request, "TLMethod_account_updateEmojiStatus") && isPremium.isEnabledForAccount(currentAccount)) {
                handleLocalEmojiStatus(param, currentAccount, request);
                return;
            }
            if (Settings.getReadOnInteract() && isInteractionRequest(request)) {
                dispatchReadOnInteract(currentAccount, request);
                return;
            }
            if (Defaults.isReadingRequest(request)) {
                applyReadingPolicy(param, currentAccount, request);
                return;
            }
            if (Defaults.isTypingRequest(request)) {
                applyTypingPolicy(param, currentAccount, request);
            } else if (Defaults.isStoriesRequest(request) && (Settings.getNoReadStoriesWithGhost() || ni.shikatu.re_extera.hooks.storyviewer.StoryViewerHook.isStoryGhostSession())) {
                RequestDelegate onCompleteOrig = param.args.length > 1 && param.args[1] instanceof RequestDelegate ? (RequestDelegate) param.args[1] : null;
                if (onCompleteOrig != null) {
                    try {
                        CompatQueues.postStage(() -> {
                            try {
                                onCompleteOrig.run(TlCompat.boolTrue(), null);
                            } catch (Exception ignored) {}
                        });
                    } catch (Throwable ignored) {}
                }
                param.setResult((Object) null);
            }
        } catch (Throwable t) {
            Main.log("SendRequest.beforeHookedMethod error: %s", t.getMessage());
        }
    }

    private static void handleLocalEmojiStatus(XC_MethodHook.MethodHookParam param, int account, TLObject request) {
        isPremium.cacheEmojiStatus(account, TlCompat.field(request, "emoji_status"));
        isPremium.refresh(account);
        RequestDelegate delegate = param.args.length > 1 && param.args[1] instanceof RequestDelegate ? (RequestDelegate) param.args[1] : null;
        if (delegate != null) {
            try {
                CompatQueues.postStage(() -> {
                    try {
                        delegate.run(TlCompat.boolTrue(), null);
                    } catch (Throwable ignored) {
                    }
                });
            } catch (Throwable ignored) {
            }
        }
        param.setResult((Object) null);
    }

    public void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
        try {
            if (Settings.getImmediateOfflineWithGhost() && param.args != null && param.args.length > 0 && param.args[0] != null) {
                TLObject request = (TLObject) param.args[0];
                if (isMessageSendRequest(request)) {
                    int currentAccount = AccountUtils.getCurrentAccount(param.thisObject);
                    Object offlineReq = TlCompat.create("TLMethod_account_updateStatus");
                    TlCompat.set(offlineReq, "offline", Boolean.TRUE);
                    try {
                        CompatQueues.postGlobal(() -> {
                            Object cm = ConnectionsManager.getInstance(currentAccount);
                            TlCompat.call(cm, "sendRequest", offlineReq, (RequestDelegate) (o, e) -> {});
                        }, 1000);
                    } catch (Throwable t) {
                        Object cm = ConnectionsManager.getInstance(currentAccount);
                        TlCompat.call(cm, "sendRequest", offlineReq, (RequestDelegate) (o, e) -> {});
                    }
                }
            }
        } catch (Throwable t) {
            Main.log("SendRequest.afterHookedMethod error: %s", t.getMessage());
        }
    }

    private static boolean isMessageSendRequest(TLObject object) {
        return TlCompat.is(object, "TL_messages_sendMessage")
                || TlCompat.is(object, "TL_messages_sendMedia")
                || TlCompat.is(object, "TLMethod_messages_sendMultiMedia")
                || TlCompat.is(object, "TLMethod_messages_sendInlineBotResult")
                || TlCompat.is(object, "TLMethod_messages_sendReaction")
                || TlCompat.is(object, "TLMethod_messages_editMessage");
    }

    private static boolean isCounterReadRequest(TLObject update) {
        return TlCompat.is(update, "TLMethod_messages_readMentions")
                || TlCompat.is(update, "TLMethod_messages_readReactions")
                || TlCompat.is(update, "TLMethod_messages_readPollVotes");
    }

    private static boolean isInteractionRequest(TLObject update) {
        if (TlCompat.is(update, "TLMethod_messages_sendEncrypted",
                "TLMethod_messages_sendEncryptedFile",
                "TL_messages_sendEncryptedMultiMedia",
                "TLMethod_messages_sendEncryptedService")) {
            return false;
        }
        return Defaults.isSendMessageRequest(update)
                || TlCompat.is(update, "TLMethod_messages_sendVote")
                || TlCompat.is(update, "TLMethod_messages_forwardMessages", "TL_messages_forwardMessage")
                || isCounterReadRequest(update);
    }

    private static int counterMask(TLObject request) {
        if (TlCompat.is(request, "TLMethod_messages_readMentions")) {
            return InternalUtils.COUNTER_MENTIONS;
        }
        if (TlCompat.is(request, "TLMethod_messages_readReactions")) {
            return InternalUtils.COUNTER_REACTIONS;
        }
        if (TlCompat.is(request, "TLMethod_messages_readPollVotes")) {
            return InternalUtils.COUNTER_POLL_VOTES;
        }
        return 0;
    }

    private static void dispatchReadOnInteract(int currentAccount, TLObject update) {
        Main.log("SendRequest: read-on-interact dispatched for %s", update.getClass().getSimpleName());
        if (isCounterReadRequest(update)) {
            Object peer = TlCompat.field(update, "peer");
            long dialogId = TlCompat.peerDialogId(peer);
            int mask = counterMask(update);
            if (dialogId != 0 && mask != 0) {
                InternalUtils.clearPendingReadCounters(currentAccount, dialogId, mask);
            }
            return;
        }
        Object peer = TlCompat.is(update, "TLMethod_messages_forwardMessages")
                ? TlCompat.field(update, "to_peer")
                : TlCompat.field(update, "peer");
        if (peer == null) {
            return;
        }
        long dialogId = TlCompat.peerDialogId(peer);
        int maxId = 0;
        if (dialogId != 0) {
            Object dialog = TlCompat.getDialog(currentAccount, dialogId);
            if (dialog != null) {
                maxId = TlCompat.i(dialog, "top_message");
            }
        }
        InternalUtils.sendReadMessage(currentAccount, peer, maxId, false);
        if (dialogId != 0) {
            markUnreadCountersRead(currentAccount, dialogId);
        }
    }

    private static void markUnreadCountersRead(int currentAccount, long dialogId) {
        try {
            Object mc = MessagesController.getInstance(currentAccount);
            if (mc == null) {
                return;
            }
            Object dialog = TlCompat.getDialog(currentAccount, dialogId);
            int pending = InternalUtils.getPendingReadCounters(currentAccount, dialogId);
            int clearedMask = 0;
            if ((pending & InternalUtils.COUNTER_MENTIONS) != 0
                    || (dialog != null && TlCompat.i(dialog, "unread_mentions_count") > 0)) {
                TlCompat.call(mc, "markMentionsAsRead", Long.valueOf(dialogId), Long.valueOf(0));
                clearedMask |= InternalUtils.COUNTER_MENTIONS;
            }
            if ((pending & InternalUtils.COUNTER_REACTIONS) != 0
                    || (dialog != null && TlCompat.i(dialog, "unread_reactions_count") > 0)) {
                TlCompat.call(mc, "markReactionsAsRead", Long.valueOf(dialogId), Long.valueOf(0));
                clearedMask |= InternalUtils.COUNTER_REACTIONS;
            }
            if ((pending & InternalUtils.COUNTER_POLL_VOTES) != 0
                    || (dialog != null && TlCompat.i(dialog, "unread_poll_votes_count") > 0)) {
                TlCompat.call(mc, "markPollVotesAsRead", Long.valueOf(dialogId), Long.valueOf(0));
                clearedMask |= InternalUtils.COUNTER_POLL_VOTES;
            }
            if (clearedMask != 0) {
                InternalUtils.clearPendingReadCounters(currentAccount, dialogId, clearedMask);
            }
        } catch (Throwable t) {
            Main.log("SendRequest: markUnreadCountersRead failed: %s", t.getMessage());
        }
    }

    private boolean isExcludedGlobally(int currentAccount, long dialogId) {
        if (dialogId == 0) return false;
        if (dialogId > 0) {
            return Settings.getGhostExcludePMs();
        } else {
            Object chat = TlCompat.getChat(currentAccount, -dialogId);
            if (chat != null) {
                boolean isChannel = Boolean.TRUE.equals(TlCompat.callStatic(ChatObject.class, "isChannel", chat));
                if (isChannel && !TlCompat.b(chat, "megagroup")) {
                    return Settings.getGhostExcludeChannels();
                } else {
                    return Settings.getGhostExcludeGroups();
                }
            } else {
                return false;
            }
        }
    }

    private static long getDialogIdFromRequest(TLObject request) {
        Object peer = TlCompat.field(request, "peer");
        long did = TlCompat.peerDialogId(peer);
        if (did != 0) {
            return did;
        }
        Object channel = TlCompat.field(request, "channel");
        if (channel != null) {
            long channelId = TlCompat.l(channel, "channel_id");
            if (channelId != 0) {
                return -channelId;
            }
            long userOrChat = TlCompat.peerDialogId(channel);
            if (userOrChat != 0) {
                return userOrChat;
            }
        }
        return 0;
    }

    private void applyReadingPolicy(XC_MethodHook.MethodHookParam param, int currentAccount, TLObject request) {
        long dialogId = getDialogIdFromRequest(request);
        int status = dialogId != 0 ? ReExteraDb.get().getDialogReading(dialogId) : currentReadingStatus;
        boolean shouldBlock = false;
        switch (status) {
            case Defaults.NEVER /* -1 */:
                shouldBlock = true;
                break;
            case Defaults.GLOBAL_VALUE /* 0 */:
            default:
                if (!isExcludedGlobally(currentAccount, dialogId) && Settings.getHideReadingWithGhost()) {
                    shouldBlock = true;
                }
                break;
            case Defaults.ALWAYS /* 1 */:
                break;
        }

        if (shouldBlock) {
            if (dialogId != 0) {
                int counterReadMask = counterMask(request);
                if (counterReadMask != 0) {
                    InternalUtils.markPendingReadCounters(currentAccount, dialogId, counterReadMask);
                }
            }
            RequestDelegate onCompleteOrig = param.args.length > 1 && param.args[1] instanceof RequestDelegate ? (RequestDelegate) param.args[1] : null;
            RequestDelegateTimestamp onCompleteTimestamp = param.args.length > 2 && param.args[2] instanceof RequestDelegateTimestamp ? (RequestDelegateTimestamp) param.args[2] : null;
            TLObject fakeRes;
            if (TlCompat.is(request, "TLMethod_channels_readHistory")
                    || TlCompat.is(request, "TLMethod_channels_readMessageContents")
                    || TlCompat.is(request, "TLMethod_messages_readDiscussion")
                    || TlCompat.is(request, "TLMethod_messages_markDialogUnread")
                    || TlCompat.is(request, "TLMethod_messages_readEncryptedHistory")) {
                fakeRes = (TLObject) TlCompat.boolTrue();
            } else if (TlCompat.is(request, "TLMethod_messages_readReactions")
                    || TlCompat.is(request, "TLMethod_messages_readMentions")
                    || TlCompat.is(request, "TLMethod_messages_readPollVotes")) {
                Object affHist = TlCompat.create("TLGen_messages_AffectedHistory");
                TlCompat.set(affHist, "pts", Integer.valueOf(-1));
                TlCompat.set(affHist, "pts_count", Integer.valueOf(0));
                fakeRes = (TLObject) affHist;
            } else {
                Object affMsg = TlCompat.create("TLGen_messages_AffectedMessages");
                TlCompat.set(affMsg, "pts", Integer.valueOf(-1));
                TlCompat.set(affMsg, "pts_count", Integer.valueOf(0));
                fakeRes = (TLObject) affMsg;
            }
            final TLObject resToRun = fakeRes;
            if (onCompleteOrig != null || onCompleteTimestamp != null) {
                try {
                    CompatQueues.postStage(() -> {
                        try {
                            if (onCompleteOrig != null) {
                                onCompleteOrig.run(resToRun, null);
                            }
                            if (onCompleteTimestamp != null) {
                                onCompleteTimestamp.run(resToRun, null, System.currentTimeMillis() / 1000L);
                            }
                        } catch (Exception ignored) {}
                    });
                } catch (Throwable ignored) {}
            }
            param.setResult((Object) null);
        } else {
            if (dialogId != 0) {
                int counterReadMask = counterMask(request);
                if (counterReadMask != 0) {
                    InternalUtils.clearPendingReadCounters(currentAccount, dialogId, counterReadMask);
                }
            }
            if (dialogId != 0 && (TlCompat.is(request, "TLMethod_messages_readHistory") || TlCompat.is(request, "TLMethod_channels_readHistory"))) {
                int maxId = TlCompat.i(request, "max_id");
                if (maxId > 0) {
                    ServerReadTracker.update(currentAccount, dialogId, maxId);
                    MessageUtils.forceUpdateAllVisibleViews(currentAccount, dialogId);
                }
            }
        }
    }

    private void applyTypingPolicy(XC_MethodHook.MethodHookParam param, int currentAccount, TLObject request) {
        long dialogId = getDialogIdFromRequest(request);
        int status = dialogId != 0 ? ReExteraDb.get().getDialogTyping(dialogId) : currentTypingStatus;
        boolean shouldBlock = false;
        switch (status) {
            case Defaults.NEVER /* -1 */:
                shouldBlock = true;
                break;
            case Defaults.GLOBAL_VALUE /* 0 */:
            default:
                if (!isExcludedGlobally(currentAccount, dialogId) && Settings.getHideTypingWithGhost()) {
                    shouldBlock = true;
                }
                break;
            case Defaults.ALWAYS /* 1 */:
                break;
        }

        if (shouldBlock) {
            RequestDelegate onCompleteOrig = param.args.length > 1 && param.args[1] instanceof RequestDelegate ? (RequestDelegate) param.args[1] : null;
            if (onCompleteOrig != null) {
                try {
                    CompatQueues.postStage(() -> {
                        try {
                            onCompleteOrig.run(TlCompat.boolTrue(), null);
                        } catch (Exception ignored) {}
                    });
                } catch (Throwable ignored) {}
            }
            param.setResult((Object) null);
        }
    }
}
