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
                .preview(KEY, new FarmWeightCard("~1,415.56", new FarmWeightHistory.Gains(.42, 1.1, 2), null))
                .build();
    }

    private Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (gains.session() > 0) rows.add(Ui.row("This session", "+" + format(gains.session())));
        if (gains.today() > 0 && gains.session() != gains.today()) rows.add(Ui.row("Today", "+" + format(gains.today())));
        if (gains.hourly() > 0) rows.add(Ui.row("Weight per hour", format(gains.hourly())));
        if (expanded) details().forEach(line -> rows.add(Ui.hint(line)));
        return Ui.card(Ui.header("Farming weight", Ui.value(score)), rows);
    }

    private static String format(double n) { return format(BigDecimal.valueOf(n)); }

    /** Two decimals, with a comma between thousands. */
    static String format(BigDecimal n) {
        String text = round(n).toPlainString();
        int first = n.signum() < 0 ? 1 : 0;
        int at = text.length() - 6;
        if (at <= first) return text;
        var out = new StringBuilder(text);
        for (; at > first; at -= 3) out.insert(at, ',');
        return out.toString();
    }

    static FarmWeightCard build(FarmWeightMath score, FarmWeightHistory.Gains gains, List<String> days,
                                long now, String error) {
        return new FarmWeightCard((score.complete() ? "" : "~") + format(score.total()), gains,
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
                .forEach(row -> lines.add(names.get(row.getKey()) + "  " + format(row.getValue())));
        score.bonuses().forEach((part, amount) -> lines.add((part.equals(part.toLowerCase(Locale.ROOT)) ? medals(part) : part)
                + "  +" + format(amount)));
        score.uncounted().forEach((id, amount) -> {
            if (amount.signum() > 0) lines.add(String.format(Locale.ROOT, "%,d ", amount.longValue()) + names.get(id) + " from pests left out");
        });
        score.readings().forEach((id, r) -> {
            String age = r.seenAt() == 0 ? "" : " · " + minutes(r, source.now) + "m ago";
            String value = !r.present() ? "not read yet" : id.startsWith("minion.")
                    ? r.value() > 0 ? "tier XII crafted" : "tier XII not crafted" : String.format(Locale.ROOT, "%,d", r.value());
            String about = r.present() && r.state() != FarmWeightInputs.State.KNOWN ? " (estimate)" : "";
            lines.add(label(id, names) + "  " + value + about + age);
        });
        lines.addAll(source.days);
        return lines;
    }

    private static String medals(String medal) { return medal.substring(0, 1).toUpperCase(Locale.ROOT) + medal.substring(1) + " medals"; }

    private static String label(String id, Map<String, String> crops) {
        if (id.equals("farming_level")) return "Farming level";
        if (id.equals("anita_tier")) return "Anita's Extra Farming Fortune, tier";
        if (id.startsWith("medals_")) return medals(id.substring(7));
        if (id.startsWith("pest.")) return id.substring(5) + " kills";
        if (id.startsWith("minion.")) return id.substring(7) + " Minion";
        return crops.getOrDefault(id, id);
    }
}
