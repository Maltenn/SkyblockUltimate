package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.math.BigDecimal;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightMath.round;

record FarmWeightCard(String score, FarmWeightHistory.Gains gains, List<String> details) {
    static final ValueKey<FarmWeightCard> KEY = ValueKey.of("garden.weight_card", FarmWeightCard.class);

    static HudWidget widget() {
        return HudWidget.builder("garden.weight").name("Farming weight").settings("garden.weight")
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .activity(KEY).happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(KEY, new FarmWeightCard("≈1415.56", new FarmWeightHistory.Gains(.42, 1.1, 2), List.of()))
                .build();
    }

    private Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (gains.session() > 0) rows.add(Ui.hint("+" + format(gains.session()) + " session"));
        if (gains.today() > 0 && gains.session() != gains.today()) rows.add(Ui.hint("+" + format(gains.today()) + " today"));
        if (gains.hourly() > 0) rows.add(Ui.hint(Ui.perHour(gains.hourly(), "Weight " + format(gains.hourly())).replace(" · ", "")));
        if (expanded) details.forEach(line -> rows.add(Ui.hint(line)));
        return Ui.card(Ui.header("Farming weight", Ui.value(score, Tone.ACCENT)), rows);
    }

    private static String format(double n) { return round(BigDecimal.valueOf(n)).toPlainString(); }

    static FarmWeightCard build(FarmWeightMath score, FarmWeightHistory.Gains gains, List<String> days,
                                long now, String error) {
        var lines = new ArrayList<String>();
        if (!error.isEmpty()) lines.add(error);
        lines.addAll(score.missing());
        var names = FarmWeightTable.DEFAULT.crops();
        score.weights().entrySet().stream().sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .forEach(row -> lines.add(names.get(row.getKey()) + "  " + round(row.getValue())));
        score.bonuses().forEach((part, amount) -> lines.add(part + "  +" + round(amount)));
        score.uncounted().forEach((id, amount) -> {
            if (amount.signum() > 0) lines.add(names.get(id) + " excluded  " + amount);
        });
        score.readings().forEach((id, r) -> {
            String age = r.seenAt() == 0 ? "" : " · " + Math.max(0, now - r.seenAt()) / 60000 + "m ago";
            String label = names.getOrDefault(id, id.replace('_', ' ').replace('.', ' '));
            lines.add(label + "  " + (r.present() ? r.value() + " " : "") + r.state() + age);
        });
        lines.addAll(days);
        return new FarmWeightCard((score.complete() ? "" : "≈") + round(score.total()), gains, lines);
    }
}
