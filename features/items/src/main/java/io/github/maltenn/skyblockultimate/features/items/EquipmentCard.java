package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.List;

final class EquipmentCard {
    private EquipmentCard() {}

    static Element build(WornBook book, String context, long now, long staleHours) {
        String title = context.equals("main") ? "Equipment"
                : "Equipment · " + Character.toUpperCase(context.charAt(0)) + context.substring(1).replace('_', ' ');
        long oldest = Long.MAX_VALUE;
        var rows = new ArrayList<Element>();
        for (var kind : WornKind.values()) {
            var slot = book.slot(context, kind);
            if (slot.state() != WornSlot.State.UNKNOWN) oldest = Math.min(oldest, slot.seenMillis());
            String label = kind.label(slot.typeWord());
            rows.add(switch (slot.state()) {
                case UNKNOWN -> Ui.row(label, "?", Tone.NEUTRAL);
                case EMPTY -> Ui.row(label, "Empty", Tone.NEUTRAL);
                case WORN -> Ui.itemRow(slot.skyblockId().orElseThrow(), label, slot.name());
            });
        }
        if (oldest == Long.MAX_VALUE) return Ui.card(Ui.header(title), List.of(Ui.hint("Open Stats & Equipment once")));
        long age = now - oldest;
        Tone tone = age > staleHours * 3_600_000 ? Tone.WARNING : Tone.NEUTRAL;
        long minutes = age / 60_000;
        String text = minutes < 1 ? "now" : minutes < 60 ? minutes + "m"
                : minutes < 1440 ? minutes / 60 + "h" : minutes / 1440 + "d";
        return Ui.card(Ui.header(null, title, Ui.chip(text, tone)), rows);
    }
}
