package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * One Garden panel over the other Garden features' values: pests, visitors, composter and the next
 * contest. A line is left out while its feature is off or its widget is not in the tab list.
 */
@RegisterFeature(id = "garden.hud", islands = {"garden"})
public final class GardenHud implements Feature {
    @Override
    public void activate(FeatureContext context) {
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.hud")
                .name("hud.garden.panel")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 84))
                .content(GardenHud::content)
                .preview(FarmingRate.CROP, "Wheat")
                .preview(FarmingRate.PER_HOUR, 77_000L)
                .preview(FarmingRate.PER_SECOND_TENTHS, 214L)
                .preview(FarmingRate.COINS_PER_HOUR, 462_000L)
                .preview(Pests.ALIVE, 4L)
                .preview(Pests.PLOTS, "3, 5, 13")
                .preview(Pests.COOLDOWN, "1m 30s")
                .preview(Visitors.COUNT, 3L)
                .preview(Visitors.NEXT, "4m 12s")
                .preview(Composter.TIME_LEFT, "2h 5m")
                .preview(Composter.ORGANIC_MATTER, 12_000L)
                .preview(Composter.FUEL, 220_000L)
                .preview(ContestWatch.CROPS, "Mushroom, Carrot, Pumpkin")
                .preview(ContestWatch.STARTS_IN, 540L)
                .build()));
    }

    static Element content(ValueReader values) {
        List<Element> lines = new ArrayList<>();
        lines.add(Element.text(Span.of("Garden", ThemeTokens.ACCENT)));
        values.get(FarmingRate.CROP).ifPresent(crop -> lines.add(line(crop + " ",
                compact(values.get(FarmingRate.PER_HOUR).orElse(0L)) + "/h",
                Optional.of("  " + values.get(FarmingRate.PER_SECOND_TENTHS).map(t -> t / 10 + "." + t % 10).orElse("0")
                        + "/s" + values.get(FarmingRate.COINS_PER_HOUR).map(c -> "  " + compact(c) + " coins/h").orElse("")))));
        values.get(Pests.ALIVE).ifPresent(n -> lines.add(line("Pests ", n + "",
                values.get(Pests.PLOTS).filter(p -> n > 0).map(p -> "  plots " + p)
                        .or(() -> values.get(Pests.COOLDOWN).map(c -> "  next " + c)))));
        values.get(Visitors.COUNT).ifPresent(n -> lines.add(line("Visitors ", n + "/" + Visitors.MAX,
                values.get(Visitors.NEXT).map(t -> "  next " + t))));
        values.get(Composter.TIME_LEFT).ifPresent(t -> lines.add(line("Composter ", t,
                values.get(Composter.ORGANIC_MATTER).map(m -> "  matter " + compact(m)
                        + values.get(Composter.FUEL).map(f -> ", fuel " + compact(f)).orElse("")))));
        values.get(ContestWatch.CROPS).filter(c -> !c.isEmpty()).ifPresent(c -> lines.add(line("Contest ", c,
                values.get(ContestWatch.STARTS_IN).map(s -> "  in " + s / 60 + "m"))));
        return Element.column(1, lines.toArray(Element[]::new));
    }

    private static Element line(String label, String value, Optional<String> extra) {
        return Element.text(Span.of(label, ThemeTokens.TEXT_MUTED), Span.of(value, ThemeTokens.TEXT),
                Span.of(extra.orElse(""), ThemeTokens.TEXT_MUTED));
    }

    static String compact(long n) {
        if (n >= 1_000_000) {
            return String.format(Locale.ROOT, "%.1fM", n / 1e6).replace(".0M", "M");
        }
        if (n >= 1_000) {
            return String.format(Locale.ROOT, "%.1fk", n / 1e3).replace(".0k", "k");
        }
        return Long.toString(n);
    }
}
