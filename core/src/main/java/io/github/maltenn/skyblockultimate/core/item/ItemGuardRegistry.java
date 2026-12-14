package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The {@link ItemGuard} service. The platform asks {@link #check} before sending a drop; a blocked
 * action is remembered, and the same action on the same item within the confirm window passes.
 * A guard that throws is reported and treated as "allow", so a bug can never lock an item.
 */
public final class ItemGuardRegistry implements ItemGuard {
    private record Entry(Id owner, Guard guard) {
    }

    private record Blocked(String key, Action action, Instant at) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final InstantSource clock;
    private final List<Entry> guards = new ArrayList<>();
    private Blocked last;

    public ItemGuardRegistry(ClientThread thread, ErrorSink errors, InstantSource clock) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Subscription add(Id owner, Guard guard) {
        thread.check("ItemGuard.add");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(guard));
        guards.add(entry);
        return () -> guards.remove(entry);
    }

    /**
     * @return the reason to show when the action must be stopped now; empty to let it through
     */
    public Optional<String> check(SkyblockItem item, Action action) {
        if (guards.isEmpty()) {
            return Optional.empty();
        }
        String key = item.uuid().orElse(item.id());
        Instant now = clock.instant();
        if (last != null && last.key().equals(key) && last.action() == action
                && Duration.between(last.at(), now).compareTo(Duration.ofSeconds(CONFIRM_SECONDS)) <= 0) {
            last = null;
            return Optional.empty();
        }
        for (Entry entry : List.copyOf(guards)) {
            try {
                Optional<String> reason = entry.guard().reason(item, action);
                if (reason != null && reason.isPresent()) {
                    last = new Blocked(key, action, now);
                    return reason;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "item guard for " + item.id(), e);
            }
        }
        return Optional.empty();
    }
}
