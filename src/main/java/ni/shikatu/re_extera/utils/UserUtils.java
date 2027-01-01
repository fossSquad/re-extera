package ni.shikatu.re_extera.utils;

import org.telegram.messenger.UserConfig;

public final class UserUtils {
    private UserUtils() {
    }

    public static Object getUser(int currentAccount, long peer) {
        return TlCompat.getUser(currentAccount, peer);
    }

    public static Object getSelf(int currentAccount) {
        return getUser(currentAccount, UserConfig.getInstance(currentAccount).clientUserId);
    }
}
