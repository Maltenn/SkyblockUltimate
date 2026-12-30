package io.github.maltenn.skyblockultimate.core.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.InventoryColumn;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Who fills the slots between player and crafting grid. The platform asks while the inventory is open. */
public final class InventoryColumnRegistry implements InventoryColumn {
    private final ClientThread thread;
    private final ErrorSink errors;
    private final List<Entry> entries = new ArrayList<>();
    private boolean available;

    private final class Entry implements Subscription {
        private final Id owner;
        private final Supplier<List<Piece>> pieces;

        private Entry(Id owner, Supplier<List<Piece>> pieces) {
            this.owner = owner;
            this.pieces = pieces;
        }

        @Override
        public void close() {
            thread.check("InventoryColumn.close");
            entries.remove(this);
        }
    }

    public InventoryColumnRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    @Override
    public Subscription show(Id owner, Supplier<List<Piece>> pieces) {
        thread.check("InventoryColumn.show");
        var entry = new Entry(Objects.requireNonNull(owner), Objects.requireNonNull(pieces));
        entries.add(entry);
        return entry;
    }

    @Override
    public boolean available() {
        return available;
    }

    public void report(boolean working) {
        thread.check("InventoryColumn.report");
        available = working;
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    /** The four pieces to draw now, or none. */
    public List<Piece> pieces() {
        thread.check("InventoryColumn.pieces");
        for (Entry entry : List.copyOf(entries)) {
            try {
                var pieces = entry.pieces.get();
                if (pieces.size() == SIZE) return List.copyOf(pieces);
            } catch (RuntimeException | LinkageError | AssertionError error) {
                // What goes wrong once is out until its feature starts again.
                entries.remove(entry);
                errors.report(entry.owner, "inventory column", error);
            }
        }
        return List.of();
    }
}
