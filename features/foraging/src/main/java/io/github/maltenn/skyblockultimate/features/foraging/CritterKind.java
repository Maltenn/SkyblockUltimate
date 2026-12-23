package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

enum CritterKind {
    BIRRIES("Birries", "minecraft:tadpole", "galatea", 0xFF7AA2F7),
    HIDEONLEAF("Hideonleaf", "minecraft:shulker", "galatea", 0xFF9ECE6A, "green"),
    HIDEONSUN("Hideonsun", "minecraft:shulker", "torrhus_canyon", 0xFFE0AF68, "yellow", "orange", "brown"),
    SHELLWISE("Shellwise", "minecraft:turtle", "galatea", 0xFF45C8A6),
    CORALOT("Coralot", "minecraft:axolotl", "galatea", 0xFFFF879D),
    BLUE_JAY("Blue Jay", "minecraft:parrot", "torrhus_canyon", 0xFF56B6FF, "blue"),
    LOTUM("Lotum", "minecraft:frog", "lotus_atoll", 0xFF55D6A0);

    private final String display;
    private final String type;
    private final Set<String> variants;
    private final String home;
    private final int argb;

    CritterKind(String display, String type, String home, int argb, String... variants) {
        this.display = display;
        this.type = type;
        this.variants = Set.of(variants);
        this.home = home;
        this.argb = argb;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    String display() { return display; }
    int argb() { return argb; }
    boolean livesOn(String island) { return home.equals(Islands.id(island)); }

    boolean acceptsNameAlone() {
        return this == BIRRIES || this == HIDEONLEAF || this == HIDEONSUN;
    }

    static Set<String> typeIds(Set<CritterKind> enabled) {
        return enabled.stream().map(kind -> kind.type).collect(Collectors.toUnmodifiableSet());
    }

    static Set<String> typeIds() {
        // Types that identify a critter by body alone.
        return java.util.Arrays.stream(values()).filter(k -> k != LOTUM)
                .map(k -> k.type).collect(Collectors.toUnmodifiableSet());
    }

    static Optional<CritterKind> of(BodySeen body, String island) {
        for (var kind : values()) {
            if (kind != LOTUM && kind.type.equals(body.type()) && kind.livesOn(island)
                    && (kind.variants.isEmpty() || kind.variants.contains(body.variant()))) return Optional.of(kind);
        }
        return Optional.empty();
    }

    static Optional<CritterKind> byName(String name, String island) {
        return byName(name).filter(kind -> kind.livesOn(island));
    }

    static Optional<CritterKind> byName(String name) {
        var match = ForagingPatterns.CRITTER.compiled().matcher(name.strip());
        if (!match.matches()) return Optional.empty();
        String text = match.group("kind");
        for (var kind : values()) {
            if (kind.display.equalsIgnoreCase(text)) return Optional.of(kind);
        }
        return Optional.empty();
    }
}
