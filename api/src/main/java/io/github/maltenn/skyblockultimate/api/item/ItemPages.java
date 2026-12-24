package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Many remembered pages at once: item grids in one scrolling screen, which a {@link ClientMenus.Model}
 * shows in place of its chest. Pressing a page is a left click on its {@code slot}. A place whose slots
 * nobody knows is a {@link Page#list list} of lines instead, and a press on a line clicks the line's slot.
 *
 * @param title a word or two for the sheet
 * @param summary one short line for all pages together
 * @param empty what to say when there is no page at all
 * @param other a button beside the search box, for example to another view
 */
@Experimental
public record ItemPages(String title, String summary, String empty, List<Page> pages, Optional<Action> other) {
    /** The pages of the storage. */
    public ItemPages(String summary, String empty, List<Page> pages, Optional<Action> other) {
        this("Storage", summary, empty, pages, other);
    }

    public ItemPages {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(empty, "empty");
        Objects.requireNonNull(other, "other");
        pages = List.copyOf(pages);
    }

    /**
     * One page: a line with its name and a note, over its slots, nine in a row.
     *
     * @param slot the model's slot this page stands for, different for each page and the same for one page
     *     as long as the screen is open
     * @param size how many slots it has, 0 when nobody knows what is in it
     * @param found places of the items that match the search, which dims the others; empty without a search
     * @param closed why no press opens it, shown in place of the note while it is pointed at; empty when one does
     * @param rows the lines of a place without a grid, one an item; {@code size} counts them then
     * @param verb what a press does to it, such as {@code open}
     */
    @Experimental
    public record Page(int slot, String title, String note, Tone tone, int size, List<Item> items,
                       Optional<Set<Integer>> found, String closed, List<Row> rows, String verb) {
        /** A page of slots, or one nobody has looked into. */
        public Page(int slot, String title, String note, Tone tone, int size, List<Item> items,
                    Optional<Set<Integer>> found, String closed) {
            this(slot, title, note, tone, size, items, found, closed, List.of(), "open");
        }

        /** A place that is known by what lies in it, not by where. */
        public static Page list(int slot, String title, String note, Tone tone, List<Row> rows, String closed, String verb) {
            return new Page(slot, title, note, tone, rows.size(), List.of(), Optional.empty(), closed, rows, verb);
        }

        public Page {
            Objects.requireNonNull(title, "title");
            Objects.requireNonNull(note, "note");
            Objects.requireNonNull(tone, "tone");
            Objects.requireNonNull(closed, "closed");
            Objects.requireNonNull(verb, "verb");
            items = List.copyOf(items);
            rows = List.copyOf(rows);
            if (!rows.isEmpty() && (size != rows.size() || !items.isEmpty())) {
                throw new IllegalArgumentException("Either lines or slots");
            }
            found = found.map(Set::copyOf);
            if (size < 0 || items.stream().anyMatch(item -> item.place() < 0 || item.place() >= size)) {
                throw new IllegalArgumentException("Item outside its page");
            }
        }

        public boolean opens() {
            return closed.isEmpty();
        }
    }

    /**
     * One item in a place without a grid: its name and count, and below them where it is and when it was seen.
     * {@link ClientMenus.Model#tip} is asked with its index for the tooltip.
     *
     * @param slot the model's slot a press on it clicks
     * @param icon as for {@link Item}; empty for a line of words
     * @param count as it is shown, such as {@code ×640}; empty for one
     * @param tone of the age
     * @param press what a press does, such as {@code Open Sacks}; empty when it does nothing
     */
    @Experimental
    public record Row(int slot, String icon, String name, String count, String where, String age, Tone tone, String press) {
        public Row {
            Objects.requireNonNull(icon, "icon");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(count, "count");
            Objects.requireNonNull(where, "where");
            Objects.requireNonNull(age, "age");
            Objects.requireNonNull(tone, "tone");
            Objects.requireNonNull(press, "press");
        }

        public boolean opens() {
            return !press.isEmpty();
        }
    }

    /**
     * @param place which of the page's slots it lies in, from 0
     * @param icon SkyBlock or Minecraft item id for the picture; another one after a bar
     *     ({@code NEW_SWORD|minecraft:iron_sword}) stands in while the first is not known
     */
    @Experimental
    public record Item(int place, String icon, int count) {
        public Item {
            Objects.requireNonNull(icon, "icon");
        }
    }

    /** @param slot the model's slot a press on it clicks */
    @Experimental
    public record Action(int slot, String label) {
        public Action {
            Objects.requireNonNull(label, "label");
        }
    }
}
