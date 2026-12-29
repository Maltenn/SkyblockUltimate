package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/** What the menu keys stand for. Only the platform's key handler asks, and only it can click. */
public final class MenuKeyRegistry implements MenuKeys {
    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;

    /**
     * @param ours whether these keys have a job in this menu at all, so that the game must not use them for something else
     * @param slot the one slot to click, or empty: no such page, or two features do not agree
     */
    public record Choice(boolean ours, OptionalInt slot) {
        static final Choice NONE = new Choice(false, OptionalInt.empty());
    }

    private final class Entry implements Subscription {
        private final Id owner;
        private final Answer answer;

        private Entry(Id owner, Answer answer) {
            this.owner = owner;
            this.answer = answer;
        }

        @Override
        public void close() {
            thread.check("MenuKeys.close");
            entries.remove(this);
        }
    }

    public MenuKeyRegistry(ClientThread thread, ErrorSink errors) {
        this.errors = errors;
        this.thread = thread;
    }

    @Override
    public Subscription answer(Id owner, Answer answer) {
        thread.check("MenuKeys.answer");
        Entry entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(answer));
        entries.add(entry);
        return entry;
    }

    @Override
    public boolean available() {
        return available;
    }

    public void report(boolean working) {
        thread.check("MenuKeys.report");
        available = working;
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public Choice choose(Key pressed, Menu menu) {
        thread.check("MenuKeys.choose");
        if (entries.isEmpty()) return Choice.NONE;
        boolean ours = false;
        boolean agreed = true;
        OptionalInt chosen = OptionalInt.empty();
        for (Entry entry : List.copyOf(entries)) {
            try {
                for (Key key : Key.values()) {
                    OptionalInt slot = entry.answer.slot(key, menu);
                    if (slot.isEmpty()) continue;
                    ours = true;
                    if (key != pressed) continue;
                    agreed &= chosen.isEmpty() || chosen.equals(slot);
                    chosen = slot;
                }
            } catch (RuntimeException | LinkageError broken) {
                // A key that goes wrong once is out until its feature starts again.
                entries.remove(entry);
                errors.report(entry.owner, "menu key", broken);
            }
        }
        return new Choice(ours, agreed ? chosen : OptionalInt.empty());
    }
}
