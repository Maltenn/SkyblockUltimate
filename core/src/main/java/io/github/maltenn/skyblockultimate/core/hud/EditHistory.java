package io.github.maltenn.skyblockultimate.core.hud;

import io.github.maltenn.skyblockultimate.api.Id;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Undo and redo for layout edits. Each edit stores, per changed entry, what was stored at that
 * scope before and after ({@code null} meaning no entry), so undo restores the file exactly,
 * including "this widget had no override here".
 */
public final class EditHistory {
    public static final int LIMIT = 200;

    /** One changed entry. {@code scope} is {@code null} for the base layout. */
    public record Change(Id scope, Id widget, WidgetLayout before, WidgetLayout after) {
    }

    /** A change of the size of all cards. */
    public record Size(float before, float after) {
    }

    /**
     * One user action, such as a drag of five widgets.
     *
     * @param size what it did to the size of all cards, or null
     */
    public record Edit(String name, List<Change> changes, Size size) {
        public Edit {
            changes = List.copyOf(changes);
        }

        public Edit(String name, List<Change> changes) {
            this(name, changes, null);
        }
    }

    private final Deque<Edit> undo = new ArrayDeque<>();
    private final Deque<Edit> redo = new ArrayDeque<>();

    /** Records an edit that was already applied. Empty edits are ignored. */
    public void record(Edit edit) {
        if (edit.changes().isEmpty() && edit.size() == null) {
            return;
        }
        undo.push(edit);
        if (undo.size() > LIMIT) {
            undo.removeLast();
        }
        redo.clear();
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    /** Name of the edit undo would revert, for the editor's tooltip. */
    public String nextUndoName() {
        return undo.isEmpty() ? null : undo.peek().name();
    }

    public boolean undo(HudLayout layout) {
        if (undo.isEmpty()) {
            return false;
        }
        Edit edit = undo.pop();
        List<Change> changes = edit.changes();
        for (int i = changes.size() - 1; i >= 0; i--) {
            Change c = changes.get(i);
            layout.put(c.scope(), c.widget(), c.before());
        }
        if (edit.size() != null) {
            layout.setCardScale(edit.size().before());
        }
        redo.push(edit);
        return true;
    }

    public boolean redo(HudLayout layout) {
        if (redo.isEmpty()) {
            return false;
        }
        Edit edit = redo.pop();
        for (Change c : edit.changes()) {
            layout.put(c.scope(), c.widget(), c.after());
        }
        if (edit.size() != null) {
            layout.setCardScale(edit.size().after());
        }
        undo.push(edit);
        return true;
    }

    public void clear() {
        undo.clear();
        redo.clear();
    }
}
