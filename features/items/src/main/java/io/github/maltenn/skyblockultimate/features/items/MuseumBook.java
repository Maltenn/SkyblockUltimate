package io.github.maltenn.skyblockultimate.features.items;

import com.google.gson.Gson;
import java.util.*;

final class MuseumBook {
    enum Status { DONATED, MISSING, PENDING, UNKNOWN }
    record Seen(Status status, long seenAt, String category, boolean wasMissing) {}
    private static final Gson JSON = new Gson();
    private final Map<String, Seen> seen = new HashMap<>();
    Long done, total, special, milestone, xp, xpTotal;
    Double percent;

    String encode() { return JSON.toJson(this); }

    static MuseumBook decode(String saved) {
        try {
            var book = JSON.fromJson(saved, MuseumBook.class);
            if (book != null && book.seen != null && book.seen.values().stream()
                    .allMatch(value -> value != null && value.status != null)) return book;
        } catch (RuntimeException malformed) {
            // A damaged label must not prevent relearning pages.
        }
        return new MuseumBook();
    }

    Status status(String key, long now) {
        var value = seen.get(key);
        if (value == null) return Status.UNKNOWN;
        if (value.status == Status.PENDING && now - value.seenAt >= 600_000) {
            return value.wasMissing ? Status.MISSING : Status.UNKNOWN;
        }
        return value.status;
    }

    Set<String> observed() { return Collections.unmodifiableSet(seen.keySet()); }

    String category(String id) { return seen.get(id).category; }

    void apply(MuseumMenuRead read, MuseumChains chains, long now) {
        if (read.done != null) {
            done = read.done;
            total = read.total;
        }
        if (read.special != null) special = read.special;
        if (read.milestone != null) milestone = read.milestone;
        if (read.percent != null) percent = read.percent;
        if (read.xp != null) {
            xp = read.xp;
            xpTotal = read.xpTotal;
        }
        read.states.forEach((id, state) -> {
            Status old = status(id, now);
            if (state == Status.PENDING && (old == Status.DONATED || old == Status.PENDING)) return;
            seen.put(id, new Seen(state, now, read.category == null && seen.containsKey(id)
                    ? category(id) : read.category, old == Status.MISSING));
        });
    }

    Set<String> covered(MuseumChains chains, long now) {
        var result = new HashSet<String>();
        for (String id : seen.keySet()) {
            if (status(id, now) == Status.DONATED) result.addAll(chains.covered(id));
        }
        return result;
    }
}
