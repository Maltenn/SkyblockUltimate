package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.math.BigDecimal;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightMath.round;

/** The details are written when the card is opened: a harvest makes a new card several times a second. */
record FarmWeightCard(String score, FarmWeightHistory.Gains gains, Source source) {
    /** What the details say. {@code now} counts only as far as the ages it gives. */
    record Source(FarmWeightMath score, List<String> days, long now, String error) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Source that && score.equals(that.score) && days.equals(that.days)
                    && error.equals(that.error) && sameAges(that);
        }

        @Override
        public int hashCode() {
            return score.hashCode();
        }

        private boolean sameAges(Source that) {
            if (now == that.now) return true;
            for (var reading : score.readings().values()) {
                if (reading.seenAt() != 0 && minutes(reading, now) != minutes(reading, that.now)) return false;
            }
            return true;
        }
    }

    private static long minutes(FarmWeightInputs.Reading reading, long now) {
        return Math.max(0, now - reading.seenAt()) / 60000;
    }

    static final ValueKey<FarmWeightCard> KEY = ValueKey.of("garden.weight_card", FarmWeightCard.class);

    static HudWidget widget() {
        return HudWidget.builder("garden.weight").name("Farming weight").hiddenByDefault().settings("garden.weight")
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .activity(KEY).happening(v -> v.get(KEY).isPresent())
                .content(v -> v.get(KEY).map(c -> c.render(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(KEY, new FarmWeightCard("~1415.56", new FarmWeightHistory.Gains(.42, 1.1, 2), null))
                .build();
    }

    private Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (gains.session() > 0) rows.add(Ui.row("This session", "+" + format(gains.session())));
        if (gains.today() > 0 && gains.session() != gains.today()) rows.add(Ui.row("Today", "+" + format(gains.today())));
        if (gains.hourly() > 0) rows.add(Ui.row("Weight/h", format(gains.hourly())));
        if (expanded) details().forEach(line -> rows.add(Ui.hint(line)));
        return Ui.card(Ui.header("Farming weight", Ui.value(score, Tone.ACCENT)), rows);
    }

    private static String format(double n) { return round(BigDecimal.valueOf(n)).toPlainString(); }

    static FarmWeightCard build(FarmWeightMath score, FarmWeightHistory.Gains gains, List<String> days,
                                long now, String error) {
        return new FarmWeightCard((score.complete() ? "" : "~") + round(score.total()), gains,
                new Source(score, days, now, error));
    }

    List<String> details() {
        var lines = new ArrayList<String>();
        if (source == null) return lines;
        var score = source.score;
        String error = source.error;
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
            String age = r.seenAt() == 0 ? "" : " · " + minutes(r, source.now) + "m ago";
            String label = names.getOrDefault(id, id.replace('_', ' ').replace('.', ' '));
            lines.add(label + "  " + (r.present() ? r.value() + " " : "") + r.state() + age);
        });
        lines.addAll(source.days);
        return lines;
    }
}
