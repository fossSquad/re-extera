package ni.shikatu.re_extera.hooks.userconfig;

import android.util.Base64;
import de.robv.android.xposed.XC_MethodHook;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.AccountUtils;
import ni.shikatu.re_extera.utils.TlCompat;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

public class isPremium extends XC_MethodHook {

    private static final Set<Long> fakePremiumUsers = Collections.newSetFromMap(new ConcurrentHashMap<Long, Boolean>());
    private static final ThreadLocal<ArrayList<Object>> strippedUsers = new ThreadLocal<>();
    private static final ThreadLocal<Object> strippedUser = new ThreadLocal<>();

    @Override
    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        if (!Settings.getLocalPremium()) {
            return;
        }
        int account = AccountUtils.getCurrentAccount(param.thisObject);
        if (isRealPremium(account)) {
            return;
        }
        try {
            patchUser(account, TlCompat.currentUser(account));
        } catch (Throwable ignored) {
        }
        param.setResult(true);
    }

    private static String encodeField(TLRPC.TL_peerColor color) {
        if (color == null) {
            return null;
        }
        try {
            int size = color.getObjectSize();
            NativeByteBuffer buffer = new NativeByteBuffer(size);
            color.serializeToStream(buffer);
            int written = buffer.position();
            byte[] out;
            if (buffer.buffer.hasArray()) {
                out = new byte[written];
                System.arraycopy(buffer.buffer.array(), buffer.buffer.arrayOffset(), out, 0, written);
            } else {
                out = new byte[written];
                buffer.buffer.position(0);
                buffer.buffer.get(out, 0, written);
            }
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Throwable e) {
            Main.log("LocalPremium encode color failed: %s", e.getMessage());
            return null;
        }
    }

    private static TLRPC.TL_peerColor decodeColorField(String base64Value) {
        if (base64Value == null) {
            return null;
        }
        try {
            byte[] bytes = Base64.decode(base64Value, Base64.NO_WRAP);
            NativeByteBuffer buffer = new NativeByteBuffer(bytes.length);
            buffer.writeBytes(bytes);
            buffer.position(0);
            TLRPC.TL_peerColor color = new TLRPC.TL_peerColor();
            color.readParams(buffer, true);
            return color;
        } catch (Throwable e) {
            Main.log("LocalPremium decode color failed: %s", e.getMessage());
            return null;
        }
    }

    private static void rememberFieldsIfPresent(int account, Object user) {
        try {
            Object color = TlCompat.field(user, "color");
            if (color instanceof TLRPC.TL_peerColor) {
                String enc = encodeField((TLRPC.TL_peerColor) color);
                if (enc != null) {
                    Settings.setCachedPremiumField(account, "color", enc);
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Object color = TlCompat.field(user, "profile_color");
            if (color instanceof TLRPC.TL_peerColor) {
                String enc = encodeField((TLRPC.TL_peerColor) color);
                if (enc != null) {
                    Settings.setCachedPremiumField(account, "profile_color", enc);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void recordRealPremium(int account, Object user) {
        if (user == null || TlCompat.b(user, "min")) {
            return;
        }
        try {
            long id = TlCompat.l(user, "id");
            if (id != UserConfig.getInstance(account).getClientUserId()) {
                return;
            }
            int value = TlCompat.b(user, "premium") ? 1 : 0;
            if (Settings.getRealPremium(account) != value) {
                Settings.setRealPremium(account, value == 1);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isRealPremium(int account) {
        if (Settings.getRealPremium(account) == 1) {
            return true;
        }
        if (Settings.getRealPremium(account) == 0) {
            return false;
        }
        try {
            UserConfig cfg = UserConfig.getInstance(account);
            if (cfg != null) {
                Object user = TlCompat.call(cfg, "getCurrentUser");
                if (user != null && TlCompat.b(user, "premium") && !fakePremiumUsers.contains(TlCompat.l(user, "id"))) {
                    Settings.setRealPremium(account, true);
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isEnabledForAccount(int account) {
        return Settings.getLocalPremium() && !isRealPremium(account);
    }

    public static void cacheEmojiStatus(int account, Object requestedStatusObj) {
        if (!isEnabledForAccount(account) || requestedStatusObj == null || !(requestedStatusObj instanceof TLRPC.EmojiStatus)) {
            return;
        }
        TLRPC.EmojiStatus requestedStatus = (TLRPC.EmojiStatus) requestedStatusObj;
        if (requestedStatus instanceof TLRPC.TL_emojiStatusEmpty) {
            Settings.setLocalPremiumEmojiStatus(account, 0L, 0);
            return;
        }
        long documentId = getEmojiStatusDocumentId(requestedStatus);
        int until = requestedStatus.until;
        if (documentId <= 0L) {
            try {
                Object user = TlCompat.currentUser(account);
                Object emojiStatus = user != null ? TlCompat.field(user, "emoji_status") : null;
                if (emojiStatus instanceof TLRPC.EmojiStatus) {
                    documentId = getEmojiStatusDocumentId((TLRPC.EmojiStatus) emojiStatus);
                    until = ((TLRPC.EmojiStatus) emojiStatus).until;
                }
            } catch (Throwable ignored) {
            }
        }
        if (documentId > 0L) {
            Settings.setLocalPremiumEmojiStatus(account, documentId, until);
        }
    }

    private static long getEmojiStatusDocumentId(TLRPC.EmojiStatus status) {
        if (status instanceof TLRPC.TL_emojiStatus) {
            return ((TLRPC.TL_emojiStatus) status).document_id;
        }
        if (status instanceof TLRPC.TL_emojiStatusCollectible) {
            return ((TLRPC.TL_emojiStatusCollectible) status).document_id;
        }
        return 0L;
    }

    private static void applyCachedEmojiStatus(int account, Object user) {
        long documentId = Settings.getLocalPremiumEmojiStatusId(account);
        if (documentId == Long.MIN_VALUE) {
            return;
        }
        if (documentId == 0L) {
            TlCompat.set(user, "emoji_status", new TLRPC.TL_emojiStatusEmpty());
            return;
        }
        TLRPC.TL_emojiStatus status = new TLRPC.TL_emojiStatus();
        status.document_id = documentId;
        int until = Settings.getLocalPremiumEmojiStatusUntil(account);
        if (until > 0) {
            status.flags |= 1;
            status.until = until;
        }
        TlCompat.set(user, "emoji_status", status);
    }

    public static void patchUser(int account, Object user) {
        if (user == null || !Settings.getLocalPremium()) {
            return;
        }
        if (isRealPremium(account)) {
            return;
        }
        long myId;
        try {
            myId = UserConfig.getInstance(account).getClientUserId();
        } catch (Throwable e) {
            return;
        }
        long userId = TlCompat.l(user, "id");
        if (userId != myId) {
            return;
        }

        if (!TlCompat.b(user, "premium")) {
            rememberFieldsIfPresent(account, user);
            TlCompat.set(user, "premium", Boolean.TRUE);
            fakePremiumUsers.add(userId);
        }

        if (TlCompat.field(user, "color") == null) {
            TLRPC.TL_peerColor cached = decodeColorField(Settings.getCachedPremiumField(account, "color"));
            if (cached != null) {
                TlCompat.set(user, "color", cached);
            }
        }
        if (TlCompat.field(user, "profile_color") == null) {
            TLRPC.TL_peerColor cached = decodeColorField(Settings.getCachedPremiumField(account, "profile_color"));
            if (cached != null) {
                TlCompat.set(user, "profile_color", cached);
            }
        }
        applyCachedEmojiStatus(account, user);
    }

    public static void refresh(int account) {
        try {
            Object user = TlCompat.currentUser(account);
            boolean wasPremium = user != null && TlCompat.b(user, "premium");
            Object oldStatus = user != null ? TlCompat.field(user, "emoji_status") : null;
            long oldEmojiStatusId = oldStatus instanceof TLRPC.EmojiStatus ? getEmojiStatusDocumentId((TLRPC.EmojiStatus) oldStatus) : 0L;
            int oldEmojiStatusUntil = oldStatus instanceof TLRPC.EmojiStatus ? ((TLRPC.EmojiStatus) oldStatus).until : 0;
            patchUser(account, user);
            Object newStatus = user != null ? TlCompat.field(user, "emoji_status") : null;
            long newEmojiStatusId = newStatus instanceof TLRPC.EmojiStatus ? getEmojiStatusDocumentId((TLRPC.EmojiStatus) newStatus) : 0L;
            int newEmojiStatusUntil = newStatus instanceof TLRPC.EmojiStatus ? ((TLRPC.EmojiStatus) newStatus).until : 0;
            if (user != null && TlCompat.b(user, "premium") && fakePremiumUsers.contains(TlCompat.l(user, "id")) &&
                    (!wasPremium || oldEmojiStatusId != newEmojiStatusId || oldEmojiStatusUntil != newEmojiStatusUntil)) {
                notifyPremiumState(account, user);
            }
        } catch (Throwable e) {
            Main.log("LocalPremium.refresh: %s", e.getMessage());
        }
    }

    private static void notifyPremiumState(final int account, final Object user) {
        AndroidUtilities.runOnUIThread(new Runnable() {
            @Override
            public void run() {
                MessagesController.getInstance(account).updatePremium(true);
                NotificationCenter center = NotificationCenter.getInstance(account);
                center.postNotificationName(NotificationCenter.currentUserPremiumStatusChanged, new Object[0]);
                center.postNotificationName(NotificationCenter.userEmojiStatusUpdated, user);
                center.postNotificationName(NotificationCenter.mainUserInfoChanged, new Object[0]);
            }
        });
    }

    public static void restore(int account) {
        try {
            UserConfig cfg = UserConfig.getInstance(account);
            Object user = TlCompat.call(cfg, "getCurrentUser");
            long userId = TlCompat.l(user, "id");
            if (user != null && fakePremiumUsers.remove(userId)) {
                TlCompat.set(user, "premium", Boolean.FALSE);
                cfg.saveConfig(false);
            }
        } catch (Throwable e) {
            Main.log("LocalPremium.restore: %s", e.getMessage());
        }
    }

    public static Method[] findSaveConfigLambdas() {
        ArrayList<Method> methods = new ArrayList<>();
        try {
            for (Method method : UserConfig.class.getDeclaredMethods()) {
                if (!method.getName().startsWith("lambda$saveConfig$")) {
                    continue;
                }
                Class<?>[] parameterTypes = method.getParameterTypes();
                if (parameterTypes.length != 1 || parameterTypes[0] != boolean.class) {
                    continue;
                }
                method.setAccessible(true);
                methods.add(method);
            }
        } catch (Throwable e) {
            Main.log("LocalPremium findSaveConfigLambdas: %s", e.getMessage());
        }
        return methods.toArray(new Method[0]);
    }

    public static class SetCurrentUserHook extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            if (!Settings.getLocalPremium()) {
                return;
            }
            try {
                Object user = param.args[0];
                int account = AccountUtils.getCurrentAccount(param.thisObject);
                patchUser(account, user);
            } catch (Throwable e) {
                Main.log("LocalPremium.SetCurrentUserHook: %s", e.getMessage());
            }
        }
    }

    public static class PutUserHook extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            try {
                Object user = param.args[0];
                int account = AccountUtils.getCurrentAccount(param.thisObject);
                if (param.args.length > 1 && Boolean.FALSE.equals(param.args[1])) {
                    recordRealPremium(account, user);
                }
                patchUser(account, user);
            } catch (Throwable e) {
                Main.log("LocalPremium.PutUserHook: %s", e.getMessage());
            }
        }
    }

    public static class PutUsersHook extends XC_MethodHook {
        @Override
        @SuppressWarnings("unchecked")
        public void beforeHookedMethod(MethodHookParam param) {
            try {
                List<Object> users = (List<Object>) param.args[0];
                if (users == null || users.isEmpty()) {
                    return;
                }
                int account = AccountUtils.getCurrentAccount(param.thisObject);
                boolean fromServer = param.args.length > 1 && Boolean.FALSE.equals(param.args[1]);
                for (Object user : users) {
                    if (fromServer) {
                        recordRealPremium(account, user);
                    }
                    patchUser(account, user);
                }
            } catch (Throwable e) {
                Main.log("LocalPremium.PutUsersHook: %s", e.getMessage());
            }
        }
    }

    public static class PutUsersInternalHook extends XC_MethodHook {
        @Override
        @SuppressWarnings("unchecked")
        public void beforeHookedMethod(MethodHookParam param) {
            try {
                List<Object> users = (List<Object>) param.args[0];
                if (users == null || users.isEmpty()) {
                    return;
                }
                ArrayList<Object> stripped = null;
                for (Object user : users) {
                    if (user != null && TlCompat.b(user, "premium") && fakePremiumUsers.contains(TlCompat.l(user, "id"))) {
                        TlCompat.set(user, "premium", Boolean.FALSE);
                        if (stripped == null) {
                            stripped = new ArrayList<>();
                        }
                        stripped.add(user);
                    }
                }
                if (stripped != null) {
                    strippedUsers.set(stripped);
                }
            } catch (Throwable e) {
                Main.log("LocalPremium.PutUsersInternalHook: %s", e.getMessage());
            }
        }

        @Override
        public void afterHookedMethod(MethodHookParam param) {
            try {
                ArrayList<Object> stripped = strippedUsers.get();
                if (stripped == null) {
                    return;
                }
                strippedUsers.remove();
                for (Object user : stripped) {
                    TlCompat.set(user, "premium", Boolean.TRUE);
                }
            } catch (Throwable e) {
                Main.log("LocalPremium.PutUsersInternalHook restore: %s", e.getMessage());
            }
        }
    }

    public static class SaveConfigHook extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            try {
                UserConfig cfg = (UserConfig) param.thisObject;
                Object user = TlCompat.call(cfg, "getCurrentUser");
                if (user != null && TlCompat.b(user, "premium") && fakePremiumUsers.contains(TlCompat.l(user, "id"))) {
                    TlCompat.set(user, "premium", Boolean.FALSE);
                    strippedUser.set(user);
                }
            } catch (Throwable e) {
                Main.log("LocalPremium.SaveConfigHook: %s", e.getMessage());
            }
        }

        @Override
        public void afterHookedMethod(MethodHookParam param) {
            Object user = strippedUser.get();
            if (user != null) {
                strippedUser.remove();
                TlCompat.set(user, "premium", Boolean.TRUE);
            }
        }
    }
}
