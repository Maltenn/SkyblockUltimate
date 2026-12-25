package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Chooses which creatures fade. One you fight, or that may be fighting you, never does. */
final class CommonCrowd {
    private static final Map<String, Species> NAMES = SeaCreatureCatalog.all().stream()
            .collect(Collectors.toUnmodifiableMap(s -> normalize(s.name()), Function.identity()));
    static final long SOLID_MS = 5000;
    /** Reach of a melee attack. */
    static final double NEAR = 5;
    /** Archers, witches and guardians attack from further away. */
    static final double RANGED = 20;
    private static final double SAME_SPOT = 1.5;

    private final TextMemo<Species> names = new TextMemo<>(name -> NAMES.get(normalize(name)));
    private final Map<Integer, Long> solidUntil = new HashMap<>();
    private boolean crowded;

    private static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    void clear() {
        names.clear();
        solidUntil.clear();
        crowded = false;
    }

    /** The clicked part can be a mount or an armor stand, so the spot counts as well as the id. */
    void hit(int id, Vec3 at, List<Mob> mobs, long now) {
        solidUntil.put(id, now + SOLID_MS);
        for (Mob mob : mobs) {
            if (mob.position().distanceTo(at) <= SAME_SPOT) solidUntil.put(mob.id(), now + SOLID_MS);
        }
    }

    /** Whoever is in reach may have done it. With nobody in reach it came from further away. */
    void hurt(List<Mob> mobs, Optional<Vec3> player, long now) {
        if (player.isEmpty()) return;
        double reach = mobs.stream().anyMatch(mob -> common(mob) != null
                && mob.position().distanceTo(player.get()) <= NEAR) ? NEAR : RANGED;
        for (Mob mob : mobs) {
            if (mob.position().distanceTo(player.get()) <= reach) solidUntil.put(mob.id(), now + SOLID_MS);
        }
    }

    private Species common(Mob mob) {
        if (mob.boss() || mob.spawnedBy().isPresent() || mob.box().isEmpty()) return null;
        Species species = names.get(mob.name());
        return species == null || species.rare() ? null : species;
    }

    /**
     * @param upTo highest rarity that fades
     * @param crowd how many it takes to start; it stops below half of that, so one kill does not make it flicker
     */
    Set<Integer> faded(List<Mob> mobs, String upTo, int crowd, long now) {
        names.begin();
        if (!solidUntil.isEmpty()) solidUntil.values().removeIf(until -> until <= now);
        int highest = SeaCreatureCatalog.RARITIES.indexOf(upTo);
        Set<Integer> ids = new HashSet<>();
        int count = 0;
        for (Mob mob : mobs) {
            Species species = common(mob);
            if (species == null || SeaCreatureCatalog.RARITIES.indexOf(species.rarity()) > highest) continue;
            count++;
            if (!solidUntil.containsKey(mob.id())) ids.add(mob.id());
        }
        crowded = count >= (crowded ? (crowd + 1) / 2 : crowd);
        return crowded ? ids : Set.of();
    }
}
