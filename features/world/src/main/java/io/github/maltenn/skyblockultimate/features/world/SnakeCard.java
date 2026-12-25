package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.List;

record SnakeCard(SnakeChain.State state, int left, boolean tail, long distance, int broken,
                 long elapsed, long remaining, int samples, List<String> others,
                 boolean enclosed) {
    static final ValueKey<SnakeCard> KEY = ValueKey.of("world.snake_card", SnakeCard.class);

    static HudWidget widget() {
        return HudWidget.builder("world.rift_snake").name("Living Metal Snake")
                .placement(Placement.below(Id.of("world.rift_time"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new SnakeCard(SnakeChain.State.CALM, 7, true, 4, 3, 1400, 2000, 5,
                        List.of("Moving · 12 blocks · 18 m"), false)).build();
    }

    private static String seconds(long ms) {
        long tenths = Math.round(ms / 100.0);
        return tenths / 10 + "." + tenths % 10 + "s";
    }

    Element render(boolean expanded) {
        boolean calm = state == SnakeChain.State.CALM;
        Element chip = left == 0 ? Element.EMPTY : enclosed ? Ui.chip("No air", Tone.DANGER)
                : Ui.chip(calm ? "Calm" : "Moving", calm ? Tone.SUCCESS : Tone.WARNING);
        var rows = new ArrayList<Element>();
        if (left > 0) rows.add(Ui.row("Blocks left", Integer.toString(left)));
        rows.add(Ui.row("Target", (tail ? "Tail" : "Head") + " · " + distance + " m", Tone.ACCENT));
        if (calm && samples >= 3) rows.add(Ui.row("Moves in", "~" + seconds(remaining)));
        if (broken > 0) rows.add(Ui.row("Broken", Integer.toString(broken)));
        if (expanded) {
            if (calm) rows.add(Ui.row("Calm for", seconds(elapsed)));
            for (String other : others) rows.add(Ui.hint(other));
            rows.add(Ui.row("Calms measured", Integer.toString(samples)));
        }
        return Ui.card(Ui.header("Snake", chip), rows);
    }
}
