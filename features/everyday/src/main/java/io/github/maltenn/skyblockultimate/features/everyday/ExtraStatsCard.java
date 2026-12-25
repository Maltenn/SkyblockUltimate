package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class ExtraStatsCard {
    record View(OptionalLong speed, long cap, String speedSource, OptionalInt air, int maxAir, boolean underwater,
                OptionalLong vitality, long maxVitality, long absorption, long maxHealth, boolean measured) {
        boolean active() {
            return speed.isPresent() || (air.isPresent() && (underwater || air.getAsInt() < maxAir))
                    || vitality.isPresent() || absorption > 0;
        }
    }

    static final ValueKey<View> CARD = ValueKey.of("extra_stats.card", View.class);
    static final View PREVIEW = new View(OptionalLong.of(327), 400, "Client", OptionalInt.of(190), 300,
            true, OptionalLong.of(85), 100, 300, 1305, true);

    private ExtraStatsCard() {}

    static Element content(ValueReader values) {
        var view = values.get(CARD).filter(View::active);
        if (view.isEmpty()) return Element.EMPTY;
        View v = view.get();
        List<Element> rows = new ArrayList<>();
        v.speed.ifPresent(speed -> row(rows, "Speed", speed + "/" + v.cap, speed, v.cap,
                speed >= v.cap ? Tone.SUCCESS : Tone.NEUTRAL));
        if (v.air.isPresent() && (v.underwater || v.air.getAsInt() < v.maxAir)) {
            int air = v.air.getAsInt();
            Tone tone = air * 2L > v.maxAir ? Tone.NEUTRAL : air * 5L < v.maxAir ? Tone.DANGER : Tone.WARNING;
            String time = v.measured && v.underwater
                    ? values.get(SkyblockValues.AIR_SECONDS).map(s -> s + "s").orElseGet(() -> seconds(StatMath.airTenths(air)))
                    : seconds(StatMath.airTenths(air));
            row(rows, "Air", time + " left", air, v.maxAir, tone);
        }
        v.vitality.ifPresent(value -> row(rows, "Vitality", value + "/" + v.maxVitality, value, v.maxVitality,
                value < v.maxVitality * .5 ? Tone.DANGER : value < v.maxVitality ? Tone.WARNING : Tone.NEUTRAL));
        if (v.absorption > 0) {
            row(rows, "Absorption", "+" + v.absorption + " HP", v.absorption, v.maxHealth, Tone.NEUTRAL);
        }
        return Ui.card(Element.EMPTY, rows); // the rows name themselves
    }

    static String seconds(long tenths) {
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "s";
    }

    private static void row(List<Element> rows, String label, String value, long current, long max, Tone tone) {
        rows.add(Ui.row(label, value, tone));
        rows.add(Ui.meter(Math.min(1f, (float) current / max), tone == Tone.NEUTRAL ? Tone.ACCENT : tone));
    }
}
