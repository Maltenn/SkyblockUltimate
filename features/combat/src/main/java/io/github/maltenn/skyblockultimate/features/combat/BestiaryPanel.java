package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BestiaryCard.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

record BestiaryPanel(BestiaryPage page, List<Family> ranked, Map<String, Double> rates,
                     OptionalInt milestone, boolean empty, boolean widgetSeen, long now, List<String> picked) {
    Element render() {
        var rows = new ArrayList<Element>();
        Set<String> here = HashSet.newHashSet(page.families().size());
        for (var f : page.families()) here.add(f.key());
        if (!ranked.isEmpty()) rows.add(Ui.header("Next up"));
        for (var f : ranked) {
            String name = f.name() + (f.tier().orElse(0) > 0 ? " " + BestiaryNumber.roman(f.tier().getAsInt()) : "");
            var left = f.leftToNext();
            String value = f.locked() ? "Locked" : "Unknown";
            if (left.isPresent()) {
                value = number(left.getAsLong()) + " left";
                Double rate = rates.get(f.key());
                if (rate != null) value += " · " + mark(f) + eta(left.getAsLong(), rate);
            }
            rows.add(Ui.row(name, mark(f) + value, here.contains(f.key()) ? Tone.ACCENT : Tone.NEUTRAL));
        }
        if (page.kind() == BestiaryPage.Kind.FAMILIES && !here.isEmpty()) {
            int done = 0;
            int known = 0;
            long sum = 0;
            String mark = "";
            for (var f : page.families()) {
                if (f.complete()) done++;
                if (f.toNext() < 0) continue;
                known++;
                sum += f.toNext();
                if (!f.exact()) mark = "~";
            }
            rows.add(Ui.row("Here", done + "/" + here.size() + " complete"
                    + (known == 0 ? "" : " · " + mark + number(sum) + " left to the next tiers")));
        }
        // docs/game/skills-collections-progression.md, Bestiary. Health is disputed.
        rows.add(Ui.line("Next tier: +1 milestone, +1 SkyBlock XP"));
        milestone.ifPresent(n -> {
            int distance = 10 - n % 10;
            rows.add(Ui.line(distance + (distance == 1 ? " more tier" : " more tiers")
                    + " to milestone " + ((long) n + distance) + " (+10 XP)"));
        });
        if (!ranked.isEmpty()) {
            var first = ranked.getFirst();
            first.magicFind().ifPresent(v -> rows.add(Ui.row(first.name(), "Magic Find " + mark(first) + "+" + v)));
        }
        if (!picked.isEmpty()) {
            rows.add(Ui.row("Highlighted", picked.size() <= 2 ? String.join(", ", picked)
                    : picked.getFirst() + " +" + (picked.size() - 1), Tone.ACCENT));
        }
        if (page.progressHidden()) rows.add(Ui.hint("Show Overall Progress for kills to max"));
        else if (empty) rows.add(Ui.hint("Open an area to rank its mobs"));
        else if (!widgetSeen) rows.add(Ui.hint("Add Bestiary in /widget for live pace"));
        return Ui.card(Ui.header("Bestiary", milestone.isPresent()
                ? Ui.value("Milestone " + milestone.getAsInt()) : Element.EMPTY), rows);
    }

    private String mark(Family f) {
        return !f.exact() || now - f.readAt() > 604_800_000L ? "~" : "";
    }
}
