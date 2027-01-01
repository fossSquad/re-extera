package ni.shikatu.re_extera.utils;

import ni.shikatu.re_extera.settings.Settings;
import org.telegram.tgnet.TLRPC;

public final class TextUtils {
    private TextUtils() {
    }

    public static TLRPC.TL_messageEntityBlockquote createNewBlockQuote(String text) {
        TLRPC.TL_messageEntityBlockquote quote = new TLRPC.TL_messageEntityBlockquote();
        quote.offset = 0;
        quote.collapsed = Settings.getUseExpandableBlockQuote();
        quote.length = text.length();
        return quote;
    }

    public static TLRPC.TL_inputMessageEntityMentionName createNewMentionQuote(Object user, int length) {
        TLRPC.TL_inputMessageEntityMentionName mention = new TLRPC.TL_inputMessageEntityMentionName();
        Object inputUser = TlCompat.create("TLGen_InputUser_inputUser");
        TlCompat.set(inputUser, "user_id", Long.valueOf(TlCompat.l(user, "id")));
        TlCompat.set(inputUser, "access_hash", Long.valueOf(TlCompat.l(user, "access_hash")));
        TlCompat.set(mention, "user_id", inputUser);
        mention.offset = 0;
        mention.length = length;
        return mention;
    }

    public static TLRPC.TL_messageEntityTextUrl createNewTextUrlQuote(String url, int length) {
        TLRPC.TL_messageEntityTextUrl entity = new TLRPC.TL_messageEntityTextUrl();
        entity.url = url;
        entity.offset = 0;
        entity.length = length;
        return entity;
    }
}
