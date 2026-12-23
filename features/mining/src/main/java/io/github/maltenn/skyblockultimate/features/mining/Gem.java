package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class Gem {
    enum Type {
        RUBY, AMETHYST, JADE, SAPPHIRE, AMBER, TOPAZ, JASPER, OPAL, ONYX, AQUAMARINE, CITRINE, PERIDOT;

        private final String id = name().toLowerCase(Locale.ROOT);
        private final String label = name().charAt(0) + id.substring(1);
        private final String counter = "gem." + id;

        String id() { return id; }
        String label() { return label; }
        String counter() { return counter; }
    }

    enum Tier {
        ROUGH(1), FLAWED(80), FINE(6400), FLAWLESS(512000), PERFECT();

        private final OptionalLong rough;

        Tier(long units) { rough = OptionalLong.of(units); }
        Tier() { rough = OptionalLong.empty(); }
        OptionalLong rough() { return rough; }
        private final String label = name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
        String label() { return label; }
    }

    record Hit(Type type, Tier tier) {
        long rough(long count) { return Math.multiplyExact(count, tier.rough().orElseThrow()); }
    }

    private static final Map<String, Hit> ITEMS = new HashMap<>();
    static {
        for (Type type : Type.values()) {
            for (Tier tier : Tier.values()) ITEMS.put(id(tier, type), new Hit(type, tier));
        }
    }

    static final String GLYPH = "\\s*(?:[^\\p{L}\\d\\s]\\uFE0F?\\s*)?";
    static final String NAME = "(?<gem>" + Stream.of(Type.values()).map(Type::label)
            .collect(Collectors.joining("|")) + ") Gemstone";
    /** Source: SkyHanni SackApi.kt; OBSERVED. Glyph per gem from Marc's recording 2026-12-17 (Amber U+E015,
     * Topaz U+E01C; SkyHanni's REGEX-TEST lines have those two the other way round). */
    static final TextPattern GEM_NAME = TextPattern.anchored("item.mining.gem_name", " Gemstone",
            GLYPH + "(?<tier>Rough|Flawed|Fine|Flawless|Perfect) " + NAME,
            "Rough Ruby Gemstone", "❤ Flawed Ruby Gemstone", "☘ Fine Jade Gemstone",
            "\uE053 Rough Jade Gemstone", "\uE015 Rough Amber Gemstone", "\uE01C Rough Topaz Gemstone",
            "\uE003 Rough Sapphire Gemstone", "\uE008 Rough Amethyst Gemstone", "\uE00D Rough Jasper Gemstone",
            "\uE010 Rough Ruby Gemstone", "\uE027 Rough Opal Gemstone", "\uE007 Rough Onyx Gemstone",
            "\uE00C Rough Aquamarine Gemstone", "\uE054 Flawed Citrine Gemstone", "\uE051 Fine Peridot Gemstone");

    static Optional<Hit> parse(String name) {
        return parse(name, new LineMatcher(GEM_NAME));
    }

    /** @param names a matcher of {@link #GEM_NAME}, for many names in a row */
    static Optional<Hit> parse(String name, LineMatcher names) {
        var match = names.match(name);
        if (match == null) return Optional.empty();
        return byId((match.group("tier") + "_" + match.group("gem")).toUpperCase(Locale.ROOT) + "_GEM");
    }

    static Optional<Hit> byId(String id) { return Optional.ofNullable(ITEMS.get(id)); }

    static String id(Tier tier, Type type) { return tier + "_" + type + "_GEM"; }

    private Gem() {}
}
