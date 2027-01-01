package ni.shikatu.re_extera;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import ni.shikatu.re_extera.utils.TlCompat;

public final class Defaults {
    public static final int ALWAYS = 1;
    public static final int GLOBAL_VALUE = 0;
    public static final int NEVER = -1;

    private static final List<String> READING_TYPES = Arrays.asList(
            "TLMethod_messages_readHistory",
            "TLMethod_messages_readEncryptedHistory",
            "TLMethod_messages_readDiscussion",
            "TLMethod_channels_readHistory",
            "TLMethod_messages_markDialogUnread",
            "TLMethod_messages_readMessageContents",
            "TLMethod_channels_readMessageContents",
            "TLMethod_messages_readReactions",
            "TLMethod_messages_readMentions",
            "TLMethod_messages_readPollVotes");

    private static final List<String> TYPING_TYPES = Arrays.asList(
            "TLMethod_messages_setTyping",
            "TLMethod_messages_setEncryptedTyping");

    private static final List<String> STORIES_TYPES = Arrays.asList(
            "TLMethod_stories_readStories",
            "TLMethod_stories_incrementStoryViews");

    private static final List<String> SEND_MESSAGE_TYPES = Arrays.asList(
            "TL_messages_sendMessage", "TL_messages_sendMedia", "TLMethod_messages_sendMultiMedia",
            "TLMethod_messages_sendInlineBotResult", "TLMethod_messages_sendEncrypted",
            "TLMethod_messages_sendEncryptedFile", "TL_messages_sendEncryptedMultiMedia",
            "TLMethod_messages_sendEncryptedService", "TLMethod_messages_sendReaction");

    private static final List<String> ONLINE_TYPES;

    static {
        java.util.ArrayList<String> list = new java.util.ArrayList<>();
        list.addAll(SEND_MESSAGE_TYPES);
        list.addAll(READING_TYPES);
        list.addAll(TYPING_TYPES);
        list.addAll(STORIES_TYPES);
        list.addAll(Arrays.asList(
                "TLMethod_messages_editMessage",
                "TLMethod_messages_createChat",
                "TLMethod_channels_createChannel",
                "TLMethod_messages_createForumTopic",
                "TLMethod_channels_leaveChannel",
                "TLMethod_messages_deleteTopicHistory",
                "TLMethod_messages_editForumTopic",
                "TLMethod_messages_updatePinnedMessage",
                "TLMethod_stories_sendStory",
                "TLMethod_phone_requestCall",
                "TLMethod_phone_acceptCall",
                "TLMethod_phone_confirmCall"));
        ONLINE_TYPES = Collections.unmodifiableList(list);
    }

    private Defaults() {
    }

    private static boolean isOneOf(Object request, List<String> types) {
        if (request == null) {
            return false;
        }
        for (String type : types) {
            if (TlCompat.is(request, type)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isReadingRequest(Object request) {
        return isOneOf(request, READING_TYPES);
    }

    public static boolean isTypingRequest(Object request) {
        return isOneOf(request, TYPING_TYPES);
    }

    public static boolean isStoriesRequest(Object request) {
        return isOneOf(request, STORIES_TYPES);
    }

    public static boolean isSendMessageRequest(Object request) {
        return isOneOf(request, SEND_MESSAGE_TYPES);
    }

    public static boolean isOnlineRequest(Object request) {
        return isOneOf(request, ONLINE_TYPES);
    }
}
