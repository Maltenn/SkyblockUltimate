package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraOverview.*;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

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
        var header = Ui.header(title(reader, step), Ui.value(fact(reader, step).orElse(label(step)), tone));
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
                if (objective.equals(BRING)) nearest(reader, rows, "Nearest fuel");
                rows.add(Ui.line(objective));
            }
            case "dps", "lair" -> {
                rows.add(Ui.line(objective));
                if (tier >= 3) {
                    reader.get(KuudraHealth.LAIR_PERCENT).or(() -> reader.get(KuudraHealth.PERCENT)).filter(n -> n > 0)
                            .ifPresent(n -> rows.add(Ui.row("Health", n + "%")));
                    reader.get(KuudraHealth.DPS).filter(n -> n > 0)
                            .ifPresent(n -> rows.add(Ui.row("Team damage/s", HealthLabel.number(n))));
                    time(reader, rows, KuudraHealth.TIME_TO_KILL, "Dies in");
                }
            }
            default -> rows.add(Ui.line(objective));
        }
        // How the run goes changes nothing you do now.
        if (!reader.get(HudWidget.EXPANDED).orElse(false)) return Ui.card(header, rows);
        time(reader, rows, SECONDS, "Phase time");
        reader.get(DELTA).filter(n -> n != 0)
                .ifPresent(n -> rows.add(Ui.row("Against your best", String.format(Locale.ROOT, "%+.1fs", n).replace('-', '−'))));
        reader.get(PACE).filter(n -> n > 0)
                .ifPresent(n -> rows.add(Ui.row("Run time", "~" + AshfangCard.duration(Math.round(n)))));
        reader.get(THEN).ifPresent(next -> rows.add(Ui.row("Next", next.split(" > ", 2)[0])));
        return Ui.card(header, rows);
    }

    /** The number of the step stands in the title; a step without one is named after the tier. */
    private static Optional<String> fact(ValueReader r, String step) {
        return switch (step) {
            case "supplies" -> r.get(KuudraSupplies.TOTAL).filter(n -> n > 0)
                    .map(n -> r.get(KuudraSupplies.DONE).orElse(0L) + "/" + n);
            case "build" -> r.get(KuudraBuild.PERCENT).filter(n -> n > 0).map(n -> n + "%");
            case "fuel" -> r.get(FUEL).filter(n -> n < 100).map(n -> n + "%");
            default -> Optional.empty();
        };
    }

    private static String title(ValueReader r, String step) {
        if (fact(r, step).isPresent()) return step.equals("build") ? "Ballista" : label(step);
        int tier = KuudraSteps.number(r.get(TIER_NAME).orElse(""));
        return tier == 0 ? "Kuudra" : "Kuudra T" + tier;
    }

    private static void nearest(ValueReader r, List<Element> rows, String label) {
        r.get(KuudraSupplies.DISTANCE).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row(label, n + " m")));
    }

    private static void supplies(ValueReader r, List<Element> rows, String objective) {
        if (r.get(KuudraSupplies.CARRYING).orElse(false)) {
            rows.add(r.get(KuudraPriority.DROP).map(CrateSpot::parse).map(s -> Ui.row("Place at", s.label))
                    .orElseGet(() -> Ui.line("Carrying a crate")));
        } else {
            r.get(KuudraPriority.PICKUP).map(CrateSpot::parse).ifPresent(s -> rows.add(Ui.row("Next crate", s.label)));
            nearest(r, rows, "Nearest crate");
            if (rows.isEmpty() && fact(r, "supplies").isEmpty()) rows.add(Ui.line(objective));
        }
        positive(r, rows, KuudraSupplies.PILES, "Piles");
    }

    private static void build(ValueReader r, List<Element> rows, int tier, String objective) {
        if (fact(r, "build").isEmpty()) rows.add(Ui.line(objective));
        if (tier >= 3) r.get(KuudraBuild.STUN_TARGET).filter(n -> n > 0)
                .ifPresent(n -> rows.add(Ui.row("Stunner leaves", "at " + n + "%")));
        time(r, rows, KuudraBuild.ETA, "Done in");
        positive(r, rows, KuudraBuild.HELPERS, "Players building");
        positive(r, rows, KuudraBuild.PILES_LEFT, "Piles left");
    }

    private static void time(ValueReader r, List<Element> rows, ValueKey<Long> key, String label) {
        r.get(key).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row(label, SkyblockCalendar.countdown(n))));
    }

    private static void positive(ValueReader r, List<Element> rows, ValueKey<Long> key, String label) {
        r.get(key).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row(label, Long.toString(n))));
    }
}
