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

record BestiaryPanel(BestiaryPage page, BestiaryPlan plan, List<Family> ranked, Map<String, Double> rates,
                     OptionalInt milestone, boolean empty, boolean widgetSeen, long now, List<String> picked) {
    private static final int PLACES = 3;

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
            rows.add(Ui.row(name, mark(f) + value, Tone.NEUTRAL));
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
        if (plan != null) plan(rows);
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

    /** Where the next reward is closest: the places, or on a place's own page its mobs. */
    private void plan(List<Element> rows) {
        rows.add(Ui.header("Milestone " + plan.goal(), Ui.value(plan.reward())));
        rows.add(Ui.row("To go", plan.left()));
        var here = page.families().isEmpty() ? null : plan.at(page.families().getFirst().area());
        if (here != null) {
            for (var mob : here.mobs().subList(0, Math.min(PLACES, here.mobs().size()))) {
                rows.add(Ui.row(mob.name(), BestiaryPlan.amount(mob.tiers(), mob.kills())));
            }
        } else {
            for (var stop : plan.stops().subList(0, Math.min(PLACES, plan.stops().size()))) {
                rows.add(Ui.row(stop.place(), BestiaryPlan.amount(stop.tiers(), stop.kills())));
            }
        }
        if (plan.kills() < 0 && !empty) rows.add(Ui.hint("Open more areas to plan the rest"));
    }

    private String mark(Family f) {
        return !f.exact() || now - f.readAt() > 604_800_000L ? "~" : "";
    }
}
