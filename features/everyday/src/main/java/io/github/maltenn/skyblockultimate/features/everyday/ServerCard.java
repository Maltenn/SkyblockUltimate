package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.time.InstantSource;
import java.util.*;

record ServerCard(String id, String state, long here, long settled, List<Row> rows) {
    static final ValueKey<ServerCard> VIEW = ValueKey.of("everyday.server_history.view", ServerCard.class);
    record Row(String name, String ago, String stay) {}

    static String age(long seconds) {
        return SkyblockCalendar.countdown(seconds < 60 ? seconds : seconds / 60 * 60);
    }

    Element content(boolean expanded) {
        Element badge = switch (state) {
            case "back" -> Ui.chip("Back", Tone.ACCENT);
            case "restarted" -> Ui.chip("Restarted", Tone.WARNING);
            default -> id.isEmpty() ? Element.EMPTY : Ui.value(id);
        };
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Time here", here == 0 ? "0m" : SkyblockCalendar.countdown(here * 60)));
        if (expanded && rows.size() > 1) lines.add(Ui.columnNames("last there", "stayed"));
        for (Row row : rows) {
            Element ago = Ui.value(row.ago + " ago");
            lines.add(expanded ? Ui.columns(row.name, ago, Ui.value((rows.size() > 1 ? "" : "stayed ") + row.stay))
                    : Ui.columns(row.name, ago));
        }
        return Ui.card(Ui.header("Server", badge), lines);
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
