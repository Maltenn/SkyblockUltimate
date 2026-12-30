package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * No cloud of particles where a boss or miniboss spawns (Marc, 2026-12-30). A slayer boss comes up where the last
 * quest mob died, so the places of the player's hits and kills are quiet, and then the boss itself for its first
 * moments. What it gives off later in the fight may be a warning and stays.
 */
@RegisterFeature(id = "combat.spawn_effects", islands = {"hub", "spiders_den", "combat_1", "crimson_isle",
        "the_park", "foraging_1", "the_end", "combat_3", "the_rift", "rift"})
public final class SpawnEffects implements Feature {
    /**
     * Source for the first three: SkyHanni HideSlayerSpawnParticles.kt. The rest are the other smoke, fire, blast and
     * spell kinds, since nobody has listed what each boss uses. Dust, crits and hearts are left out: cues and hits.
     */
    static final Set<String> KINDS = Set.of("minecraft:enchant", "minecraft:witch", "minecraft:entity_effect",
            "minecraft:effect", "minecraft:instant_effect", "minecraft:portal", "minecraft:reverse_portal",
            "minecraft:explosion", "minecraft:explosion_emitter", "minecraft:poof", "minecraft:cloud",
            "minecraft:smoke", "minecraft:large_smoke", "minecraft:flame", "minecraft:small_flame",
            "minecraft:soul_fire_flame", "minecraft:lava", "minecraft:firework", "minecraft:flash", "minecraft:end_rod");
    static final double KILL_RADIUS = 2.5, BOSS_RADIUS = 5;
    private static final int MOST_KILLS = 8;
    static final long QUIET_MILLIS = 3000;

    /** A kill by bow or ability is told up to a second after the mob is gone. */
    private static final long PLACE_MILLIS = 2000;

    private static final Set<String> MINIBOSSES = minibosses();

    private record Puff(Vec3 at, long until) {}

    private record Place(Vec3 at, long seen) {}

    private Values values;
    private Mobs mobs;
    private InstantSource clock;
    private RenderLimits.Handle limits;
    private final Map<Integer, Place> places = new HashMap<>();
    private final Map<Integer, Puff> kills = new LinkedHashMap<>();
    /** Bosses and minibosses in sight, with the time each came up. */
    private final Map<Integer, Long> bosses = new HashMap<>();
    /** Whoever stands there with the first read was there before the player. */
    private boolean read;
    private Set<Spot> spots = Set.of();

    private static Set<String> minibosses() {
        var names = new HashSet<>(SlayerMinibosses.NAMES);
        for (var kind : AreaMiniboss.values()) names.add(kind.shown);
        for (var boss : CrimsonBoss.values()) names.add(boss.displayName());
        return Set.copyOf(names);
    }

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        places.clear();
        kills.clear();
        bosses.clear();
        read = false;
        spots = Set.of();
        context.own(mobs.need());
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.on(MobsUpdated.class, event -> update());
        context.on(EntityAttacked.class, event -> kill(event.id()));
        context.on(KillCredited.class, event -> kill(event.death().id()));
        context.own(values.observe(SlayerTracker.BOSS, ignored -> show()));
        context.scheduler().every(10, this::show);
    }

    private void update() {
        long now = clock.millis();
        boolean quest = quest();
        if (!quest) places.clear();
        var near = mobs.nearby();
        Set<Integer> here = null;
        for (Mob mob : near) {
            if (quest) places.put(mob.id(), new Place(mob.position(), now));
            if (!mob.boss() && !MINIBOSSES.contains(mob.name())) continue;
            if (here == null) here = new HashSet<>();
            here.add(mob.id());
            bosses.putIfAbsent(mob.id(), read ? now : now - QUIET_MILLIS);
        }
        if (here == null) bosses.clear();
        else bosses.keySet().retainAll(here);
        read = true;
        if (!places.isEmpty()) places.values().removeIf(place -> now - place.seen() > PLACE_MILLIS);
        show();
    }

    private boolean quest() {
        return SlayerAreas.quest(values.get(SlayerTracker.BOSS).orElse(""), values.get(SkyblockValues.ISLAND).orElse("")) != null;
    }

    private void kill(int id) {
        var place = places.get(id);
        if (place == null || !quest()) return;
        kills.remove(id);
        kills.put(id, new Puff(place.at(), clock.millis() + QUIET_MILLIS));
        while (kills.size() > MOST_KILLS) kills.remove(kills.keySet().iterator().next());
        show();
    }

    private void show() {
        if (kills.isEmpty() && bosses.isEmpty() && spots.isEmpty()) return;
        long now = clock.millis();
        kills.values().removeIf(puff -> puff.until() <= now);
        Set<Spot> next = new HashSet<>();
        // While your boss is up, the same kinds near it are its cues.
        if (!kills.isEmpty() && quest() && mobs.ownBoss().isEmpty()) {
            kills.forEach((id, puff) -> {
                var place = places.get(id);
                next.add(new Spot(place == null ? puff.at() : place.at(), KILL_RADIUS, KINDS));
            });
        }
        if (!bosses.isEmpty()) {
            for (Mob mob : mobs.nearby()) {
                Long since = bosses.get(mob.id());
                if (since != null && now - since < QUIET_MILLIS) next.add(new Spot(mob.position(), BOSS_RADIUS, KINDS));
            }
        }
        if (next.equals(spots)) return;
        spots = next;
        limits.set(next.isEmpty() ? Limits.NONE : Limits.of(Local.particles(next)));
    }
}
