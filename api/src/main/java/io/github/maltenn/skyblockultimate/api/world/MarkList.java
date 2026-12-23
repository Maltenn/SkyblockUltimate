package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * Saved marks as the {@link MarkEditor} shows them: a list, and for the chosen one a control per field.
 * The editor keeps nothing itself. After each call it reads {@link #entries()} again. Client thread only.
 */
@Experimental
public interface MarkList {
    /** The heading of the screen, such as "Waypoints". */
    String title();

    /** One line for an empty list that says how to add a mark. */
    String hint();

    /** In order. Entries of one group stand together. */
    List<Entry> entries();

    /** Changes one field. An unknown id or a value that does not fit changes nothing. */
    void set(String id, String field, String value);

    void remove(String id);

    /** Shows or hides a whole group in the world. */
    default void show(String group, boolean shown) {}

    /**
     * @param id names this mark for as long as the editor is open, whatever is changed about it
     * @param detail a second, quiet line, such as the position
     * @param group a heading above it, or empty for none
     * @param shown whether that group shows in the world
     * @param argb how its colour looks now
     * @param fields what can be changed, top to bottom, at most six; none for a mark that can only be deleted
     */
    @Experimental
    record Entry(String id, String name, String detail, String group, boolean shown, int argb, List<Field> fields) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(detail, "detail");
            Objects.requireNonNull(group, "group");
            fields = List.copyOf(fields);
        }
    }

    @Experimental
    enum Type {
        /** Free text. Every key typed is a change. */
        TEXT,
        /** One of the options. */
        CHOICE,
        /** Six hex digits, or empty for the mark's usual colour. */
        COLOR,
        /** A whole number from 10 to 100. */
        PERCENT
    }

    @Experimental
    record Option(String value, String name) {}

    @Experimental
    record Field(String id, String name, Type type, String value, List<Option> options) {
        public Field {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
            options = List.copyOf(options);
            if (type == Type.CHOICE && options.isEmpty()) throw new IllegalArgumentException("A choice needs options");
        }

        public Field(String id, String name, Type type, String value) {
            this(id, name, type, value, List.of());
        }
    }
}
