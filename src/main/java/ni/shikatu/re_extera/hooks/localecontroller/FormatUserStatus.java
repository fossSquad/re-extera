package ni.shikatu.re_extera.hooks.localecontroller;

import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.db.ReExteraDb;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.TlCompat;

public class FormatUserStatus extends XC_MethodHook {
    private static final ThreadLocal<Object> origStatusLocal = new ThreadLocal<>();

    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        if (!Settings.getSaveLastOnline()) {
            return;
        }
        Object user = param.args[1];
        Object status = TlCompat.field(user, "status");
        if (user == null || status == null) {
            return;
        }

        boolean isHidden = TlCompat.is(status, "TLGen_UserStatus_userStatusRecently",
                "TLGen_UserStatus_userStatusLastWeek",
                "TLGen_UserStatus_userStatusLastMonth",
                "TLGen_UserStatus_userStatusEmpty");

        if (isHidden) {
            int wasOnline = ReExteraDb.get().getLastOnline(TlCompat.l(user, "id"));
            if (wasOnline > 0) {
                origStatusLocal.set(status);
                Object exactStatus = TlCompat.create("TLGen_UserStatus_userStatusOffline");
                TlCompat.set(exactStatus, "expires", Integer.valueOf(wasOnline));
                TlCompat.set(user, "status", exactStatus);
            }
        }
    }

    public void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
        if (!Settings.getSaveLastOnline()) {
            return;
        }
        Object user = param.args[1];
        if (user == null) {
            return;
        }
        Object origStatus = origStatusLocal.get();
        if (origStatus != null) {
            boolean wasOffline = TlCompat.is(TlCompat.field(user, "status"), "TLGen_UserStatus_userStatusOffline");
            TlCompat.set(user, "status", origStatus); // restore original status
            origStatusLocal.remove();
            String res = (String) param.getResult();
            if (res != null && wasOffline) {
                param.setResult(res + " *");
            }
        }
    }
}
