package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.CooldownShades;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/** Asks each rule once per item snapshot, and again only after the rules changed. */
public final class CooldownShadeRegistry implements CooldownShades {
    static final int CACHE_SIZE = 512;

    private record Entry(Id owner, Predicate<SkyblockItem> rule) {
    }

    private final ClientThread thread;
    private final ErrorSink errors;
    /** Replaced on change: a failing rule may switch its feature off while we ask. */
    private List<Entry> entries = List.of();
    // ItemBridge returns the same snapshot until the stack changes, so lore is never hashed here.
    private final Map<SkyblockItem, Boolean> answers = new IdentityHashMap<>();

    public CooldownShadeRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = Objects.requireNonNull(thread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription hide(Id owner, Predicate<SkyblockItem> rule) {
        thread.check("CooldownShades.hide");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(rule));
        List<Entry> added = new ArrayList<>(entries);
        added.add(entry);
        change(added);
        return () -> {
            thread.check("CooldownShades.close");
            change(entries.stream().filter(other -> other != entry).toList());
        };
    }

    private void change(List<Entry> next) {
        entries = List.copyOf(next);
        answers.clear();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public boolean hides(SkyblockItem item) {
        Boolean known = answers.get(item);
        if (known != null) {
            return known;
        }
        boolean hidden = false;
        for (Entry entry : entries) {
            Id before = CostMeter.enter(entry.owner());
            try {
                if (entry.rule().test(item)) {
                    hidden = true;
                    break;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                errors.report(entry.owner(), "cooldown shade for " + item.id(), e);
            } finally {
                CostMeter.leave(before);
            }
        }
        if (answers.size() >= CACHE_SIZE) {
            answers.clear();
        }
        answers.put(item, hidden);
        return hidden;
    }
}
