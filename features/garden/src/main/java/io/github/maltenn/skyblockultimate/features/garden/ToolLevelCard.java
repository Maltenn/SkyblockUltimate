package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.features.garden.ToolLevels.Needs;
import java.time.Duration;
import java.util.ArrayList;

/**
 * @param last no further level: the XP leads to a capsule
 * @param seconds to the next level or capsule, 0 while not measured
 * @param needs what a stuck tool waits for, else null
 * @param price coins for what it needs, 0 when not known
 */
record ToolLevelCard(int level, boolean last, long xp, long needed, long seconds, Needs needs, long price, long capsules) {
    static final ValueKey<ToolLevelCard> KEY = ValueKey.of("garden.tool_level_card", ToolLevelCard.class);
    static final String OVERCLOCKER = "Overclocker 3000";

    static HudWidget widget() {
        return HudWidget.builder("garden.tool_level").name("Tool level").hiddenByDefault()
                .placement(Placement.below(Id.of("garden.hud"), 4)).show(Show.WHEN_ACTIVE).activity(KEY)
                .content(v -> v.get(KEY).map(ToolLevelCard::render).orElse(Element.EMPTY))
                .preview(KEY, new ToolLevelCard(41, false, 1_240_000, 1_500_000, 754, null, 0, 0))
                .build();
    }

    /** Whole percent, rounded down: 100 only once the amount is there. */
    static long percent(long xp, long needed) {
        return Math.min(100, xp * 100 / needed);
    }

    Element render() {
        var rows = new ArrayList<Element>();
        if (needs != null) {
            rows.add(Ui.row("Needs", needs == Needs.OVERCLOCK ? OVERCLOCKER : "Tool upgrade", Tone.WARNING));
            if (price > 0) rows.add(Ui.row("Price", ShortNumber.of(price)));
        } else if (seconds > 0) {
            rows.add(Ui.row(last ? "Next capsule" : "Level " + (level + 1),
                    "in " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds))));
        }
        rows.add(Ui.row("XP", ShortNumber.of(xp) + "/" + ShortNumber.of(needed)));
        if (capsules > 0) rows.add(Ui.row("Capsules seen", ShortNumber.of(capsules)));
        rows.add(Ui.meter((float) xp / needed, needs == null ? Tone.ACCENT : Tone.WARNING));
        return Ui.card(Ui.header("Tool level", Ui.value(Integer.toString(level), Tone.ACCENT)), rows);
    }
}
