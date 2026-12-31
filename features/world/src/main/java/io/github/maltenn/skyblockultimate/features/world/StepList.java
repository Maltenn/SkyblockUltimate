package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A searchable screen of lines to press, for what is done step by step: guides, chapters and quests. */
abstract class StepList implements ClientMenus.Model {
    protected static final int BACK = 53;
    private static final int PAGE = 100, LINE = 1000;

    private final Map<Integer, Runnable> presses = new HashMap<>();
    private final Map<Integer, List<ItemTip>> tips = new HashMap<>();
    protected String words = "";
    private ItemPages pages;
    private long version;

    @Override public int rows() { return 6; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.of(); }
    @Override public Optional<String> searchText() { return Optional.of(words); }
    @Override public Optional<ItemPages> pages() { return Optional.of(pages); }

    @Override
    public void search(String text) {
        words = text.strip();
        render();
    }

    @Override
    public Optional<ItemTip> tip(int page, int place) {
        var known = tips.getOrDefault(page, List.of());
        return place >= 0 && place < known.size() ? Optional.of(known.get(place)) : Optional.empty();
    }

    @Override
    public void click(int slot, int button) {
        var press = button == 0 ? presses.get(slot) : null;
        if (press != null) press.run();
    }

    /** Draws the lists anew, after a change of what they show. */
    final void render() {
        version++;
        presses.clear();
        tips.clear();
        pages = build(new ArrayList<>());
    }

    /** Fills the lists through {@link Rows}. */
    abstract ItemPages build(List<ItemPages.Page> lists);

    protected final void press(int slot, Runnable run) { presses.put(slot, run); }

    /** One list on its way. */
    protected final class Rows {
        private final List<ItemPages.Row> rows = new ArrayList<>();
        private final List<ItemTip> about = new ArrayList<>();

        int size() { return rows.size(); }

        void add(String name, String count, String where, String press, ItemTip tip, Runnable run) {
            add("", name, count, where, press, tip, run);
        }

        /** @param press what a press does; empty for a line that only says something */
        void add(String icon, String name, String count, String where, String press, ItemTip tip, Runnable run) {
            int slot = LINE + presses.size();
            presses.put(slot, run);
            rows.add(new ItemPages.Row(slot, icon, name, count, where, "", Tone.NEUTRAL, press));
            about.add(tip);
        }

        void into(List<ItemPages.Page> lists, String title, String note) {
            int slot = PAGE + lists.size();
            tips.put(slot, about);
            lists.add(ItemPages.Page.list(slot, title, note, Tone.NEUTRAL, rows, note, ""));
        }
    }
}
