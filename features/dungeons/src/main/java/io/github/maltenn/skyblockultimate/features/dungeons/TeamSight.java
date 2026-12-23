package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamBook.Mate;
import java.util.*;

/**
 * Teammates near you: an outline in their class colour that blocks hide, and the distance to those with a
 * clear line from your eyes. Someone behind a wall gets neither.
 */
final class TeamSight {
    private static final String PLAYER = "minecraft:player";
    private static final double EYES = 1.62;
    /** Whole blocks to each teammate in sight, by name. */
    record Seen(Map<String, Integer> metres) {}
    static final ValueKey<Seen> SEEN = ValueKey.of("dungeon.team_in_sight", Seen.class);

    private final Settings settings;
    private final Mobs mobs;
    private final VisibleBlocks blocks;
    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Seen> seen;
    private final Map<String, Mate> mates = new HashMap<>();
    private Subscription need, bodies;
    private List<Shape> drawn = List.of();
    private Map<String, Integer> metres = Map.of();
    private int reads;

    TeamSight(FeatureContext context) {
        seen = context.own(context.service(Values.class).publish(SEEN));
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        blocks = context.service(VisibleBlocks.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        context.on(MobsUpdated.class, event -> read());
    }

    /** The people to look for. Nobody else is looked up, and nothing is read without them. */
    void look(List<Mate> team) {
        mates.clear();
        for (var mate : team) {
            if (!mate.self() && mate.living()) mates.put(mate.name().toLowerCase(Locale.ROOT), mate);
        }
        boolean wanted = !mates.isEmpty() && (settings.get(Teammates.OUTLINE) || settings.get(Teammates.DISTANCE));
        if (!wanted) release();
        else if (need == null) {
            need = mobs.need();
            bodies = mobs.watchBodies(Set.of(PLAYER));
        }
    }

    private void read() {
        if (need == null) return;
        boolean outline = settings.get(Teammates.OUTLINE);
        // Every second read is enough for a number.
        boolean measure = (++reads & 1) == 0;
        boolean distance = measure && settings.get(Teammates.DISTANCE) && blocks.available();
        var feet = mobs.player().orElse(null);
        var next = new ArrayList<Shape>(4);
        Map<String, Integer> near = Map.of();
        for (var body : mobs.bodies()) {
            if (!body.type().equals(PLAYER) || !body.variant().equals("real")) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            var mate = profile == null ? null : mates.get(profile.name().toLowerCase(Locale.ROOT));
            if (mate == null) continue;
            if (outline && mate.cls().isPresent()) {
                next.add(new Shape.Outline(body.box().grow(.05), 0xFF000000 | mate.cls().get().tint, false, false));
            }
            if (!distance || feet == null) continue;
            var eyes = feet.add(0, EYES, 0);
            if (blocks.pathHit(List.of(eyes, body.position().add(0, EYES, 0))).isPresent()) continue;
            if (near.isEmpty()) near = new HashMap<>();
            near.put(mate.name(), (int) Math.round(feet.distanceTo(body.position())));
        }
        if (!next.equals(drawn)) {
            drawn = List.copyOf(next);
            shapes.set(drawn);
        }
        if (measure && !near.equals(metres)) measured(near);
    }

    private void measured(Map<String, Integer> next) {
        metres = next;
        if (next.isEmpty()) seen.clear();
        else seen.set(new Seen(next));
    }

    private void release() {
        if (need == null) return;
        bodies.close();
        need.close();
        bodies = need = null;
        measured(Map.of());
        if (!drawn.isEmpty()) shapes.set(List.of());
        drawn = List.of();
    }
}
