package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

record VeinCard(List<Row> rows, int known) {
    /** @param tone accent for a gem the player asked for */
    record Row(String name, String detail, Tone tone) {}
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    static final VeinCard PREVIEW = new VeinCard(List.of(new Row("Onyx", "34 m ↗", Tone.ACCENT),
            new Row("Peridot", "58 m ←", Tone.NEUTRAL)), 12);

    static VeinCard make(List<GemVein> ranked, Set<Gem.Type> wanted, List<Gem.Type> missing,
                         Map<Vec3, Long> ages, Vec3 feet, Optional<Look> look, int known) {
        List<Row> rows = new ArrayList<>();
        for (GemVein v : VeinPicks.perGem(ranked)) {
            if (wanted.contains(v.gem())) rows.add(row(v, Tone.ACCENT, ages, feet, look));
        }
        for (Gem.Type gem : missing) rows.add(new Row(gem.label(), "not seen yet", Tone.NEUTRAL));
        // Bundled places only for a gem somebody asked for: the rest is what the player has seen.
        for (GemVein v : VeinPicks.perGem(ranked.stream().filter(v -> !v.place()).toList())) {
            if (rows.size() >= 6) break;
            if (!wanted.contains(v.gem())) rows.add(row(v, Tone.NEUTRAL, ages, feet, look));
        }
        return new VeinCard(List.copyOf(rows), known);
    }

    private static Row row(GemVein v, Tone tone, Map<Vec3, Long> ages, Vec3 feet, Optional<Look> look) {
        String detail = Math.round(v.distance(feet)) + " m" + look.map(l -> arrow(feet, v.anchor(), l)).orElse("");
        Long age = ages.get(v.anchor());
        if (age == null && v.place()) detail += " · not seen yet";
        if (age != null) detail += " · mined " + SkyblockCalendar.rough(age) + " ago";
        return new Row(v.gem().label(), detail, tone);
    }

    private static String arrow(Vec3 feet, Vec3 anchor, Look look) {
        double yaw = Math.toDegrees(Math.atan2(feet.x() - anchor.x(), anchor.z() - feet.z()));
        return " " + ARROWS[Math.floorMod(Math.round((yaw - look.yaw()) / 45), 8)];
    }

    Element render() {
        List<Element> lines = new ArrayList<>();
        for (Row row : rows) {
            // The gems somebody asked for stand first: the nearest of them is the one to walk to.
            lines.add(lines.isEmpty() && row.tone() == Tone.ACCENT ? Ui.keyRow(row.name(), row.detail())
                    : Ui.row(row.name(), row.detail()));
        }
        lines.add(Ui.hint(known == VeinBook.LIMIT ? "List full: " + known + " veins" : known + (known == 1 ? " vein seen" : " veins seen")));
        return Ui.card(Element.EMPTY, lines);
    }
}
