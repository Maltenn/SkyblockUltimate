package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.time.Duration;
import java.util.ArrayList;
import java.util.OptionalLong;

final class XpCard {
    record Panel(OptionalLong level, OptionalLong progress, long session, String sources, long rate, String unlock) {}

    private XpCard() {}

    static Panel preview() {
        return new Panel(OptionalLong.of(6), OptionalLong.of(45), 24,
                "Collections +19 · Fairy Souls +5", 120, "Bazaar in 55 XP");
    }

    static Element content(ValueReader reader) {
        var panel = reader.get(SkyblockXp.PANEL);
        if (panel.isEmpty()) return Element.EMPTY;
        Panel p = panel.get();
        String title = p.level().isPresent() ? "SkyBlock Level " + p.level().getAsLong() : "SkyBlock XP";
        Element progress = Element.EMPTY;
        var rows = new ArrayList<Element>();
        if (p.progress().isPresent()) {
            long xp = p.progress().getAsLong();
            progress = Ui.value(xp + "/100 XP");
            rows.add(Ui.meter(xp / 100f, Tone.SUCCESS));
        }
        rows.add(Ui.row("Session XP", "+" + p.session() + (p.rate() > 0 ? " · " + p.rate() + "/h" : ""), Tone.SUCCESS));
        if (!p.sources().isEmpty()) rows.add(Ui.line(p.sources()));
        if (p.rate() > 0 && p.progress().isPresent()) {
            long seconds = Math.round((100 - p.progress().getAsLong()) * 3600.0 / p.rate());
            rows.add(Ui.row("Next level in", SkyblockCalendar.countdown(Duration.ofSeconds(seconds))));
        }
        if (!p.unlock().isEmpty()) rows.add(Ui.line(p.unlock()));
        return Ui.card(Ui.header(title, progress), rows);
    }
}
