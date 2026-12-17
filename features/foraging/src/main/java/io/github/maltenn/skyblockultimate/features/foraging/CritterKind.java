package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

enum CritterKind {
    BIRRIES("Birries", "minecraft:tadpole", "", Island.GALATEA, 0xFF7AA2F7),
    HIDEONLEAF("Hideonleaf", "minecraft:shulker", "green", Island.GALATEA, 0xFF9ECE6A),
    HIDEONSUN("Hideonsun", "minecraft:shulker", "yellow", Island.TORRHUS, 0xFFE0AF68);

    private enum Island {
        GALATEA("galatea", "foraging_2"), TORRHUS("torrhus_canyon", "foraging_3");

        final Set<String> names;

        Island(String... names) {
            this.names = Set.of(names);
        }
    }

    private final String display;
    private final String type;
    private final String variant;
    private final Island home;
    private final int argb;

    CritterKind(String display, String type, String variant, Island home, int argb) {
        this.display = display;
        this.type = type;
        this.variant = variant;
        this.home = home;
        this.argb = argb;
    }

    String id() { return name().toLowerCase(Locale.ROOT); }
    String display() { return display; }
    int argb() { return argb; }
    boolean livesOn(String island) { return home.names.contains(island); }

    static Set<String> typeIds(Set<CritterKind> enabled) {
        return enabled.stream().map(kind -> kind.type).collect(Collectors.toUnmodifiableSet());
    }

    static Set<String> typeIds() {
        return typeIds(Set.of(values()));
    }

    static Optional<CritterKind> of(BodySeen body, String island) {
        for (var kind : values()) {
            if (kind.livesOn(island) && kind.type.equals(body.type())
                    && (kind.variant.isEmpty() || kind.variant.equals(body.variant()))) return Optional.of(kind);
        }
        return Optional.empty();
    }

    static Optional<CritterKind> byName(String name, String island) {
        return byName(name).filter(kind -> kind.livesOn(island));
    }

    static Optional<CritterKind> byName(String name) {
        String text = name.strip().toLowerCase(Locale.ROOT);
        if (text.endsWith(" shards")) text = text.substring(0, text.length() - 7);
        else if (text.endsWith(" shard")) text = text.substring(0, text.length() - 6);
        for (var kind : values()) {
            if (kind.id().equals(text)) return Optional.of(kind);
        }
        return Optional.empty();
    }
}
