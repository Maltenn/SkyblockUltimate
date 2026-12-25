package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Less clutter while farming towards a slayer boss: names of unhurt quest mobs, and the puffs around kills. */
@RegisterFeature(id = "combat.quest_cleanup", islands = {"hub", "spiders_den", "combat_1", "crimson_isle",
        "the_park", "foraging_1", "the_end", "combat_3", "the_rift", "rift"}, enabledByDefault = false)
public final class SlayerQuestCleanup implements Feature {
    private static final String PREFIX = "combat.quest_cleanup.";
    public static final Setting<Boolean> FULL_NAMES = Setting.toggle(PREFIX + "full_names", true);
    public static final Setting<Boolean> SPAWN_PUFFS = Setting.toggle(PREFIX + "spawn_puffs", true);

    /** Source: SkyHanni HideSlayerSpawnParticles.kt names these three kinds. */
    static final Set<String> PUFFS = Set.of("minecraft:enchant", "minecraft:witch", "minecraft:entity_effect");
    private static final double PUFF_RADIUS = 2.5;
    private static final int MOST_PUFFS = 8;
    private static final long PUFF_MILLIS = 3000;

    /** A kill by bow or ability is told up to a second after the mob is gone. */
    private static final long PLACE_MILLIS = 2000;

    private record Puff(Vec3 at, long until) {}

    private record Place(Vec3 at, long seen) {}

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private MobLines lines;
    private NameTagText.Handle tags;
    private RenderLimits.Handle limits;
    private Map<Integer, String> hidden = Map.of();
    private final Map<Integer, Place> places = new HashMap<>();
    private final Map<Integer, Puff> puffs = new LinkedHashMap<>();
    private Set<Spot> spots = Set.of();
    private final Map<String, Boolean> known = new HashMap<>();
    private SlayerLevels knownFor;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        lines = new MobLines(context.service(Trackers.class).tracker(Id.of("slayer_mobs"))::label);
        hidden = Map.of();
        places.clear();
        known.clear();
        puffs.clear();
        spots = Set.of();
        context.own(mobs.need());
        tags = context.own(context.service(NameTagText.class).add(context.featureId(), tag -> MobTags.hide(hidden, tag)));
        limits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.on(MobsUpdated.class, event -> update());
        context.on(EntityAttacked.class, event -> puff(event.id()));
        context.on(KillCredited.class, event -> {
            // Your own kills teach which mobs count for a quest.
            known.clear();
            puff(event.death().id());
        });
        context.own(values.observe(SlayerTracker.BOSS, ignored -> update()));
        context.own(settings.onChange(FULL_NAMES, ignored -> update()));
        context.own(settings.onChange(SPAWN_PUFFS, ignored -> update()));
        context.scheduler().every(10, this::puffs);
        update();
    }

    private SlayerLevels quest() {
        var tier = SlayerLevels.Tier.parse(values.get(SlayerTracker.BOSS).orElse(""));
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        return tier != null && !SlayerAreas.ignored(island) && SlayerAreas.island(island).contains(tier.line())
                ? tier.line() : null;
    }

    private void update() {
        var quest = quest();
        var near = mobs.nearby();
        long now = clock.millis();
        if (quest == null) places.clear();
        else for (Mob mob : near) places.put(mob.id(), new Place(mob.position(), now));
        places.values().removeIf(place -> now - place.seen() > PLACE_MILLIS);
        names(quest, near);
        puffs();
    }

    private void names(SlayerLevels quest, List<Mob> near) {
        Map<Integer, String> next = Map.of();
        if (quest != null && settings.get(FULL_NAMES)) {
            int aimed = MobTags.aimed(player, near);
            next = MobTags.of(near, mobs.nameTags(), mob -> mob.id() != aimed && unhurt(mob)
                    && ofQuest(quest, mob.name()));
        }
        if (next.equals(hidden)) return;
        hidden = next;
        tags.refresh();
    }

    /** A crowd has few names, and reading one is the costly part: each is read once until a kill teaches more. */
    private boolean ofQuest(SlayerLevels quest, String name) {
        if (quest != knownFor || known.size() > 256) {
            known.clear();
            knownFor = quest;
        }
        Boolean is = known.get(name);
        if (is == null) {
            is = lines.lines(name).contains(quest);
            known.put(name, is);
        }
        return is;
    }

    private static boolean unhurt(Mob mob) {
        return !mob.boss() && mob.spawnedBy().isEmpty() && mob.health().isPresent() && mob.maxHealth().isPresent()
                && mob.health().getAsLong() == mob.maxHealth().getAsLong();
    }

    private void puff(int id) {
        var place = places.get(id);
        if (place == null || quest() == null) return;
        puffs.remove(id);
        puffs.put(id, new Puff(place.at(), clock.millis() + PUFF_MILLIS));
        while (puffs.size() > MOST_PUFFS) puffs.remove(puffs.keySet().iterator().next());
        puffs();
    }

    /** The boss uses the same particles as cues, so none are hidden while yours is up. */
    private void puffs() {
        long now = clock.millis();
        puffs.values().removeIf(puff -> puff.until() <= now);
        Set<Spot> next = new HashSet<>();
        if (settings.get(SPAWN_PUFFS) && quest() != null && mobs.ownBoss().isEmpty()) {
            puffs.forEach((id, puff) -> {
                var place = places.get(id);
                next.add(new Spot(place == null ? puff.at() : place.at(), PUFF_RADIUS, PUFFS));
            });
        }
        if (next.equals(spots)) return;
        spots = next;
        limits.set(next.isEmpty() ? Limits.NONE : Limits.of(Local.particles(next)));
    }
}
