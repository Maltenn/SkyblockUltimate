package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * One pending confirmation per action. A bulk button must repeat the whole batch unchanged. A yes to a drop holds for the
 * presses right after it, because SkyBlock asks twice itself, and a yes to handing something over holds long enough for the
 * button that follows: nobody is asked about one item twice.
 */
public final class ItemGuardRegistry implements ItemGuard {
    private record Entry(Id owner, Guard guard) {
    }

    public record Slotted(SkyblockItem item, int slot) {
    }

    private record StackKey(String key, String name, int count, int slot) {
    }

    private record Pending(boolean bulk, Press press, List<StackKey> keys, Instant at, List<Runnable> confirmations) {
    }

    /**
     * What the player said yes to, whatever its amount now. Each yes is kept for its slot and for {@link #NO_SLOT}, where the
     * item is once it lies in the menu: the same kind in another slot, which may be locked, is asked about again.
     */
    private record Approved(Action action, String key, String name, int slot) {
    }

    /** @param owner the feature that protects it */
    public record Warning(Id owner, SkyblockItem item, String reason, int protectedStacks) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    private final InstantSource clock;
    private final List<Entry> guards = new ArrayList<>();
    private final Map<Action, Pending> pending = new EnumMap<>(Action.class);
    private final Map<Approved, Instant> approved = new HashMap<>();
    /** How long a yes to a sale, a salvage, a trade or a craft holds after the last time it was used. */
    static final int HAND_OVER_SECONDS = 60;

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
        forget();
        return () -> {
            guards.remove(entry);
            forget();
        };
    }

    private void forget() {
        pending.clear();
        approved.clear();
    }

    private static int holds(Action action) {
        return switch (action) {
            case DROP -> CONFIRM_SECONDS;
            case SELL, SALVAGE, TRADE, CRAFT -> HAND_OVER_SECONDS;
            case USE, MOVE, MENU, FRAME, CLOSE -> 0;
        };
    }

    private static Approved approval(StackKey stack, Action action) {
        return new Approved(action, stack.key(), stack.name(), stack.slot());
    }

    private void approve(List<StackKey> keys, Action action) {
        int seconds = holds(action);
        if (seconds == 0) return;
        Instant now = clock.instant();
        approved.values().removeIf(until -> until.isBefore(now));
        for (StackKey stack : keys) {
            approved.put(approval(stack, action), now.plusSeconds(seconds));
            approved.put(new Approved(action, stack.key(), stack.name(), NO_SLOT), now.plusSeconds(seconds));
        }
    }

    /** Whether the player said yes to this one a moment ago, which keeps that yes alive. */
    private boolean stillApproved(Slotted stack, Action action) {
        if (approved.isEmpty() || holds(action) == 0) return false;
        List<StackKey> key = keys(List.of(stack));
        Instant until = approved.get(approval(key.getFirst(), action));
        if (until == null || until.isBefore(clock.instant())) return false;
        approve(key, action);
        return true;
    }

    public boolean isEmpty() {
        return guards.isEmpty();
    }

    public Optional<String> check(SkyblockItem item, Action action) {
        return check(item, action, NO_SLOT);
    }

    public Optional<String> check(SkyblockItem item, Action action, int slot) {
        return check(item, action, slot, Press.LEFT);
    }

    /** Only the same press confirms: a right click after a stopped left click is another action. */
    public Optional<String> check(SkyblockItem item, Action action, int slot, Press press) {
        return warning(item, action, slot, press).map(Warning::reason);
    }

    /** As {@link #check(SkyblockItem, Action, int, Press)}, with the feature that protects it. */
    public Optional<Warning> warning(SkyblockItem item, Action action, int slot, Press press) {
        return evaluate(List.of(new Slotted(item, slot)), action, false, press);
    }

    public Optional<Warning> checkAll(List<SkyblockItem> items, Action action) {
        return checkAll(items.stream().map(item -> new Slotted(item, NO_SLOT)).toList(), action);
    }

    // Collection keeps the existing List overload distinct after type erasure.
    public Optional<Warning> checkAll(Collection<Slotted> items, Action action) {
        return evaluate(items, action, true, Press.LEFT);
    }

    /** What a click was stopped for. */
    public record Stopped(Action action, Warning warning) {
    }

    /**
     * One click that means several things, such as selling an item and moving it out of its slot. The first
     * meaning that is protected asks, and repeating the click answers for all of them.
     */
    public Optional<Stopped> checkClick(SkyblockItem item, List<Action> meanings, int slot) {
        List<Slotted> items = List.of(new Slotted(item, slot));
        List<StackKey> keys = keys(items);
        for (Action action : meanings) {
            if (confirmed(keys, action, false, Press.LEFT) || stillApproved(items.getFirst(), action)) return Optional.empty();
        }
        for (Action action : meanings) {
            var warning = evaluate(items, action, false, Press.LEFT);
            if (warning.isPresent()) return Optional.of(new Stopped(action, warning.get()));
        }
        return Optional.empty();
    }

    private static List<StackKey> keys(Collection<Slotted> items) {
        return items.stream()
                .map(i -> new StackKey(ItemLocks.key(i.item()), i.item().name(), i.item().count(), i.slot())).toList();
    }

    private boolean confirmed(List<StackKey> keys, Action action, boolean bulk, Press press) {
        Pending last = pending.get(action);
        if (last == null || last.bulk() != bulk || last.press() != press || !last.keys().equals(keys)
                || Duration.between(last.at(), clock.instant()).compareTo(Duration.ofSeconds(CONFIRM_SECONDS)) > 0) {
            return false;
        }
        pending.remove(action);
        approve(keys, action);
        last.confirmations().forEach(Runnable::run);
        return true;
    }

    private Optional<Warning> evaluate(Collection<Slotted> items, Action action, boolean bulk, Press press) {
        if (guards.isEmpty() || items.isEmpty()) {
            return Optional.empty();
        }
        // A menu can redraw between two presses. Closing twice always works.
        List<StackKey> keys = action == Action.CLOSE ? List.of() : keys(items);
        if (confirmed(keys, action, bulk, press)) {
            return Optional.empty();
        }

        Map<Entry, List<SkyblockItem>> stopped = new LinkedHashMap<>();
        List<Entry> snapshot = List.copyOf(guards);
        String first = null;
        int count = 0;
        for (Slotted stack : items) {
            SkyblockItem item = stack.item();
            if (stillApproved(stack, action)) continue;
            for (Entry entry : snapshot) {
                try {
                    Optional<String> reason = entry.guard().reason(item, action, stack.slot(), press);
                    if (reason != null && reason.isPresent()) {
                        if (first == null) {
                            first = reason.get();
                        }
                        stopped.computeIfAbsent(entry, ignored -> new ArrayList<>()).add(item);
                        count++;
                        break;
                    }
                } catch (RuntimeException | LinkageError | AssertionError e) {
                    errors.report(entry.owner(), "item guard for " + item.id(), e);
                }
            }
        }
        if (first == null) {
            return Optional.empty();
        }
        List<Runnable> confirmations = new ArrayList<>();
        for (var group : stopped.entrySet()) {
            Entry entry = group.getKey();
            try {
                Runnable confirm = entry.guard().blocked(List.copyOf(group.getValue()), action);
                confirmations.add(() -> {
                    try {
                        confirm.run();
                    } catch (RuntimeException | LinkageError | AssertionError e) {
                        errors.report(entry.owner(), "item confirmation", e);
                    }
                });
            } catch (RuntimeException | LinkageError | AssertionError e) {
                // The item stays protected; only this guard's own note about it is lost.
                errors.report(entry.owner(), "item block", e);
            }
        }
        pending.put(action, new Pending(bulk, press, keys, clock.instant(), confirmations));
        var why = stopped.entrySet().iterator().next();
        return Optional.of(new Warning(why.getKey().owner(), why.getValue().getFirst(), first, count));
    }
}
