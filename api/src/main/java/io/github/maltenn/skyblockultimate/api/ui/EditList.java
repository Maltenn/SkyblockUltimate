package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A list the player keeps, as the {@link ListEditor} shows it: the entries, and for the chosen one a
 * control per field. The editor keeps nothing itself. After each call it reads {@link #entries()} again.
 * Client thread only.
 *
 * <p>A call that changes something throws {@link IllegalArgumentException} with one short line for the
 * player when the input is wrong, and then changes nothing.
 */
@Experimental
public interface EditList {
    /** The heading of the screen, such as "Waypoints". */
    String title();

    /** One line for an empty list and for a new entry, such as how to add one. */
    String hint();

    /** In order. Entries of one group stand together. */
    List<Entry> entries();

    /** Changes one field. An unknown id changes nothing. */
    void set(String id, String field, String value);

    /** The editor asks the player before it calls this. */
    void remove(String id);

    default boolean removable(String id) {
        return true;
    }

    /** Shows or hides a whole group, by the switch on its heading. */
    default void show(String group, boolean shown) {}

    /** What to ask for a new entry, with the values to start from. Empty when none can be added here. */
    default List<Field> blank() {
        return List.of();
    }

    /**
     * Adds an entry and returns its id.
     *
     * @param values the value of each field of {@link #blank()}
     */
    default String add(Map<String, String> values) {
        throw new IllegalArgumentException("Nothing can be added here");
    }

    /** Whether the player can put the entries in another order. */
    default boolean ordered() {
        return false;
    }

    /** Moves an entry one place, {@code by} -1 up or 1 down, and returns its id from then on. */
    default String move(String id, int by) {
        return id;
    }

    /**
     * @param id names this entry for as long as the editor is open, whatever is set on it
     * @param detail a second, quiet line, such as the position
     * @param group a heading above it with a switch, or empty for none
     * @param shown whether that group is on
     * @param argb how its colour looks now, 0 for none
     * @param icon an item to draw in place of the colour, or empty
     * @param on false for an entry that is switched off itself
     * @param fields what can be changed, top to bottom, at most seven; none for an entry that can only be deleted
     */
    @Experimental
    record Entry(String id, String name, String detail, String group, boolean shown, int argb, String icon, boolean on,
            List<Field> fields) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(detail, "detail");
            Objects.requireNonNull(group, "group");
            Objects.requireNonNull(icon, "icon");
            fields = List.copyOf(fields);
        }

        public Entry(String id, String name, String detail, String group, boolean shown, int argb, List<Field> fields) {
            this(id, name, detail, group, shown, argb, "", true, fields);
        }

        /** Without a group or a picture. */
        public Entry(String id, String name, String detail, boolean on, List<Field> fields) {
            this(id, name, detail, "", true, 0, "", on, fields);
        }
    }

    @Experimental
    enum Type {
        /** Free text. Every key typed is a change. */
        TEXT,
        /**
         * Text that counts once it is finished, by Enter or by leaving the field. For a value that does harm
         * half typed, such as a count or a name.
         */
        LINE,
        /** One of the options. */
        CHOICE,
        /** {@code true} or {@code false}. */
        SWITCH,
        /** An item, drawn beside the field: a SkyBlock id, or {@code minecraft:compass} (typed as {@code compass}). */
        ICON,
        /** Six hex digits, or empty for the entry's usual colour. */
        COLOR,
        /** A whole number from 10 to 100. */
        PERCENT
    }

    @Experimental
    record Option(String value, String name) {}

    /** @param hint what an empty text field shows, such as an example or what empty means */
    @Experimental
    record Field(String id, String name, Type type, String value, List<Option> options, String hint) {
        public Field {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(hint, "hint");
            options = List.copyOf(options);
            if (type == Type.CHOICE && options.isEmpty()) throw new IllegalArgumentException("A choice needs options");
        }

        public Field(String id, String name, Type type, String value) {
            this(id, name, type, value, List.of(), "");
        }

        public Field(String id, String name, Type type, String value, String hint) {
            this(id, name, type, value, List.of(), hint);
        }

        public Field(String id, String name, Type type, String value, List<Option> options) {
            this(id, name, type, value, options, "");
        }

        public static Field onOff(String id, String name, boolean on) {
            return new Field(id, name, Type.SWITCH, Boolean.toString(on));
        }
    }
}
