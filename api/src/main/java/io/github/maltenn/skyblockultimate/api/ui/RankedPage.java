package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a {@link RankedPages} screen shows: a list in the feature's own order on the left, everything about the picked
 * row on the right. Asked again on the client thread whenever {@link #version} changes; the picked row stays picked by
 * its id. Read cached state only.
 */
@Experimental
public interface RankedPage {
    /** Whether the player can do what a row says. */
    @Experimental
    enum State {
        /** Now. */
        READY,
        /** Something is missing, which the details name. */
        MISSING,
        /** Not known yet, for example because a menu was never opened. */
        UNKNOWN
    }

    /**
     * One line of the list.
     *
     * @param id stays the same while the row means the same thing
     * @param icon a SkyBlock item id or {@code minecraft:item}
     * @param color of the name, for example a rarity
     * @param note small, under the name
     * @param gain what it brings, large at the right
     * @param price a price or a word instead of one, small under the gain
     * @param group the heading it stands under; rows of one group follow each other. Empty for none
     */
    @Experimental
    record Row(String id, String icon, String name, ColorRef color, String note, String gain, String price, State state,
               String group) {
        public Row {
            Objects.requireNonNull(id);
            Objects.requireNonNull(icon);
            Objects.requireNonNull(name);
            Objects.requireNonNull(color);
            Objects.requireNonNull(note);
            Objects.requireNonNull(gain);
            Objects.requireNonNull(price);
            Objects.requireNonNull(state);
            Objects.requireNonNull(group);
        }
    }

    /**
     * A button under the details: one command per press, under the rules of every {@link MenuButton}, or something on
     * the client alone.
     *
     * @param main drawn in the accent, last at the right; one at most
     */
    @Experimental
    record Action(String label, boolean main, Optional<MenuButton> command, Optional<Runnable> local) {
        public Action {
            Objects.requireNonNull(label);
            if (command.isPresent() == local.isPresent()) throw new IllegalArgumentException("One action, not two or none");
        }

        public static Action local(String label, Runnable run) {
            return new Action(label, false, Optional.empty(), Optional.of(run));
        }

        public static Action command(MenuButton button) {
            return new Action(button.label(), false, Optional.of(button), Optional.empty());
        }

        public Action asMain() {
            return new Action(label, true, command, local);
        }
    }

    String title();

    /** A few facts beside the title, with dots between them. */
    default String facts() {
        return "";
    }

    /** Changes whenever anything here says something else, except the search and the open tab. Asked every tick. */
    long version();

    /** Lines over the list: totals, or what still has to be read. */
    default List<Element> summary() {
        return List.of();
    }

    /** The same for one tab, where a view needs lines of its own. */
    default List<Element> summary(int tab) {
        return summary();
    }

    /** Views of the list. Fewer than two show no tabs. */
    default List<String> tabs() {
        return List.of();
    }

    /** @param tab an index into {@link #tabs}, 0 without any */
    List<Row> rows(int tab);

    /** What stands in place of an empty list. */
    default String nothing(int tab) {
        return "Nothing here";
    }

    /** Everything about a row, from top to bottom. Longer texts wrap. */
    List<Element> details(String id);

    default List<Action> actions(String id) {
        return List.of();
    }

    /** Buttons beside the title that change the whole page, with what is chosen as their label. */
    default List<Action> options() {
        return List.of();
    }

    /** The tab and row to begin with, empty for the first. */
    default Optional<String> start() {
        return Optional.empty();
    }

    default int startTab() {
        return 0;
    }

    /** The screen is gone. */
    default void closed() {
    }
}
