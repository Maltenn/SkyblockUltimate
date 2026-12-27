package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraOverview.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class KuudraOverviewCard {
    private static final ValueKey<Double> DELTA = ValueKey.of("kuudra.split_delta", Double.class);
    private static final ValueKey<Double> PACE = ValueKey.of("kuudra.run_pace", Double.class);

    private KuudraOverviewCard() {}

    static String label(String step) {
        return step.equals("dps") ? "DPS" : Character.toUpperCase(step.charAt(0)) + step.substring(1);
    }

    /** This card is up and already says which phase it is. */
    static boolean names(ValueReader reader) {
        return reader.get(VISIBLE).orElse(false) && reader.get(STEP).filter(step -> !step.equals("done")).isPresent();
    }

    static Element content(ValueReader reader) {
        String step = reader.get(STEP).orElse("");
        if (step.isEmpty() || !reader.get(VISIBLE).orElse(false)) return Element.EMPTY;
        if (step.equals("done")) return KuudraRecap.content(reader);
        String name = reader.get(TIER_NAME).orElse("");
        int tier = KuudraSteps.number(name);
        Tone tone = reader.get(KuudraDanger.LEVEL).orElse(0L) > 0 ? Tone.WARNING : Tone.NEUTRAL;
        var header = Ui.header(tier == 0 ? "Kuudra" : "Kuudra T" + tier, Ui.value(label(step), tone));
        var rows = new ArrayList<Element>();
        String objective = reader.get(OBJECTIVE).orElse("");
        reader.get(KuudraClocks.SECONDS).ifPresent(left -> {
            String what = reader.get(KuudraClocks.WHAT).orElse("");
            rows.add(Ui.row(switch (what) {
                case "supplies" -> "Supplies in";
                case "build" -> "Building in";
                default -> "Swallowed in";
            }, String.format(Locale.ROOT, "%.1fs", left), left <= 2 ? Tone.WARNING : Tone.NEUTRAL));
        });
        switch (step) {
            case "supplies" -> supplies(reader, rows, objective);
            case "build" -> build(reader, rows, tier, objective);
            case "fuel" -> {
                rows.add(Ui.line(objective));
                reader.get(FUEL).filter(n -> n < 100).ifPresent(n -> rows.add(Ui.row("Loaded", n + "%")));
            }
            case "dps", "lair" -> {
                rows.add(Ui.line(objective));
                if (tier >= 3) {
                    reader.get(KuudraHealth.LAIR_PERCENT).or(() -> reader.get(KuudraHealth.PERCENT)).filter(n -> n > 0)
                            .ifPresent(n -> rows.add(Ui.row("Health", n + "%")));
                    reader.get(KuudraHealth.DPS).filter(n -> n > 0)
                            .ifPresent(n -> rows.add(Ui.row("Team damage/s", HealthLabel.number(n))));
                    positive(reader, rows, KuudraHealth.TIME_TO_KILL, "Dies in", "s");
                }
            }
            default -> rows.add(Ui.line(objective));
        }
        positive(reader, rows, SECONDS, "Phase time", "s");
        reader.get(DELTA).filter(n -> n != 0)
                .ifPresent(n -> rows.add(Ui.row("Against your best", String.format(Locale.ROOT, "%+.1fs", n).replace('-', '−'))));
        reader.get(PACE).filter(n -> n > 0)
                .ifPresent(n -> rows.add(Ui.row("Run time", "~" + AshfangCard.duration(Math.round(n)))));
        reader.get(THEN).ifPresent(next -> rows.add(Ui.row("Next", next.split(" > ", 2)[0])));
        return Ui.card(header, rows);
    }

    private static void supplies(ValueReader r, List<Element> rows, String objective) {
        long done = r.get(KuudraSupplies.DONE).orElse(0L);
        long total = r.get(KuudraSupplies.TOTAL).orElse(0L);
        rows.add(total > 0 ? Ui.row("Supplies", done + "/" + total) : Ui.line(objective));
        if (r.get(KuudraSupplies.CARRYING).orElse(false)) rows.add(Ui.line("Carrying a crate"));
        else {
            r.get(KuudraPriority.PICKUP).map(CrateSpot::parse).ifPresent(s -> rows.add(Ui.row("Next crate", s.label)));
            r.get(KuudraSupplies.DISTANCE).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Nearest crate", n + " m")));
        }
        positive(r, rows, KuudraSupplies.PILES, "Piles", "");
    }

    private static void build(ValueReader r, List<Element> rows, int tier, String objective) {
        rows.add(r.get(KuudraBuild.PERCENT).filter(n -> n > 0)
                .map(n -> Ui.row("Ballista", n + "%")).orElseGet(() -> Ui.line(objective)));
        positive(r, rows, KuudraBuild.ETA, "Done in", "s");
        positive(r, rows, KuudraBuild.HELPERS, "Players building", "");
        positive(r, rows, KuudraBuild.PILES_LEFT, "Piles left", "");
        if (tier >= 3) r.get(KuudraBuild.STUN_TARGET).filter(n -> n > 0)
                .ifPresent(n -> rows.add(Ui.row("Stunner leaves", "at " + n + "%")));
    }

    private static void positive(ValueReader r, List<Element> rows, ValueKey<Long> key, String label, String unit) {
        r.get(key).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row(label, n + unit)));
    }
}
