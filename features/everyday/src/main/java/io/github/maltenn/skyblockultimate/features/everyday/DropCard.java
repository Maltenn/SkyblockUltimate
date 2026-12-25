package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.*;

record DropCard(List<DropBook.Recent> rows, long seconds, long count, double value, boolean npc, Helmet helmet) {
    /** What the High Class Archfiend Helmet did this session: drops, and coins won less coins lost. */
    record Helmet(long doubled, long deleted, double net) {
        static final Helmet NONE = new Helmet(0, 0, 0);
    }

    DropCard(List<DropBook.Recent> rows, long seconds, long count, double value, boolean npc) {
        this(rows, seconds, count, value, npc, Helmet.NONE);
    }

    DropCard(List<DropBook.Recent> rows, long seconds, long count, double value) {
        this(rows, seconds, count, value, false);
    }

    static final ValueKey<DropCard> VIEW = ValueKey.of("everyday.drops.view", DropCard.class);

    Element content() {
        var lines = new ArrayList<Element>();
        for (var r : rows) {
            String coins = r.value().isPresent() ? Format.shortNumber(r.value().getAsDouble()) + " coins · " : "";
            String age = DropTemplate.time(seconds - r.time() / 1000);
            var row = Ui.row(r.item() + " ×" + r.count(), coins + age + " ago", Tone.NEUTRAL);
            lines.add(r.lootshare() ? Element.row(4, Ui.chip("Shared", Tone.SUCCESS), Element.flex(row)) : row);
        }
        boolean priced = !npc || value != 0;
        String worth = !priced ? "No price" : Format.shortNumber(value) + (npc ? " NPC coins" : " coins");
        if (helmet.doubled + helmet.deleted > 0) {
            String coins = helmet.net == 0 ? "" : (helmet.net > 0 ? " · +" : " · −") + Format.shortNumber(Math.abs(helmet.net));
            lines.add(Ui.row("Helmet", helmet.doubled + " doubled, " + helmet.deleted + " deleted" + coins,
                    helmet.net < 0 ? Tone.WARNING : Tone.NEUTRAL));
        }
        return Ui.card(Ui.header(count + (count == 1 ? " rare drop" : " rare drops"), Ui.value(worth, priced ? Tone.SUCCESS : Tone.NEUTRAL)), lines);
    }

    static HudWidget widget() {
        var example = new DropBook.Recent("Foul Flesh", 2, OptionalDouble.of(50000), 0, true);
        return HudWidget.builder("everyday.drops").name("Rare drops").settings("everyday.chat_alerts").hiddenByDefault().rows(2)
                .activity(VIEW).happening(v -> v.get(VIEW).isPresent())
                .content(v -> v.get(VIEW).map(DropCard::content).orElse(Element.EMPTY))
                .preview(VIEW, new DropCard(List.of(example), 12, 1, 50000, false)).build();
    }
}
