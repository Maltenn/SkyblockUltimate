package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Many remembered pages at once: item grids in one scrolling screen, which a {@link ClientMenus.Model}
 * shows in place of its chest. Pressing a page is a left click on its {@code slot}.
 *
 * @param summary one short line for all pages together
 * @param empty what to say when there is no page at all
 * @param other a button beside the search box, for example to another view
 */
@Experimental
public record ItemPages(String summary, String empty, List<Page> pages, Optional<Action> other) {
    public ItemPages {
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
     */
    @Experimental
    public record Page(int slot, String title, String note, Tone tone, int size, List<Item> items,
                       Optional<Set<Integer>> found, String closed) {
        public Page {
            Objects.requireNonNull(title, "title");
            Objects.requireNonNull(note, "note");
            Objects.requireNonNull(tone, "tone");
            Objects.requireNonNull(closed, "closed");
            items = List.copyOf(items);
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
