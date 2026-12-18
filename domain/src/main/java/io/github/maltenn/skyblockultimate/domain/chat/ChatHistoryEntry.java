package io.github.maltenn.skyblockultimate.domain.chat;

import java.util.Objects;

public record ChatHistoryEntry(long epochMs, String source, String tag, String json, String plain) {
    public ChatHistoryEntry {
        Objects.requireNonNull(source);
        Objects.requireNonNull(tag);
        Objects.requireNonNull(json);
        Objects.requireNonNull(plain);
    }
}
