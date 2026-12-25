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

record WeightCard(String score, WeightHistory.Gains gains, Details details) {
    static final ValueKey<WeightCard> KEY = ValueKey.of("mining.weight_card", WeightCard.class);

    static HudWidget widget() {
        return HudWidget.builder("mining.weight").hiddenByDefault().name("Mining weight").settings("mining.weight")
                .placement(Placement.below(Id.of("mining.hud"), 4))
                .activity(KEY).happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(card -> card.render(v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(KEY, new WeightCard("at least 111.30", new WeightHistory.Gains(42, 110, 1.2), null)).build();
    }

    static String format(long hundredths) {
        long whole = Math.abs(hundredths), rest = whole % 100;
        return (hundredths < 0 ? "-" : "") + whole / 100 + (rest < 10 ? ".0" : ".") + rest;
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (gains.session() > 0) rows.add(Ui.row("This session", "+" + format(gains.session())));
        if (gains.today() > 0 && gains.today() != gains.session()) rows.add(Ui.row("Today", "+" + format(gains.today())));
        if (gains.hourly() > 0) rows.add(Ui.row("Per hour", String.format(Locale.ROOT, "%.2f", gains.hourly())));
        if (expanded && details != null) details.lines().forEach(line -> rows.add(Ui.hint(line)));
        return Ui.card(Ui.header("Mining weight", Ui.value(score, Tone.ACCENT)), rows);
    }

    static WeightCard build(WeightHistory.Gains gains, Details details) {
        return new WeightCard((details.score.complete() ? "" : "at least ") + format(details.score.total()), gains, details);
    }

    /**
     * What the details key shows. Written only when it is asked for: the weight changes with every block
     * mined, and these are some forty lines. {@code version} tells the state of the inputs apart.
     */
    record Details(WeightMath score, WeightInputs inputs, int version, WeightCosts costs, boolean profile,
                   boolean misc, long now, String tier, WeightHistory history, String error) {
        List<String> lines() {
            return write(score, inputs, costs, profile, misc, now, tier, history.recent(), error);
        }
    }

    private static List<String> write(WeightMath score, WeightInputs inputs, WeightCosts costs,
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
                    instructions.add("Your own share in the co-op is not known yet");
                } else instructions.add(switch (row.id()) {
                    case "xp" -> "Open Your Skills or mine once";
                    case "worm", "scatha" -> "Open Bestiary › Crystal Hollows";
                    case "nucleus" -> "Complete a Nucleus run";
                    case "TIMITE", "METAL_HEART" -> "Open Rift Collections";
                    case "SULPHUR" -> "Open Combat Collections";
                    default -> "Open Mining Collections";
                });
            }
            readings.add(row.name() + "  " + (r.present() ? MiningTab.grouped(r.amount()) + (r.state() == WeightInputs.State.APPROX ? ", roughly, " : ", ")
                    + MiningTab.duration((now - r.seenAt()) / 1000) + " ago" : "not seen yet"));
        }
        details.addAll(instructions);
        score.groups().forEach((group, amount) -> details.add(MiningTab.titleCase(group) + "  " + format(amount)));
        if (!tier.isBlank()) details.add("HotM " + tier);
        details.addAll(readings);
        details.add("Sulphur Ore is not counted, as in Coleweight");
        if (misc) details.add("Only Nucleus runs done with this mod count");
        details.addAll(days);
        return details;
    }
}
