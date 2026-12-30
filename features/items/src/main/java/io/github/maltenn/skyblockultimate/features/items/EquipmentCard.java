package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Map;
import java.util.function.ToDoubleFunction;

final class EquipmentCard {
    private EquipmentCard() {}

    /** @param parts filled with each slot's row, to answer for it under the pointer */
    static Element build(WornBook book, String context, long now, long staleHours, Map<Element, WornSlot> parts,
                         ToDoubleFunction<WornSlot> coins) {
        String title = context.equals("main") ? "Equipment"
                : "Equipment · " + Character.toUpperCase(context.charAt(0)) + context.substring(1).replace('_', ' ');
        long oldest = Long.MAX_VALUE;
        var rows = new ArrayList<Element>();
        double total = 0;
        int unpriced = 0;
        for (var kind : WornKind.values()) {
            var slot = book.slot(context, kind);
            if (slot.state() != WornSlot.State.UNKNOWN) oldest = Math.min(oldest, slot.seenMillis());
            String label = kind.label(slot.typeWord());
            Element row = switch (slot.state()) {
                case UNKNOWN -> Ui.row(label, "Not read", Tone.NEUTRAL);
                case EMPTY -> Ui.row(label, "Empty", Tone.NEUTRAL);
                case WORN -> Ui.itemRow(slot.skyblockId().orElseThrow(), label, slot.name());
            };
            if (slot.state() == WornSlot.State.WORN) {
                double value = coins.applyAsDouble(slot);
                total += value;
                if (value == 0) unpriced++;
            }
            rows.add(row);
            parts.put(row, slot);
        }
        if (oldest == Long.MAX_VALUE) return Element.EMPTY;
        if (total > 0) rows.add(Ui.row("Value", Format.coins(total) + (unpriced > 0 ? "+" : "")));
        long age = now - oldest;
        Tone tone = age > staleHours * 3_600_000 ? Tone.WARNING : Tone.NEUTRAL;
        return Ui.card(Ui.header(null, title, Ui.chip(age(age), tone)), rows);
    }

    static String age(long millis) {
        long minutes = millis / 60_000;
        return minutes < 1 ? "now" : minutes < 60 ? minutes + "m ago"
                : minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
    }
}
