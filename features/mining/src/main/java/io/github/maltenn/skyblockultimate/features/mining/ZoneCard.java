package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.ZoneMap.Border;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record ZoneCard(HollowsZone here, List<Row> rows, int sides, boolean near) {
    record Row(String name, String detail, Tone tone) {}
    static final ZoneCard PREVIEW = new ZoneCard(HollowsZone.JUNGLE,
            List.of(new Row(HollowsZone.GOBLIN.label, "9 m ↗", Tone.ACCENT)), 4, true);

    static ZoneCard make(HollowsZone here, List<Border> borders, Vec3 feet, Optional<Look> look,
                         Set<String> wanted, int sides, boolean near) {
        List<Row> rows = new ArrayList<>();
        for (Border b : borders) {
            String name = b.zone().label;
            Tone tone = wanted.contains(name) ? Tone.ACCENT
                    : b.zone() == HollowsZone.MAGMA ? Tone.WARNING : Tone.NEUTRAL;
            String arrow = look.map(l -> " " + arrow(b, feet, l)).orElse("");
            rows.add(new Row(name, (b.rect().estimate() ? "about " : "") + (long) b.distance() + " m" + arrow, tone));
        }
        return new ZoneCard(here, List.copyOf(rows), sides, near);
    }

    private static String arrow(Border b, Vec3 feet, Look look) {
        if (b.horizontal()) return b.side().equals("down") ? "↓" : "↑";
        double yaw = Math.toDegrees(Math.atan2(feet.x() - b.point().x(), b.point().z() - feet.z()));
        return octant(yaw - look.yaw());
    }

    static String octant(double clockwise) {
        return String.valueOf("↑↗→↘↓↙←↖".charAt(Math.floorMod(Math.round(clockwise / 45), 8)));
    }

    Element render(boolean expanded) {
        if (!expanded && !near) return Element.EMPTY;
        List<Element> lines = new ArrayList<>();
        boolean marked = false;
        for (Row row : rows) {
            boolean key = !marked && row.tone == Tone.ACCENT; // the nearest one asked for
            marked |= key;
            lines.add(key ? Ui.keyRow(row.name, row.detail) : Ui.row(row.name, row.detail, row.tone));
            if (!expanded) break;
        }
        if (expanded) {
            lines.add(Ui.row("Here", here.label, Tone.NEUTRAL));
            if (sides < 4) lines.add(Ui.row("Nucleus sides", sides + " of 4"));
        }
        return Ui.card(Element.EMPTY, lines);
    }
}
