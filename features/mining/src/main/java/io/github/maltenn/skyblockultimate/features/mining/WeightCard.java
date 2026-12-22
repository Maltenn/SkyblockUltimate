package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

record WeightCard(String score, WeightHistory.Gains gains, List<String> details) {
    static final ValueKey<WeightCard> KEY = ValueKey.of("mining.weight_card", WeightCard.class);

    static HudWidget widget() {
        return HudWidget.builder("mining.weight").name("Mining weight").settings("mining.weight")
                .placement(Placement.below(Id.of("mining.hud"), 4))
                .activity(KEY).happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(card -> card.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new WeightCard("≈111.30", new WeightHistory.Gains(42, 110, 1.2), List.of())).build();
    }

    static String format(long hundredths) {
        return String.format(Locale.ROOT, "%.2f", hundredths / 100.0);
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (gains.session() > 0) rows.add(Ui.hint("+" + format(gains.session()) + " session"));
        if (gains.today() > 0 && gains.today() != gains.session()) rows.add(Ui.hint("+" + format(gains.today()) + " today"));
        if (gains.hourly() > 0) rows.add(Ui.hint(Ui.perHour(gains.hourly(),
                "Weight " + String.format(Locale.ROOT, "%.2f", gains.hourly())).replace(" · ", "")));
        if (expanded) details.forEach(line -> rows.add(Ui.hint(line)));
        return Ui.card(Ui.header("Mining weight", Ui.value(score, Tone.ACCENT)), rows);
    }

    static WeightCard build(WeightMath score, WeightHistory.Gains gains, WeightInputs inputs, WeightCosts costs,
                            boolean profile, boolean misc, long now, String tier, List<String> days, String error) {
        var details = new ArrayList<String>();
        if (!error.isEmpty()) details.add(error);
        var instructions = new LinkedHashSet<String>();
        var readings = new ArrayList<String>();
        for (var row : costs.rows()) {
            if (!misc && row.group().equals("misc")) continue;
            var r = inputs.get(WeightMath.key(row, profile));
            if (!r.present()) {
                if (row.group().equals("powder")) {
                    if (!inputs.get("spent_" + row.id()).present()) instructions.add("Open your HotM menu (every page)");
                    if (!inputs.get("held_" + row.id()).present()) instructions.add("Show Powders in the tab list");
                } else if (row.group().equals("collection") && r.seenAt() > 0) {
                    instructions.add("Co-op · own share unknown");
                } else instructions.add(switch (row.id()) {
                    case "xp" -> "Open Your Skills or mine once";
                    case "worm", "scatha" -> "Open Bestiary › Crystal Hollows";
                    case "nucleus" -> "Complete a Nucleus run";
                    case "TIMITE", "METAL_HEART" -> "Open Rift Collections";
                    case "SULPHUR" -> "Open Combat Collections";
                    default -> "Open Mining Collections";
                });
            }
            readings.add(row.name() + "  " + (r.present() ? r.amount() + " " + r.state() + " "
                    + MiningTab.duration((now - r.seenAt()) / 1000) + " ago" : "MISSING"));
        }
        details.addAll(instructions);
        score.groups().forEach((group, amount) -> details.add(MiningTab.titleCase(group) + "  " + format(amount)));
        if (!tier.isBlank()) details.add("HotM " + tier);
        details.addAll(readings);
        details.add("SULPHUR_ORE · not counted (Coleweight)");
        if (misc) details.add("Nucleus runs counted since SBU saw them");
        details.addAll(days);
        return new WeightCard((score.complete() ? "" : "≈") + format(score.total()), gains, List.copyOf(details));
    }
}
