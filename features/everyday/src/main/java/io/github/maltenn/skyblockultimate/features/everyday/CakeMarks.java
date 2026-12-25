package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

record CakeMarks(Map<Integer, SlotDecoration> marks, Set<Integer> missing, boolean hasCakes) {
    static boolean auction(Menu menu) {
        return menu.type().equals("auctions_browser") || menu.type().equals("auction_view");
    }

    static CakeMarks build(Menu menu, CakeYears owned, boolean highlightMissing, boolean highlightOwned) {
        var marks = new HashMap<Integer, SlotDecoration>();
        var missing = new TreeSet<Integer>();
        boolean found = false;
        for (var item : menu.items()) {
            int year = CakeRead.year(item);
            if (year <= 0) continue;
            found = true;
            if (owned.size() == 0) continue;
            boolean have = owned.years().contains(year);
            if (!have) missing.add(year);
            if (have ? highlightOwned : highlightMissing) {
                var mark = new SlotDecoration(Optional.of(Integer.toString(year)), 0xFFFFFF,
                        OptionalInt.of(have ? 0x60F7768E : 0x403adf86));
                marks.put(item.slot(), have ? mark.withCorner("✔", 0xFFFFFF) : mark);
            }
        }
        return new CakeMarks(Map.copyOf(marks), Set.copyOf(missing), found);
    }

    Element panel(boolean detail, boolean stale) {
        if (!hasCakes || (missing.isEmpty() && !stale)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (!missing.isEmpty()) {
            if (detail) rows.add(Ui.row("Year " + missing.iterator().next(), "Missing", Tone.SUCCESS));
            else rows.add(Ui.row("Missing here", Integer.toString(missing.size()), Tone.SUCCESS));
        }
        if (stale) rows.add(Ui.row("Open your Cake Bag to update", "", Tone.WARNING));
        return Ui.card(Ui.header("New Year Cakes"), rows);
    }

    static Element bagPanel(CakeBook book, int newest) {
        var missing = book.missing(newest);
        int elsewhere = book.owned().size() - book.bag().size();
        if (missing.size() == 0 && elsewhere == 0) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Owned", book.owned().size() + " of " + newest, Tone.ACCENT));
        if (missing.size() > 0) rows.add(Ui.row("Missing", missing.ranges(4), Tone.WARNING));
        if (elsewhere > 0) rows.add(Ui.row("Not in the bag", Integer.toString(elsewhere), Tone.INFO));
        return Ui.card(Ui.header("New Year Cakes"), rows);
    }
}
