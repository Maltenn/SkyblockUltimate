package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmStart.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class FarmStartCard {
    private static final int START_COLOR = 0xFF70E6CB;
    private static final int STOP_COLOR = 0xFF89BEFF;
    private static final Map<String, String> ICONS = FarmingRate.TOOLS.values().stream()
            .collect(Collectors.toUnmodifiableMap(FarmingRate.Crop::name, FarmingRate.Crop::icon));

    private FarmStartCard() {}

    static List<Shape> shapes(String crop, List<Vec3> starts, Vec3 stop, boolean walls, boolean beam) {
        var result = new ArrayList<Shape>();
        if (stop != null) {
            if (beam) result.add(new Shape.Beam(stop.add(.5, 0, .5), STOP_COLOR));
            mark(result, stop, crop + " · last stop", STOP_COLOR, true, walls);
        }
        for (Vec3 start : starts) mark(result, start, crop + " · start", START_COLOR, false, walls);
        return result;
    }

    private static void mark(List<Shape> shapes, Vec3 p, String label, int color, boolean filled, boolean walls) {
        shapes.add(new Shape.Outline(Box.block((int) p.x(), (int) p.y(), (int) p.z()), color, filled, walls));
        shapes.add(new Shape.Label(p.add(.5, filled ? 2 : 1.4, .5), label, color, walls, true));
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.farm_start").hiddenByDefault().name("Farm start").settings("garden.farm_start")
                .placement(Placement.below(Id.of("garden.farm_guide"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(CARD).isPresent()).activity(CARD, DISTANCE, STOP_DISTANCE)
                .content(FarmStartCard::content)
                .preview(CARD, "away").preview(CROP, "Wheat").preview(PLOT, "Plot 4").preview(DISTANCE, 5L)
                .preview(STOP_PLOT, "Plot 4").preview(STOP_DISTANCE, 37L).preview(STOP_AGE, 720L)
                .preview(LOOK, "90.0° · 3.0°").preview(STOP_BLOCKS, 812L).build();
    }

    static Element content(ValueReader v) {
        if (v.get(CARD).isEmpty()) return Element.EMPTY;
        String crop = v.get(CROP).orElse("");
        var rows = new ArrayList<Element>();
        String trailing = v.get(CARD).orElse("").equals("at_start") ? "At start"
                : v.get(STOP_DISTANCE).map(d -> d + " m away").orElse("");
        v.get(STOP_PLOT).ifPresent(plot -> {
            long age = v.get(STOP_AGE).orElse(0L);
            String elapsed = age >= 86400 ? age / 86400 + "d" : age >= 3600 ? age / 3600 + "h"
                    : age >= 60 ? age / 60 + "m" : age + "s";
            rows.add(Ui.row("Last stop", plot + (trailing.equals("At start") ? " · " + v.get(STOP_DISTANCE).orElse(0L) + " m" : "")
                    + " · " + elapsed + " ago"));
        });
        v.get(PLOT).ifPresent(plot -> rows.add(Ui.row("Start", plot + " · " + v.get(DISTANCE).orElse(0L) + " m")));
        v.get(LOOK).ifPresent(look -> rows.add(Ui.row("Start look", look)));
        v.get(STOP_BLOCKS).ifPresent(blocks -> rows.add(Ui.row("Last run", blocks + " blocks")));
        return Ui.card(Ui.header(ICONS.getOrDefault(crop, "blue_orchid"), crop, Ui.value(trailing, Tone.INFO)), rows);
    }
}
