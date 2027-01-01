package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;

record BestiaryCard(Family family, OptionalDouble rate) {
    static final ValueKey<BestiaryCard> CARD = ValueKey.of("combat.bestiary_card", BestiaryCard.class);
    static final BestiaryCard PREVIEW = new BestiaryCard(new Family("ghost", "Ghost", "Dwarven Mines",
            OptionalInt.of(21), 29614, true, OptionalLong.of(40000), OptionalLong.of(100000),
            OptionalInt.empty(), OptionalLong.empty(), false, false, 0), OptionalDouble.of(820));

    static String number(long n) {
        return SlayerTracker.grouped(n);
    }

    static String eta(long left, double rate) {
        long minutes = (long) Math.ceil(left * 60d / rate);
        return SkyblockCalendar.countdown(minutes * 60);
    }

    Element render() {
        var rows = new ArrayList<Element>();
        int tier = family.tier().orElse(0);
        String mark = family.exact() ? "" : "~";
        if (family.complete()) {
            if (family.kills() >= 0) rows.add(Ui.row("Kills", mark + number(family.kills())));
            return Ui.card(Ui.header(family.name(), Ui.chip("Max", Tone.SUCCESS)), rows);
        }
        var left = family.leftToNext();
        left.ifPresent(n -> rows.add(Ui.row("To tier " + (tier + 1), mark + number(n) + " " + Plural.of(n, "kill"))));
        family.nextShare().ifPresent(v -> rows.add(Ui.meter((float) v)));
        rate.ifPresent(r -> {
            left.ifPresent(n -> rows.add(Ui.row("Tier " + (tier + 1) + " in", mark + eta(n, r))));
            rows.add(Ui.row("Kills/h", mark + number(Math.round(r))));
        });
        var max = family.leftToMax();
        rows.add(Ui.row("To max", max.isPresent() ? mark + number(max.getAsLong()) + " " + Plural.of(max.getAsLong(), "kill") : "open /bestiary once"));
        return Ui.card(Ui.header(family.name(), Ui.chip("Tier " + tier, Tone.NEUTRAL)), rows);
    }
}
