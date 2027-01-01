package ni.shikatu.re_extera.utils;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reflection bridge between the legacy TL schema (legacy TLRPC TL_* classes)
 * and the generated org.telegram.tlgen schema used by newer Telegram builds.
 * All TL objects are kept as Object so the same DEX works on both versions.
 */
public final class TlCompat {
    private static final String TLGEN_PACKAGE = "org.telegram.tlgen.";
    private static final Map<String, String> NEW_TO_OLD = new HashMap<>();
    private static final Map<String, Field> FIELD_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Method> METHOD_CACHE = new ConcurrentHashMap<>();

    static {
        String[] pairs = {
        "TLGen_Chat", "org.telegram.tgnet.TLRPC$Chat",
        "TLGen_ChatFull", "org.telegram.tgnet.TLRPC$ChatFull",
        "TLGen_Dialog", "org.telegram.tgnet.TLRPC$Dialog",
        "TLGen_InputChannel", "org.telegram.tgnet.TLRPC$InputChannel",
        "TLGen_InputChannel_inputChannel", "org.telegram.tgnet.TLRPC$TL_inputChannel",
        "TLGen_InputPeer", "org.telegram.tgnet.TLRPC$InputPeer",
        "TLGen_InputPeer_inputPeerChannel", "org.telegram.tgnet.TLRPC$TL_inputPeerChannel",
        "TLGen_InputPeer_inputPeerChat", "org.telegram.tgnet.TLRPC$TL_inputPeerChat",
        "TLGen_InputPeer_inputPeerUser", "org.telegram.tgnet.TLRPC$TL_inputPeerUser",
        "TLGen_InputUser", "org.telegram.tgnet.TLRPC$InputUser",
        "TLGen_InputUser_inputUser", "org.telegram.tgnet.TLRPC$TL_inputUser",
        "TLGen_MessageExtendedMedia", "org.telegram.tgnet.TLRPC$MessageExtendedMedia",
        "TLGen_Peer", "org.telegram.tgnet.TLRPC$Peer",
        "TLGen_Peer_peerChannel", "org.telegram.tgnet.TLRPC$TL_peerChannel",
        "TLGen_Peer_peerChat", "org.telegram.tgnet.TLRPC$TL_peerChat",
        "TLGen_Peer_peerUser", "org.telegram.tgnet.TLRPC$TL_peerUser",
        "TLGen_TodoItem", "org.telegram.tgnet.TLRPC$TodoItem",
        "TLGen_Update", "org.telegram.tgnet.TLRPC$Update",
        "TLGen_Update_updateChatUserTyping", "org.telegram.tgnet.tl.TL_update$TL_updateChatUserTyping",
        "TLGen_Update_updateDeleteChannelMessages", "org.telegram.tgnet.tl.TL_update$TL_updateDeleteChannelMessages",
        "TLGen_Update_updateDeleteMessages", "org.telegram.tgnet.tl.TL_update$TL_updateDeleteMessages",
        "TLGen_Update_updateDeleteScheduledMessages", "org.telegram.tgnet.tl.TL_update$TL_updateDeleteScheduledMessages",
        "TLGen_Update_updateEditChannelMessage", "org.telegram.tgnet.tl.TL_update$TL_updateEditChannelMessage",
        "TLGen_Update_updateEditMessage", "org.telegram.tgnet.tl.TL_update$TL_updateEditMessage",
        "TLGen_Update_updateEncryptedMessagesRead", "org.telegram.tgnet.tl.TL_update$TL_updateEncryptedMessagesRead",
        "TLGen_Update_updateNewChannelMessage", "org.telegram.tgnet.tl.TL_update$TL_updateNewChannelMessage",
        "TLGen_Update_updateNewMessage", "org.telegram.tgnet.tl.TL_update$TL_updateNewMessage",
        "TLGen_Update_updateReadChannelInbox", "org.telegram.tgnet.tl.TL_update$TL_updateReadChannelInbox",
        "TLGen_Update_updateReadChannelOutbox", "org.telegram.tgnet.tl.TL_update$TL_updateReadChannelOutbox",
        "TLGen_Update_updateReadHistoryInbox", "org.telegram.tgnet.tl.TL_update$TL_updateReadHistoryInbox",
        "TLGen_Update_updateReadHistoryOutbox", "org.telegram.tgnet.tl.TL_update$TL_updateReadHistoryOutbox",
        "TLGen_Update_updateUserStatus", "org.telegram.tgnet.tl.TL_update$TL_updateUserStatus",
        "TLGen_Update_updateUserTyping", "org.telegram.tgnet.tl.TL_update$TL_updateUserTyping",
        "TLGen_Updates", "org.telegram.tgnet.TLRPC$Updates",
        "TLGen_Updates_updateShortChatMessage", "org.telegram.tgnet.TLRPC$TL_updateShortChatMessage",
        "TLGen_Updates_updateShortMessage", "org.telegram.tgnet.TLRPC$TL_updateShortMessage",
        "TLGen_User", "org.telegram.tgnet.TLRPC$User",
        "TLGen_UserFull", "org.telegram.tgnet.TLRPC$UserFull",
        "TLGen_UserStatus", "org.telegram.tgnet.TLRPC$UserStatus",
        "TLGen_UserStatus_userStatusEmpty", "org.telegram.tgnet.TLRPC$TL_userStatusEmpty",
        "TLGen_UserStatus_userStatusLastMonth", "org.telegram.tgnet.TLRPC$TL_userStatusLastMonth",
        "TLGen_UserStatus_userStatusLastWeek", "org.telegram.tgnet.TLRPC$TL_userStatusLastWeek",
        "TLGen_UserStatus_userStatusOffline", "org.telegram.tgnet.TLRPC$TL_userStatusOffline",
        "TLGen_UserStatus_userStatusOnline", "org.telegram.tgnet.TLRPC$TL_userStatusOnline",
        "TLGen_UserStatus_userStatusRecently", "org.telegram.tgnet.TLRPC$TL_userStatusRecently",
        "TLGen_User_user", "org.telegram.tgnet.TLRPC$TL_user",
        "TLGen_WebPage", "org.telegram.tgnet.TLRPC$WebPage",
        "TLGen_messages_AffectedHistory", "org.telegram.tgnet.TLRPC$TL_messages_affectedHistory",
        "TLGen_messages_AffectedMessages", "org.telegram.tgnet.TLRPC$TL_messages_affectedMessages",
        "TLGen_messages_Dialogs", "org.telegram.tgnet.TLRPC$messages_Dialogs",
        "TLMethod_account_updateEmojiStatus", "org.telegram.tgnet.tl.TL_account$updateEmojiStatus",
        "TLMethod_account_updateStatus", "org.telegram.tgnet.tl.TL_account$updateStatus",
        "TLMethod_channels_createChannel", "org.telegram.tgnet.TLRPC$TL_channels_createChannel",
        "TLMethod_channels_leaveChannel", "org.telegram.tgnet.TLRPC$TL_channels_leaveChannel",
        "TLMethod_channels_readHistory", "org.telegram.tgnet.TLRPC$TL_channels_readHistory",
        "TLMethod_channels_readMessageContents", "org.telegram.tgnet.TLRPC$TL_channels_readMessageContents",
        "TLMethod_messages_createChat", "org.telegram.tgnet.TLRPC$TL_messages_createChat",
        "TLMethod_messages_createForumTopic", "org.telegram.tgnet.tl.TL_forum$TL_messages_createForumTopic",
        "TLMethod_messages_deleteTopicHistory", "org.telegram.tgnet.tl.TL_forum$TL_messages_deleteTopicHistory",
        "TLMethod_messages_editForumTopic", "org.telegram.tgnet.tl.TL_forum$TL_messages_editForumTopic",
        "TLMethod_messages_editMessage", "org.telegram.tgnet.TLRPC$TL_messages_editMessage",
        "TLMethod_messages_forwardMessages", "org.telegram.tgnet.TLRPC$TL_messages_forwardMessages",
        "TLMethod_messages_markDialogUnread", "org.telegram.tgnet.TLRPC$TL_messages_markDialogUnread",
        "TLMethod_messages_readDiscussion", "org.telegram.tgnet.TLRPC$TL_messages_readDiscussion",
        "TLMethod_messages_readEncryptedHistory", "org.telegram.tgnet.TLRPC$TL_messages_readEncryptedHistory",
        "TLMethod_messages_readHistory", "org.telegram.tgnet.TLRPC$TL_messages_readHistory",
        "TLMethod_messages_readMentions", "org.telegram.tgnet.TLRPC$TL_messages_readMentions",
        "TLMethod_messages_readMessageContents", "org.telegram.tgnet.TLRPC$TL_messages_readMessageContents",
        "TLMethod_messages_readPollVotes", "org.telegram.tgnet.TLRPC$TL_messages_readPollVotes",
        "TLMethod_messages_readReactions", "org.telegram.tgnet.TLRPC$TL_messages_readReactions",
        "TLMethod_messages_sendEncrypted", "org.telegram.tgnet.TLRPC$TL_messages_sendEncrypted",
        "TLMethod_messages_sendEncryptedFile", "org.telegram.tgnet.TLRPC$TL_messages_sendEncryptedFile",
        "TLMethod_messages_sendEncryptedService", "org.telegram.tgnet.TLRPC$TL_messages_sendEncryptedService",
        "TLMethod_messages_sendInlineBotResult", "org.telegram.tgnet.TLRPC$TL_messages_sendInlineBotResult",
        "TLMethod_messages_sendMultiMedia", "org.telegram.tgnet.TLRPC$TL_messages_sendMultiMedia",
        "TLMethod_messages_sendReaction", "org.telegram.tgnet.TLRPC$TL_messages_sendReaction",
        "TLMethod_messages_sendVote", "org.telegram.tgnet.TLRPC$TL_messages_sendVote",
        "TLMethod_messages_setEncryptedTyping", "org.telegram.tgnet.TLRPC$TL_messages_setEncryptedTyping",
        "TLMethod_messages_setTyping", "org.telegram.tgnet.TLRPC$TL_messages_setTyping",
        "TLMethod_messages_updatePinnedMessage", "org.telegram.tgnet.TLRPC$TL_messages_updatePinnedMessage",
        "TLMethod_phone_acceptCall", "org.telegram.tgnet.tl.TL_phone$acceptCall",
        "TLMethod_phone_confirmCall", "org.telegram.tgnet.tl.TL_phone$confirmCall",
        "TLMethod_phone_requestCall", "org.telegram.tgnet.tl.TL_phone$requestCall",
        "TLMethod_stories_incrementStoryViews", "org.telegram.tgnet.tl.TL_stories$TL_stories_incrementStoryViews",
        "TLMethod_stories_readStories", "org.telegram.tgnet.tl.TL_stories$TL_stories_readStories",
        "TLMethod_stories_sendStory", "org.telegram.tgnet.tl.TL_stories$TL_stories_sendStory",
        "TLMethod_users_getUsers", "org.telegram.tgnet.TLRPC$TL_users_getUsers",
        };
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            NEW_TO_OLD.put(pairs[i], pairs[i + 1]);
        }
    }

    private TlCompat() {
    }

    public static boolean hasNewSchema() {
        try {
            Class.forName(TLGEN_PACKAGE + "TLGen_User");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Class<?> resolveClass(String newName) {
        try {
            return Class.forName(TLGEN_PACKAGE + newName);
        } catch (Throwable ignored) {
        }
        String oldName = NEW_TO_OLD.get(newName);
        if (oldName != null) {
            try {
                return Class.forName(oldName);
            } catch (Throwable ignored) {
            }
        }
        try {
            return Class.forName("org.telegram.tgnet.TLRPC$" + newName);
        } catch (Throwable ignored) {
        }
        if ("TLGen_Bool".equals(newName)) {
            try {
                return Class.forName("org.telegram.tgnet.TLRPC$TL_boolTrue");
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static Object create(String newName) {
        Class<?> cls = resolveClass(newName);
        if (cls == null) {
            return null;
        }
        try {
            Constructor<?> ctor = cls.getDeclaredConstructor();
            ctor.setAccessible(true);
            return ctor.newInstance();
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object construct(String className, Object... args) {
        try {
            Class<?> cls = Class.forName(className);
            for (Constructor<?> ctor : cls.getDeclaredConstructors()) {
                Class<?>[] types = ctor.getParameterTypes();
                if (types.length != args.length) {
                    continue;
                }
                boolean match = true;
                for (int i = 0; i < types.length; i++) {
                    Object arg = args[i];
                    Class<?> type = types[i];
                    if (arg == null) {
                        if (type.isPrimitive()) {
                            match = false;
                            break;
                        }
                    } else if (!wrapType(type).isInstance(arg)) {
                        match = false;
                        break;
                    }
                }
                if (match) {
                    ctor.setAccessible(true);
                    return ctor.newInstance(args);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Class<?> wrapType(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == boolean.class) return Boolean.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return type;
    }

    public static boolean is(Object obj, String... newNames) {
        if (obj == null) {
            return false;
        }
        for (String newName : newNames) {
            if (isSingle(obj, newName)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSingle(Object obj, String newName) {
        String newFull = TLGEN_PACKAGE + newName;
        String oldFull = NEW_TO_OLD.get(newName);
        String rawFull = "org.telegram.tgnet.TLRPC$" + newName;
        for (Class<?> c = obj.getClass(); c != null; c = c.getSuperclass()) {
            String name = c.getName();
            if (name.equals(newFull) || name.equals(rawFull) || (oldFull != null && name.equals(oldFull))) {
                return true;
            }
        }
        return false;
    }

    public static Object field(Object obj, String name) {
        if (obj == null) {
            return null;
        }
        try {
            Field f = findField(obj.getClass(), name);
            return f == null ? null : f.get(obj);
        } catch (Throwable t) {
            return null;
        }
    }

    public static int i(Object obj, String name) {
        Object value = field(obj, name);
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    public static long l(Object obj, String name) {
        Object value = field(obj, name);
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    public static boolean b(Object obj, String name) {
        Object value = field(obj, name);
        return value instanceof Boolean && ((Boolean) value).booleanValue();
    }

    public static String s(Object obj, String name) {
        Object value = field(obj, name);
        return value instanceof String ? (String) value : null;
    }

    public static void set(Object obj, String name, Object value) {
        if (obj == null) {
            return;
        }
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null) {
                f.set(obj, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Field findField(Class<?> cls, String name) {
        String key = cls.getName() + '#' + name;
        Field cached = FIELD_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                FIELD_CACHE.put(key, f);
                return f;
            } catch (NoSuchFieldException ignored) {
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    public static Object call(Object target, String name, Object... args) {
        if (target == null) {
            return null;
        }
        return callInternal(target, target.getClass(), name, args, false);
    }

    public static Object callStatic(Class<?> cls, String name, Object... args) {
        return callInternal(null, cls, name, args, true);
    }

    public static int sendRequest(Object connectionsManager, Object request, Object callback) {
        Object ret = call(connectionsManager, "sendRequest", request, callback);
        return ret instanceof Number ? ((Number) ret).intValue() : 0;
    }

    private static Object callInternal(Object target, Class<?> cls, String name, Object[] args, boolean staticOnly) {
        if (args == null) {
            args = new Object[0];
        }
        String key = methodKey(cls, name, args, staticOnly);
        Method cached = METHOD_CACHE.get(key);
        if (cached != null) {
            try {
                return cached.invoke(staticOnly ? null : target, args);
            } catch (Throwable ignored) {
                // fall through and resolve again (class may have changed in tests)
            }
        }
        Method method = findMethod(cls, name, args, staticOnly);
        if (method == null) {
            return null;
        }
        METHOD_CACHE.put(key, method);
        try {
            return method.invoke(staticOnly ? null : target, args);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String methodKey(Class<?> cls, String name, Object[] args, boolean staticOnly) {
        StringBuilder sb = new StringBuilder(cls.getName());
        sb.append('#').append(staticOnly ? 's' : 'i').append('#').append(name);
        for (Object arg : args) {
            sb.append('#').append(arg == null ? "null" : arg.getClass().getName());
        }
        return sb.toString();
    }

    private static Method findMethod(Class<?> cls, String name, Object[] args, boolean staticOnly) {
        Method best = null;
        int bestScore = -1;
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                if (staticOnly != Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] pts = m.getParameterTypes();
                if (pts.length != args.length) continue;
                int score = matchScore(pts, args);
                if (score >= 0 && score > bestScore) {
                    bestScore = score;
                    best = m;
                }
            }
        }
        if (best == null) {
            for (Method m : cls.getMethods()) {
                if (!m.getName().equals(name)) continue;
                if (staticOnly != Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] pts = m.getParameterTypes();
                if (pts.length != args.length) continue;
                int score = matchScore(pts, args);
                if (score >= 0 && score > bestScore) {
                    bestScore = score;
                    best = m;
                }
            }
        }
        if (best != null) {
            try {
                best.setAccessible(true);
            } catch (Throwable ignored) {
            }
        }
        return best;
    }

    private static int matchScore(Class<?>[] pts, Object[] args) {
        int score = 0;
        for (int i = 0; i < pts.length; i++) {
            Class<?> pt = wrap(pts[i]);
            Object arg = args[i];
            if (arg == null) {
                if (pts[i].isPrimitive()) return -1;
                score += 0;
            } else if (pt.equals(arg.getClass())) {
                score += 3;
            } else if (pt.isInstance(arg)) {
                score += 2;
            } else {
                return -1;
            }
        }
        return score;
    }

    private static Class<?> wrap(Class<?> c) {
        if (!c.isPrimitive()) return c;
        if (c == int.class) return Integer.class;
        if (c == long.class) return Long.class;
        if (c == boolean.class) return Boolean.class;
        if (c == float.class) return Float.class;
        if (c == double.class) return Double.class;
        if (c == short.class) return Short.class;
        if (c == byte.class) return Byte.class;
        if (c == char.class) return Character.class;
        return c;
    }

    public static org.telegram.tgnet.TLObject boolTrue() {
        try {
            Class<?> enumCls = Class.forName(TLGEN_PACKAGE + "TLGen_Bool");
            Object value = null;
            for (Object constant : enumCls.getEnumConstants()) {
                if ("boolTrue".equals(String.valueOf(constant))) {
                    value = constant;
                    break;
                }
            }
            Class<?> wrapper = Class.forName("org.telegram.tgnet.TLEnumObject");
            for (Constructor<?> ctor : wrapper.getDeclaredConstructors()) {
                ctor.setAccessible(true);
                if (ctor.getParameterTypes().length == 1 && ctor.getParameterTypes()[0].isInstance(value)) {
                    return (org.telegram.tgnet.TLObject) ctor.newInstance(value);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            return (org.telegram.tgnet.TLObject) Class.forName("org.telegram.tgnet.TLRPC$TL_boolTrue").getDeclaredConstructor().newInstance();
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static boolean parameterMatches(Class<?> paramType, String spec) {
        if (paramType == null) return false;
        if ("int".equals(spec)) return paramType == int.class || paramType == Integer.class;
        if ("long".equals(spec)) return paramType == long.class || paramType == Long.class;
        if ("boolean".equals(spec)) return paramType == boolean.class || paramType == Boolean.class;
        if ("float".equals(spec)) return paramType == float.class || paramType == Float.class;
        if ("boolean[]".equals(spec)) return paramType == boolean[].class;
        if ("int[]".equals(spec)) return paramType == int[].class;
        if (spec.contains(".")) return paramType.getName().equals(spec) || paramType.getSimpleName().equals(spec);
        String newFull = TLGEN_PACKAGE + spec;
        String oldFull = NEW_TO_OLD.get(spec);
        String rawFull = "org.telegram.tgnet.TLRPC$" + spec;
        return paramType.getName().equals(newFull)
                || (oldFull != null && paramType.getName().equals(oldFull))
                || paramType.getName().equals(rawFull);
    }

    public static void setActionContentType(Object obj) {
        if (obj == null) return;
        Field f = findField(obj.getClass(), "contentType");
        if (f == null) return;
        Class<?> type = f.getType();
        try {
            if (type == int.class || type == Integer.class) {
                f.set(obj, Integer.valueOf(1));
            } else if (type.isEnum()) {
                for (Object constant : type.getEnumConstants()) {
                    if ("ACTION".equals(String.valueOf(constant))) {
                        f.set(obj, constant);
                        return;
                    }
                }
            } else {
                f.set(obj, Integer.valueOf(1));
            }
        } catch (Throwable ignored) {
        }
    }

    public static long peerDialogId(Object peer) {
        if (peer == null) return 0;
        long channelId = l(peer, "channel_id");
        if (channelId != 0) return -channelId;
        long chatId = l(peer, "chat_id");
        if (chatId != 0) return -chatId;
        return l(peer, "user_id");
    }

    public static Object currentUser(int account) {
        try {
            Object cfg = org.telegram.messenger.UserConfig.getInstance(account);
            return call(cfg, "getCurrentUser");
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getUser(int account, long userId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getUser", Long.valueOf(userId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getChat(int account, long chatId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getChat", Long.valueOf(chatId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getDialog(int account, long dialogId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getDialog", Long.valueOf(dialogId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getUserFull(int account, long userId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getUserFull", Long.valueOf(userId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getChatFull(int account, long chatId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getChatFull", Long.valueOf(chatId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getInputPeer(int account, long dialogId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getInputPeer", Long.valueOf(dialogId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getInputUser(int account, long userId) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return call(mc, "getInputUser", Long.valueOf(userId));
        } catch (Throwable t) {
            return null;
        }
    }

    public static Object getInputChannel(int account, Object peerOrChat) {
        try {
            Object mc = org.telegram.messenger.MessagesController.getInstance(account);
            return callStatic(org.telegram.messenger.MessagesController.class, "getInputChannel", peerOrChat);
        } catch (Throwable t) {
            return null;
        }
    }
}
