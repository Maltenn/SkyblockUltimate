package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmLane.*;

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

final class FarmLaneCard {
    private static final int COLOR = 0xFF8FE6FF;

    private FarmLaneCard() {}

    static HudWidget widget() {
        return HudWidget.builder(ID).hiddenByDefault().name("Lane").settings(ID)
                .placement(Placement.below(Id.of("garden.bps"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(ICON).isPresent()).activity(BLOCKS, HEADING, PASSES, ICON)
                .content(FarmLaneCard::content).preview(ICON, "wheat").preview(HEADING, "west")
                .preview(BLOCKS, 12L).preview(SECONDS, 2.8).preview(PASSES, 6L).build();
    }

    static Element content(ValueReader v) {
        String icon = v.get(ICON).orElse("");
        String heading = v.get(HEADING).orElse("");
        if (icon.isEmpty() || heading.isEmpty() || v.get(BLOCKS).isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Heading", Character.toUpperCase(heading.charAt(0)) + heading.substring(1)));
        v.get(SECONDS).ifPresent(s -> rows.add(Ui.row("Time left", s + " s")));
        rows.add(Ui.row("Lanes", v.get(PASSES).orElse(0L) + " this run"));
        return Ui.card(Ui.header(icon, "Lane", Ui.value(v.get(BLOCKS).orElseThrow() + " blocks", Tone.INFO)), rows);
    }

    record Marker(int x, int y, int z, boolean through) {
        static Marker at(FarmLaneWalk.View view, Vec3 feet, boolean through) {
            boolean xAxis = view.axis() == FarmLaneBook.Axis.X;
            return new Marker((int) Math.floor(xAxis ? view.target() : feet.x()), (int) Math.floor(feet.y()),
                    (int) Math.floor(xAxis ? feet.z() : view.target()), through);
        }

        List<Shape> shapes() {
            Box box = Box.block(x, y, z);
            return List.of(new Shape.Outline(box, COLOR, false, through),
                    new Shape.Label(box.center().add(0, 1, 0), "lane end", COLOR, through, true));
        }
    }
}
