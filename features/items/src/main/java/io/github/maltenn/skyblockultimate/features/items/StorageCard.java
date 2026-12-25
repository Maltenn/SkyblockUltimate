package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Function;

final class StorageCard {
    private static final int CELL = 16;
    private static final int GAP = 2;
    private static final long HOUR = 3_600_000L;

    private StorageCard() {}

    static Element build(PageId id, String icon, Optional<StoragePage> cached, long now, long staleHours,
                         boolean showValue, Function<String, OptionalDouble> prices) {
        return build(id, icon, cached, now, staleHours, showValue, prices, false);
    }

    static Element build(PageId id, String icon, Optional<StoragePage> cached, long now, long staleHours,
                         boolean showValue, Function<String, OptionalDouble> prices, boolean npc) {
        if (cached.isEmpty()) {
            return Ui.card(Ui.header(icon, id.label(), Element.EMPTY), List.of(Ui.hint("Not seen yet: open it once")));
        }
        StoragePage page = cached.get();
        long elapsed = Math.max(0, now - page.seenMillis());
        Tone tone = elapsed > staleHours * HOUR ? Tone.WARNING : Tone.NEUTRAL;
        Element header = Ui.header(icon, id.label(), Ui.chip(elapsed < 60_000 ? "Just now" : age(elapsed) + " ago", tone));
        List<Element> body = new ArrayList<>();
        body.add(grid(page));
        body.add(page.counted() ? Ui.row("Free", page.free() + "/" + page.size())
                : Ui.row("Items", Integer.toString(page.used())));
        if (showValue) {
            var value = page.value(prices);
            if (value.coins() != 0) body.add(Ui.row(npc ? "NPC value" : "Without upgrades",
                    Format.coins(value.coins()) + (value.partial() ? "+" : "")));
        }
        return Ui.card(header, body);
    }

    static String age(long elapsed) {
        if (elapsed >= 24 * HOUR) return elapsed / (24 * HOUR) + "d";
        if (elapsed >= HOUR) return elapsed / HOUR + "h";
        if (elapsed >= 60_000) return elapsed / 60_000 + "m";
        return "now";
    }

    static Element.Flow grid(StoragePage page) {
        Element[] cells = new Element[page.size()];
        Arrays.fill(cells, new Element.Spacer(CELL, CELL));
        for (Slot slot : page.slots()) {
            Element icon = new Element.ItemIcon(slot.icon(), CELL);
            List<Element> layers = slot.count() > 1
                    ? List.of(icon, Element.text(Format.shortNumber(slot.count())).withScale(0.75f))
                    : List.of(icon);
            cells[slot.index()] = new Element.Stack(layers, Anchor.BOTTOM_RIGHT);
        }
        List<Element> rows = new ArrayList<>();
        for (int start = 0; start < cells.length; start += 9) {
            rows.add(Element.row(GAP, Arrays.copyOfRange(cells, start, start + 9)));
        }
        return Element.column(GAP, rows);
    }
}
