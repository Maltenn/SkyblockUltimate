package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;

/** @param round whether {@code nearest} is the next hive of a round, not the nearest one */
record HiveCard(long ready, long known, String nearest, boolean round, String look, long next, long all, String hint) {
    static final ValueKey<HiveCard> KEY = ValueKey.of("foraging.honeyhive_card", HiveCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.honeyhive").hiddenByDefault().name("Honeyhives").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.critters"), 4)).content(HiveCard::render)
                .preview(KEY, new HiveCard(3, 5, "18 m ↗", false, "", 0, 2460, "Looted 5 · Queen Bee 1 · Beekeeper +20%"))
                .build();
    }

    static String minutes(long seconds) { return SkyblockCalendar.countdown(Math.ceilDiv(seconds, 60) * 60L); }

    static Element render(ValueReader values) {
        var card = values.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (!card.nearest.isEmpty()) rows.add(Ui.row(card.round ? "Next hive" : "Nearest", card.nearest));
        if (!card.look.isEmpty()) rows.add(Ui.row("Look at", card.look));
        if (card.next > 0) rows.add(Ui.row("Next in", minutes(card.next)));
        if (card.all > 0) rows.add(Ui.row("All ready in", minutes(card.all)));
        if (!card.hint.isEmpty()) rows.add(Ui.hint(card.hint));
        return Ui.card(Ui.header("Honeyhives", Ui.value(card.ready + "/" + card.known + " ready",
                card.ready > 0 ? Tone.SUCCESS : Tone.NEUTRAL)), rows);
    }
}
