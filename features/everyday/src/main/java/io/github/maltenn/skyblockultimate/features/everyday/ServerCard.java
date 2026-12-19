package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.InstantSource;
import java.util.*;

record ServerCard(String id, String state, long here, long settled, List<Row> rows) {
    static final ValueKey<ServerCard> VIEW = ValueKey.of("everyday.server_history.view", ServerCard.class);
    record Row(String name, String ago, String stay) {}

    static String age(long seconds) {
        if (seconds < 60) return seconds + "s";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + "m";
        return minutes / 60 + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "m");
    }

    Element content(boolean expanded) {
        Element badge = switch (state) {
            case "back" -> Ui.chip("Back", Tone.ACCENT);
            case "restarted" -> Ui.chip("Restarted", Tone.WARNING);
            default -> id.isEmpty() ? Element.EMPTY : Ui.value(id, Tone.ACCENT);
        };
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Time here", here + "m"));
        for (Row row : rows) {
            lines.add(Ui.row(row.name, row.ago + " ago" + (expanded ? " · stayed " + row.stay : "")));
        }
        return Ui.card(Ui.header("Servers", badge), lines);
    }

    static HudWidget widget(InstantSource clock) {
        return HudWidget.builder("everyday.server_history").name("Recent servers")
                .placement(Placement.below(Id.of("everyday.connection"), 4))
                .hiddenByDefault().rows(2).show(Show.WHEN_ACTIVE).activity(ServerHistory.STATE)
                .happening(v -> v.get(VIEW).filter(c -> clock.millis() - c.settled < 10000).isPresent())
                .content(v -> v.get(VIEW).map(c -> c.content(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(VIEW, new ServerCard("m7A", "new", 12, 0,
                        List.of(new Row("Crystal Hollows m12A", "14m", "6m")))).build();
    }
}
