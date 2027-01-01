package ni.shikatu.re_extera.hooks.peercolor;

import de.robv.android.xposed.XC_MethodHook;
import ni.shikatu.re_extera.settings.Settings;
import ni.shikatu.re_extera.utils.TlCompat;

public class DisableColoredReplies {
    
    public static class UserColorId extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            if (Settings.getDisableColoredReplies()) {
                if (param.args[0] != null) {
                    param.setResult((int) (TlCompat.l(param.args[0], "id") % 7));
                } else {
                    param.setResult(0);
                }
            }
        }
    }

    public static class UserEmojiId extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            if (Settings.getDisableColoredReplies()) {
                param.setResult(0L);
            }
        }
    }

    public static class ChatColorId extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            if (Settings.getDisableColoredReplies()) {
                if (param.args[0] != null) {
                    param.setResult((int) (TlCompat.l(param.args[0], "id") % 7));
                } else {
                    param.setResult(0);
                }
            }
        }
    }

    public static class ChatEmojiId extends XC_MethodHook {
        @Override
        public void beforeHookedMethod(MethodHookParam param) {
            if (Settings.getDisableColoredReplies()) {
                param.setResult(0L);
            }
        }
    }
}
