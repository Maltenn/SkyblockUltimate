package io.github.maltenn.skyblockultimate.core.diagnostics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;

/** Session-only history. Repeating a problem refreshes its position without evicting another. */
public final class RecentProblems {
    public record Problem(long atMillis, String owner, String during, String message, int count) {}
    private record Key(String owner, String during, String message) {}

    private final LinkedHashMap<Key, Problem> entries = new LinkedHashMap<>();
    private final LongSupplier millis;

    public RecentProblems() {
        this(System::currentTimeMillis);
    }

    RecentProblems(LongSupplier millis) {
        this.millis = millis;
    }

    public void add(String owner, String during, Throwable error) {
        add(owner, during, error.getClass().getSimpleName() + ": " + Objects.toString(error.getMessage(), ""));
    }

    public synchronized void add(String owner, String during, String message) {
        Key key = new Key(owner, during, message);
        Problem old = entries.remove(key);
        entries.put(key, new Problem(millis.getAsLong(), owner, during, message, old == null ? 1 : old.count() + 1));
        if (entries.size() > 25) entries.pollFirstEntry();
    }

    public synchronized List<Problem> snapshot() {
        return List.copyOf(entries.reversed().values());
    }
}
