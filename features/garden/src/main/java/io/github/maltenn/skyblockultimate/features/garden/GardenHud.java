package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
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
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 6, 1f))
                .content(GardenHud::content)
                // Farming, a pest, a visitor, a contest; the countdowns tick on their own.
                .activity(FarmingRate.PER_HOUR, Pests.ALIVE, Visitors.COUNT, ContestWatch.CROPS)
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
        // No title (the sidebar names the island). Pests and the crop rate lead; a full visitor
        // queue or a stopped composter is a warning and so moves up; the rest waits for the details
        // key (density first).
        List<Element> lines = new ArrayList<>();
        Optional<Long> pests = values.get(Pests.ALIVE);
        pests.ifPresent(n -> lines.add(Ui.row("Pests", Long.toString(n), n > 0 ? Tone.WARNING : Tone.NEUTRAL)));
        values.get(FarmingRate.CROP).ifPresent(crop -> lines.add(Ui.row(crop,
                Span.of(compact(values.get(FarmingRate.PER_HOUR).orElse(0L)), ThemeTokens.TEXT),
                Span.of("/h", ThemeTokens.HUD_LABEL))));
        values.get(Visitors.COUNT).ifPresent(n -> {
            lines.add(Ui.row("Visitors", n + "/" + Visitors.MAX, n >= Visitors.MAX ? Tone.WARNING : Tone.NEUTRAL));
            values.get(Visitors.NEXT).filter(t -> n < Visitors.MAX).ifPresent(t -> lines.add(Ui.row("Next visitor", t)));
        });
        pests.ifPresent(n -> values.get(Pests.PLOTS).filter(p -> n > 0 && !p.isBlank())
                .ifPresentOrElse(p -> lines.add(Ui.row("Plots", p)),
                        () -> values.get(Pests.COOLDOWN).ifPresent(t -> lines.add(Ui.row("Next pest", t)))));
        values.get(FarmingRate.CROP).flatMap(crop -> values.get(FarmingRate.COINS_PER_HOUR)).ifPresent(c ->
                lines.add(Ui.row("Coins", Span.of(compact(c), ThemeTokens.TEXT), Span.of("/h", ThemeTokens.HUD_LABEL))));
        values.get(Composter.TIME_LEFT).ifPresent(t -> {
            lines.add(Ui.row("Composter", t, "INACTIVE".equals(t) ? Tone.WARNING : Tone.NEUTRAL));
            values.get(Composter.ORGANIC_MATTER).ifPresent(m -> lines.add(Ui.row("Matter", compact(m))));
            values.get(Composter.FUEL).ifPresent(f -> lines.add(Ui.row("Fuel", compact(f))));
        });
        values.get(ContestWatch.CROPS).filter(c -> !c.isBlank()).ifPresent(c -> {
            lines.add(Ui.row("Contest", c));
            values.get(ContestWatch.STARTS_IN).ifPresent(s -> lines.add(Ui.row("Starts in",
                    Span.of(Long.toString(s / 60), ThemeTokens.TEXT), Span.of("m", ThemeTokens.HUD_LABEL))));
        });
        if (lines.isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(Element.EMPTY, lines);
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
