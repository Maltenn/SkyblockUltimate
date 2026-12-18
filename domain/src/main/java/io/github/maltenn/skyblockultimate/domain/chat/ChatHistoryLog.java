package io.github.maltenn.skyblockultimate.domain.chat;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Input and output are newest first. Age is based on original arrival, never on reload. */
public record ChatHistoryLog(int keepDays, Predicate<String> isPrivate) {
    public record Settings(int saved, boolean savePrivate, long nowMs) {}

    static final Gson JSON = new Gson();

    public List<ChatHistoryEntry> snapshot(List<ChatHistoryEntry> newestFirst, Settings view) {
        List<ChatHistoryEntry> result = new ArrayList<>();
        int remaining = ChatHistoryLimits.MAX_FILE_BYTES - 512; // bounded header
        for (ChatHistoryEntry entry : newestFirst) {
            if (result.size() >= view.saved()) break;
            if (!current(entry, view.nowMs()) || entry.plain().isBlank()
                    || (!view.savePrivate() && isPrivate.test(entry.plain()))) continue;
            if (entry.json().getBytes(UTF_8).length > ChatHistoryLimits.MAX_ENTRY_JSON) {
                entry = new ChatHistoryEntry(entry.epochMs(), entry.source(), entry.tag(), "", entry.plain());
            }
            remaining -= JSON.toJson(entry).getBytes(UTF_8).length + 1;
            if (remaining < 0) break;
            result.add(entry);
        }
        return List.copyOf(result);
    }

    public List<ChatHistoryEntry> restorable(List<ChatHistoryEntry> stored, long nowMs, int room) {
        return stored.stream().filter(entry -> current(entry, nowMs)).limit(Math.max(0, room)).toList();
    }

    private boolean current(ChatHistoryEntry entry, long nowMs) {
        return keepDays == 0 || entry.epochMs() >= nowMs - keepDays * 86_400_000L;
    }
}
