package io.github.maltenn.skyblockultimate.features.fishing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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

    static String how(FrogCatalog.Frog frog) {
        return HOW.get(frog.key());
    }
}
