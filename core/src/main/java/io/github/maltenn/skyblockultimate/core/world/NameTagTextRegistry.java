package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class NameTagTextRegistry implements NameTagText {
    private final ClientThread thread;
    private final ErrorSink errors;
    private final Set<Id> reported = new HashSet<>();
    // A failing rewriter can be switched off, and so removed, in the middle of a loop over these.
    private final List<Entry> entries = new CopyOnWriteArrayList<>();
    private long version;

    public NameTagTextRegistry(ClientThread thread, ErrorSink errors) {
        this.thread = thread;
        this.errors = errors;
    }

    private final class Entry implements Handle {
        final Id owner;
        final Rewriter writer;

        Entry(Id owner, Rewriter writer) {
            this.owner = Objects.requireNonNull(owner);
            this.writer = Objects.requireNonNull(writer);
        }

        @Override
        public void close() {
            thread.check("NameTagText.close");
            if (entries.remove(this)) {
                version++;
            }
        }

        @Override
        public void refresh() {
            thread.check("NameTagText.refresh");
            version++;
        }
    }

    @Override
    public Handle add(Id owner, Rewriter writer) {
        thread.check("NameTagText.add");
        Entry entry = new Entry(owner, writer);
        entries.add(entry);
        version++;
        return entry;
    }

    public boolean empty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public long version() {
        return version;
    }

    /** Hiding wins over new text, whoever asked first. Between texts the first one stands. */
    public Optional<Edit> edit(Tag tag) {
        thread.check("NameTagText.edit");
        Optional<Edit> text = Optional.empty();
        for (Entry entry : entries) {
            try {
                var edit = entry.writer.rewrite(tag);
                if (edit.isPresent() && edit.get().hidden()) {
                    return edit;
                }
                if (text.isEmpty()) {
                    text = edit;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner)) {
                    errors.report(entry.owner, "name tag", e);
                }
            }
        }
        return text;
    }

    private final List<PlayerEntry> playerEntries = new CopyOnWriteArrayList<>();

    private final class PlayerEntry implements Handle {
        final Id owner;
        final PlayerRewriter writer;

        PlayerEntry(Id owner, PlayerRewriter writer) {
            this.owner = Objects.requireNonNull(owner);
            this.writer = Objects.requireNonNull(writer);
        }

        @Override
        public void close() {
            thread.check("NameTagText.close");
            if (playerEntries.remove(this)) {
                version++;
            }
        }

        @Override
        public void refresh() {
            thread.check("NameTagText.refresh");
            version++;
        }
    }

    @Override
    public Handle addPlayers(Id owner, PlayerRewriter writer) {
        thread.check("NameTagText.addPlayers");
        PlayerEntry entry = new PlayerEntry(owner, writer);
        playerEntries.add(entry);
        version++;
        return entry;
    }

    private final List<TabEntry> tabEntries = new CopyOnWriteArrayList<>();

    private final class TabEntry implements Handle {
        final Id owner;
        final TabMarker marker;

        TabEntry(Id owner, TabMarker marker) {
            this.owner = Objects.requireNonNull(owner);
            this.marker = Objects.requireNonNull(marker);
        }

        @Override
        public void close() {
            thread.check("NameTagText.close");
            tabEntries.remove(this);
        }

        @Override
        public void refresh() {}
    }

    @Override
    public Handle addTab(Id owner, TabMarker marker) {
        thread.check("NameTagText.addTab");
        TabEntry entry = new TabEntry(owner, marker);
        tabEntries.add(entry);
        return entry;
    }

    public boolean tabEmpty() {
        return tabEntries.isEmpty();
    }

    public Optional<Span> tabMark(String row) {
        for (TabEntry entry : tabEntries) {
            try {
                var mark = entry.marker.mark(row);
                if (mark.isPresent() && !mark.get().text().isBlank() && mark.get().text().length() <= 24) return mark;
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner)) errors.report(entry.owner, "tab mark", e);
            }
        }
        return Optional.empty();
    }

    public boolean playersEmpty() {
        return playerEntries.isEmpty();
    }

    public int playerSize() {
        return playerEntries.size();
    }

    public Optional<Edit> editPlayer(PlayerTag tag) {
        thread.check("NameTagText.editPlayer");
        for (PlayerEntry entry : playerEntries) {
            try {
                var edit = entry.writer.rewrite(tag);
                if (edit.isPresent()) {
                    return edit;
                }
            } catch (RuntimeException | LinkageError | AssertionError e) {
                if (reported.add(entry.owner)) {
                    errors.report(entry.owner, "name tag", e);
                }
            }
        }
        return Optional.empty();
    }
}
