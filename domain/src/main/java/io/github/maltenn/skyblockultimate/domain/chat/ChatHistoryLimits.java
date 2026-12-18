package io.github.maltenn.skyblockultimate.domain.chat;

public final class ChatHistoryLimits {
    public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    public static final int MAX_ENTRY_JSON = 32 * 1024;
    public static final int MAX_SCOPES = 16;

    private ChatHistoryLimits() {}

    public static int messages(long setting) {
        return Math.clamp(setting, 100, 5000);
    }

    public static int lines(int messages) {
        return Math.min(messages, 5000) * 3;
    }

    public static int saved(long saved, int messages) {
        return Math.clamp(saved, 0, messages);
    }
}
