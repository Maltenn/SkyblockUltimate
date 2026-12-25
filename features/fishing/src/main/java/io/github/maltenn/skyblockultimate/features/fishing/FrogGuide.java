package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** How each Trophy Frog is caught, in a few words. Source: trophy_frog_guide.LICENSE.txt. */
final class FrogGuide {
    private static final Map<String, String> HOW = load();

    private FrogGuide() {}

    private static Map<String, String> load() {
        try (var in = FrogGuide.class.getResourceAsStream("/data/fishing/trophy_frog_guide.csv")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1).map(row -> row.split(",", 2))
                    .collect(Collectors.toUnmodifiableMap(part -> part[0], part -> part[1]));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void tooltips(FeatureContext context) {
        var settings = context.service(Settings.class);
        settings.get(TrophyFrogs.TOOLTIP);
        context.own(context.service(Tooltips.class).add(context.featureId(), item -> !settings.get(TrophyFrogs.TOOLTIP)
                ? List.of() : FrogCatalog.byItemId(item.id()).map(frog ->
                List.of(new TooltipLine("Catch: " + how(frog.frog()), TooltipLine.GRAY))).orElse(List.of())));
    }

    static String how(FrogCatalog.Frog frog) {
        return HOW.get(frog.key());
    }
}
