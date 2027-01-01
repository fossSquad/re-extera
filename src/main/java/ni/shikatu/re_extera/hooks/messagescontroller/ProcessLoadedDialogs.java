package ni.shikatu.re_extera.hooks.messagescontroller;

import de.robv.android.xposed.XC_MethodHook;
import java.util.ArrayList;
import java.util.Iterator;
import ni.shikatu.re_extera.Main;
import ni.shikatu.re_extera.utils.ShadowbanCache;
import ni.shikatu.re_extera.utils.TlCompat;

public class ProcessLoadedDialogs extends XC_MethodHook {
    public void beforeHookedMethod(XC_MethodHook.MethodHookParam param) {
        Object dialogsRes = param.args[0];
        if (!TlCompat.is(dialogsRes, "TLGen_messages_Dialogs")) {
            return;
        }
        Object messagesDialogs = dialogsRes;
        ArrayList<Object> dialogs = (ArrayList<Object>) TlCompat.field(messagesDialogs, "dialogs");
        if (dialogs == null || dialogs.isEmpty()) {
            return;
        }
        int removed = 0;
        Iterator<Object> iterator = dialogs.iterator();
        while (iterator.hasNext()) {
            Object dialog = iterator.next();
            long id = TlCompat.l(dialog, "id");
            if (id > 0 && ShadowbanCache.shouldHideDialog(id)) {
                iterator.remove();
                removed++;
            }
        }
        if (removed > 0) {
            Main.log("ProcessLoadedDialogs: filtered %d shadowbanned dialogs", Integer.valueOf(removed));
        }
    }
}
