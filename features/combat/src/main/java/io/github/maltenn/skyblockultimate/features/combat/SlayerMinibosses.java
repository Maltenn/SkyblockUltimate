package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.MinibossRoster.Quest;
import io.github.maltenn.skyblockultimate.features.combat.MinibossRoster.SlayerKind;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Quest-scoped miniboss alerts and visible outlines. Spawn chat and body reads can arrive in either order. */
@RegisterFeature(id = "combat.slayer_minibosses")
public final class SlayerMinibosses implements Feature {
    private static final String PREFIX = "combat.slayer_minibosses.";
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "box", false);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FF55FFFF")
            .onlyIf("combat.slayer_minibosses.others");
    public static final Setting<String> OWN_COLOR = Setting.color(PREFIX + "own_color", "FF5599FF");
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 4, 64);
    public static final ValueKey<Long> NEAR = ValueKey.of("slayer.minibosses_near", Long.class);
    public static final ValueKey<String> NEAREST = ValueKey.of("slayer.miniboss_nearest", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("slayer.miniboss_distance", Long.class);
    public static final ValueKey<Boolean> OWN = ValueKey.of("slayer.miniboss_own", Boolean.class);

    static final Set<String> NAMES = Arrays.stream(SlayerKind.values())
            .flatMap(kind -> MinibossRoster.names(kind, 5).stream()).collect(Collectors.toUnmodifiableSet());
    static final int MAX = 8;
    private static final long WINDOW_MS = 3000;
    /**
     * The live server says "MINIBOSS! An Atoned Champion spawned!", without "SLAYER". The other two forms are what
     * Skyblocker SlayerMinibossSpawnFilter.java and Skysoft SlayerQuestState.kt read.
     * Source: live recording 2026-12-17; VERIFIED
     */
    static final TextPattern SPAWN = TextPattern.anchored("chat.combat.slayer_miniboss_spawned", "MINI",
            "^\\s*(?:SLAYER )?MINI-?BOSS!? (?:(?:The|An?) )?(?<name>[^:]+?) (?:has )?spawned!\\s*$",
            "MINIBOSS! An Atoned Champion spawned!",
            "SLAYER MINI-BOSS Voidcrazed Maniac has spawned!", "SLAYER MINI-BOSS Revenant Sycophant has spawned!",
            "SLAYER MINIBOSS! The Revenant Sycophant spawned!", "SLAYER MINIBOSS! The Kindleheart Demon spawned!");

    /** How long the tag of a dead one stays, with some room, and how far it can float from where the body was. */
    private static final long TAG_MS = 2000;
    private static final double TAG_BLOCKS = 4;

    private record Body(String name, Vec3 position, long at) {}

    private record Spawn(String name, long at) {}

    private static final class Sighting {
        final long first;
        boolean own;
        boolean announced;
        boolean tagAlert;

        Sighting(long first) {
            this.first = first;
        }
    }

    private final Map<Integer, Sighting> seen = new HashMap<>();
    private final List<Spawn> pending = new ArrayList<>();
    private final Map<Integer, Body> bodies = new HashMap<>();
    private Quest quest;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Mobs mobs;
    private WorldShapes.Handle boxes;
    private ValuePublisher<Long> near;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Boolean> own;

    private CrosshairLine crosshair;

    @Override
    public void activate(FeatureContext context) {
        crosshair = new CrosshairLine(context);
        SlayerSidebar.READING.join(context);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        boxes = context.own(context.service(WorldShapes.class).add(List.of()));
        Values values = context.service(Values.class);
        near = context.own(values.publish(NEAR));
        nearest = context.own(values.publish(NEAREST));
        distance = context.own(values.publish(DISTANCE));
        own = context.own(values.publish(OWN));

        Subscription[] need = {null};
        Runnable refresh = () -> {
            quest = values.get(SlayerTracker.BOSS).flatMap(MinibossRoster::quest)
                    .filter(q -> !MinibossRoster.names(q.kind(), q.tier()).isEmpty()).orElse(null);
            seen.clear();
            bodies.clear();
            pending.clear();
            boxes.set(List.of());
            near.clear();
            nearest.clear();
            distance.clear();
            own.clear();
            if (quest != null && need[0] == null) {
                need[0] = mobs.need();
            } else if (quest == null && need[0] != null) {
                need[0].close();
                need[0] = null;
            }
        };
        refresh.run();
        context.own(values.observe(SlayerTracker.BOSS, ignored -> refresh.run()));
        context.own((Subscription) () -> {
            if (need[0] != null) {
                need[0].close();
            }
        });
        context.on(MobsUpdated.class, event -> update(event.mobs()));
        context.on(MobDied.class, this::died);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SPAWN,
                match -> spawned(match.group("name").strip())));
    }

    private void spawned(String name) {
        if (quest == null || !MinibossRoster.isMiniboss(name, quest)) {
            return;
        }
        long now = clock.millis();
        Sighting loose = null;
        for (Mob mob : mobs.nearby()) {
            Sighting sight = seen.get(mob.id());
            if (sight == null || sight.own || now - sight.first > WINDOW_MS
                    || !name.equalsIgnoreCase(mob.name().strip())) {
                continue;
            }
            if (mob.box().isEmpty()) {
                if (loose == null && sight.tagAlert) {
                    loose = sight;
                }
                continue;
            }
            sight.own = true;
            if (!sight.announced) {
                sight.announced = true;
                announce(name, true);
            }
            update(mobs.nearby());
            return;
        }
        pending.add(new Spawn(name, now));
        if (loose != null) {
            loose.tagAlert = false;
            fireSpawn(name, true);
        } else {
            announce(name, true);
        }
    }

    private void update(List<Mob> nearby) {
        if (quest == null) {
            return;
        }
        long now = clock.millis();
        pending.removeIf(line -> now - line.at() > WINDOW_MS);
        bodies.values().removeIf(body -> now - body.at() > TAG_MS);
        var player = mobs.player();
        long range = settings.get(RANGE);
        boolean others = settings.get(OTHERS);
        boolean draw = settings.get(BOX);
        List<Shape> shapes = new ArrayList<>();
        int ownBoxes = 0;
        long count = 0;
        boolean hasOwn = false;
        Mob closest = null;
        Mob target = null;
        for (Mob mob : nearby) {
            if (!MinibossRoster.isMiniboss(mob.name(), quest)
                    || (player.isPresent() && mob.position().distanceTo(player.get()) > range)) {
                continue;
            }
            // A name tag stays about a second after its body is gone, under an id of its own: that one is dead, not new.
            // It shows its old health for up to 4 ticks more, so where the body was counts too.
            String name = mob.name().strip();
            if (mob.box().isEmpty() && (mob.health().orElse(1) <= 0 || leftOver(name, mob.position()))) continue;
            if (mob.box().isPresent()) bodies.put(mob.id(), new Body(name, mob.position(), now));
            Sighting sight = seen.computeIfAbsent(mob.id(), id -> new Sighting(now));
            if (mob.box().isEmpty()) {
                // Preserve the original one-time alert for a standalone tag with no attributable body.
                if (!sight.announced && pending.stream().noneMatch(line -> line.name().equalsIgnoreCase(name))) {
                    sight.tagAlert = true;
                    alert(name);
                }
                sight.announced = true;
                continue;
            }
            if (!sight.own && now - sight.first <= WINDOW_MS) {
                for (var lines = pending.iterator(); lines.hasNext();) {
                    if (lines.next().name().equalsIgnoreCase(name)) {
                        lines.remove();
                        sight.own = true;
                        sight.announced = true;
                        break;
                    }
                }
            }
            if (!sight.own && !others) {
                continue;
            }
            if (!sight.announced) {
                sight.announced = true;
                announce(name, sight.own);
            }
            count++;
            if (closest == null) {
                closest = mob;
            }
            // Nearest first, but your own before anybody else's.
            if (target == null || sight.own && !hasOwn) target = mob;
            hasOwn |= sight.own;
            // Stable partition of the nearest-first read, evicting the farthest other if full.
            if (draw && (sight.own ? ownBoxes : shapes.size()) < MAX) {
                if (shapes.size() == MAX) {
                    shapes.removeLast();
                }
                var key = sight.own ? OWN_COLOR : COLOR;
                int color = ColorCode.of(settings.get(key), key);
                shapes.add(sight.own ? ownBoxes++ : shapes.size(),
                        new Shape.Outline(mob.box().get().grow(0.1), color, false, false));
            }
        }
        // Your boss has its own line, and one at a time is enough.
        if (target != null && settings.get(LINE) && mobs.ownBoss().isEmpty()) {
            crosshair.add(shapes, target.box().get(),
                    ColorCode.of(settings.get(hasOwn ? OWN_COLOR : COLOR), hasOwn ? OWN_COLOR : COLOR));
        }
        boxes.set(shapes);
        near.set(count);
        own.set(hasOwn);
        if (closest == null) {
            nearest.clear();
        } else {
            nearest.set(closest.name().strip());
        }
        if (closest != null && player.isPresent()) {
            distance.set(Math.round(closest.position().distanceTo(player.get())));
        } else {
            distance.clear();
        }
    }

    private boolean leftOver(String name, Vec3 tag) {
        for (Body body : bodies.values()) {
            if (body.name().equalsIgnoreCase(name) && body.position().distanceTo(tag) <= TAG_BLOCKS) return true;
        }
        return false;
    }

    private void alert(String name) {
        if (settings.get(TITLE)) {
            alerts.title(name, 2);
        } else {
            alerts.line(name, 3);
        }
        if (settings.get(SOUND)) {
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void announce(String name, boolean mine) {
        alert(name);
        fireSpawn(name, mine);
    }

    private void fireSpawn(String name, boolean mine) {
        triggers.fire(Id.of("slayer.miniboss"), Map.of("name", name, "type", quest.kind().name().toLowerCase(Locale.ROOT),
                "tier", (long) quest.tier(), "own", mine));
    }

    private void died(MobDied death) {
        Sighting sight = seen.remove(death.id());
        if (sight != null && (sight.own || settings.get(OTHERS))) {
            triggers.fire(Id.of("slayer.miniboss_killed"), Map.of("name", death.name(),
                    "type", quest.kind().name().toLowerCase(Locale.ROOT), "own", sight.own,
                    "seconds_alive", Math.max(0, clock.millis() - sight.first) / 1000));
        }
    }
}
