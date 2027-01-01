package ni.shikatu.re_extera.hooks.messagescontroller;

import java.util.ArrayList;
import java.util.List;
import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.TlCompat;

public class PutUsers extends XC_MethodHook {
    @Override
    @SuppressWarnings("unchecked")
    public void beforeHookedMethod(MethodHookParam param) {
        try {
            if (!Settings.getSaveLastOnline()) {
                return;
            }
            
            boolean fromCache = false;
            if (param.args.length > 1 && param.args[1] instanceof Boolean) {
                fromCache = (Boolean) param.args[1];
            }
            
            if (fromCache) {
                return;
            }
            
            Object usersArg = param.args[0];
            if (!(usersArg instanceof List)) {
                return;
            }
            List<Object> copy;
            synchronized (usersArg) {
                copy = new ArrayList<>((List<Object>) usersArg);
            }
            if (copy.isEmpty()) {
                return;
            }
            
            long currentTime = System.currentTimeMillis() / 1000L;
            for (Object user : copy) {
                Object status = TlCompat.field(user, "status");
                if (user != null && status != null) {
                    if (TlCompat.is(status, "TLGen_UserStatus_userStatusOffline")) {
                        ReExteraDb.get().saveLastOnlineAsync(TlCompat.l(user, "id"), TlCompat.i(status, "expires"));
                    } else if (TlCompat.is(status, "TLGen_UserStatus_userStatusOnline")) {
                        ReExteraDb.get().saveLastOnlineAsync(TlCompat.l(user, "id"), (int) currentTime);
                    }
                }
            }
        } catch (Throwable t) {
            Main.log("PutUsers.beforeHookedMethod error: %s", t.getMessage());
        }
    }
}
