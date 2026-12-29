package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;

record PunchCard(long count, long max, long seconds, boolean known, List<String> left, long repeats) {
    static final ValueKey<PunchCard> CARD = ValueKey.of("world.punch_card", PunchCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.rift_crafting").hiddenByDefault().name("Punchcard")
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE).rows(2)
                .happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, new PunchCard(7, 20, 175, true, List.of("Alex", "Steve"), 1)).build();
    }

    private Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (seconds > 0) rows.add(Ui.row("Rift Time", "+" + RiftClock.format(seconds)));
        if (!left.isEmpty()) rows.add(Ui.row("Left to punch", Integer.toString(left.size())));
        // The header takes one of the two compact slots. Keep both visit stats together.
        if (rows.size() > 1) {
            var stats = Element.column(Ui.ROW_GAP, List.copyOf(rows));
            rows.clear();
            rows.add(stats);
        }
        if (expanded) {
            var details = new ArrayList<Element>();
            if (known && left.isEmpty()) details.add(Ui.hint("Everyone here punched"));
            for (int i = 0; i < Math.min(10, left.size()); i++) details.add(Ui.hint(left.get(i)));
            if (left.size() > 10) details.add(Ui.hint("… and " + (left.size() - 10) + " more"));
            if (repeats > 0) details.add(Ui.row("Punched again", Long.toString(repeats)));
            if (!details.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, details));
        }
        return Ui.card(Ui.header("Punchcard", Ui.chip(count + "/" + max, Tone.ACCENT)), rows);
    }
}
