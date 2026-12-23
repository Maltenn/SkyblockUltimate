package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record CritterCard(long count, List<Row> rows, String hint) {
    static final ValueKey<CritterCard> KEY = ValueKey.of("foraging.critter_card", CritterCard.class);
    private static final String ARROWS = "↑↗→↘↓↙←↖";
    record Row(String name, String text) {}

    static HudWidget widget() {
        return HudWidget.builder("foraging.critters").hiddenByDefault().name("Critters").show(Show.WHEN_ACTIVE)
                .activity(KEY).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.shards"), 4)).content(CritterCard::render)
                .preview(KEY, new CritterCard(3, List.of(new Row("Hideonleaf", "14 m ↗"),
                        new Row("Birries", "18 m ←")), "Caught 3 · 2 Hideonleaf"))
                .preview(Invisibugs.DISTANCE, 9.0).build();
    }

    static String direction(Vec3 feet, Vec3 target, Optional<Look> look) {
        String distance = Math.round(feet.distanceTo(target)) + " m";
        if (look.isEmpty()) return distance;
        double yaw = Math.toDegrees(Math.atan2(feet.x() - target.x(), target.z() - feet.z()));
        int index = Math.floorMod(Math.round((yaw - look.get().yaw()) / 45), 8);
        return distance + " " + ARROWS.charAt(index);
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        for (var row : card.rows) {
            lines.add(Ui.row(row.name, row.text, lines.isEmpty() ? Tone.ACCENT : Tone.NEUTRAL));
        }
        reader.get(Invisibugs.DISTANCE).ifPresent(d -> lines.add(Ui.row("Invisibug", Math.round(d) + " m")));
        if (!card.hint.isEmpty()) lines.add(Ui.hint(card.hint));
        var header = card.count > 0 ? Ui.header("Critters", Ui.value(card.count + " near")) : Ui.header("Critters");
        return Ui.card(header, lines);
    }
}
