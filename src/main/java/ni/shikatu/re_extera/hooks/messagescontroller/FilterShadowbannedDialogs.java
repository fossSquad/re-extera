package ni.shikatu.re_extera.hooks.messagescontroller;

import de.robv.android.xposed.XC_MethodHook;
import java.util.ArrayList;
import java.util.function.Predicate;
import ni.shikatu.re_extera.utils.ShadowbanCache;
import ni.shikatu.re_extera.utils.TlCompat;

public class FilterShadowbannedDialogs extends XC_MethodHook {
    public void afterHookedMethod(XC_MethodHook.MethodHookParam param) {
        Object result = param.getResult();
        if (result instanceof ArrayList) {
            ArrayList<Object> dialogs = (ArrayList) result;
            if (dialogs.isEmpty()) {
                return;
            }
            dialogs.removeIf(new Predicate() { 
                @Override // java.util.function.Predicate
                public final boolean test(Object obj) {
                    return FilterShadowbannedDialogs.lambda$afterHookedMethod$0(obj);
                }
            });
        }
    }

    static /* synthetic */ boolean lambda$afterHookedMethod$0(Object dialog) {
        long id = TlCompat.l(dialog, "id"); return dialog != null && id > 0 && ShadowbanCache.shouldHideDialog(id);
    }
}
