package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Outlines vermin while the vacuum is in the hand. Hidden behind walls like the vermin themselves. Flies and spiders are
 * heads on armour stands, silverfish the real mob with 8 health (SkyHanni VerminHighlighter.kt).
 *
 * <p>The skins are from SkyHanni-REPO (https://github.com/SkyHanniStudios/SkyHanni-REPO), constants/Skulls.json, commit
 * cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9, MIT License, Copyright (c) 2022 hannibal2; full notice in
 * data/world/vermin_skins.LICENSE.txt. Changed: two entries, decoded from base64 to the hash. Not checked live by us.
 */
final class VerminMarks {
    static final String VACUUM = "TURBOMAX_VACUUM", SILVERFISH = "minecraft:silverfish";
    static final String FLY = "7eefcb90c1030cbaff62790e690158fd18639cca5fe1f72442bd9efd5aaf422a";
    static final String SPIDER = "8fdf62d4e03ca594c8cd21dd175327f1cf77c4bc057a0959603d83a68ba27008";
    static final ValueKey<Long> NEAR = ValueKey.of("world.vermin_near", Long.class);
    static final int COLOR = 0x7058C4FF, NEAREST = 0xC058C4FF;
    private static final int RANGE = 24, HEALTH = 8;
    /** The middle of a stand's head: as a part of its height, or where that is unknown above its feet, as for larvas. */
    private static final double PART = .86, LIFT = 1.4;

    private record Found(Box box, double distance) {}

    private final Mobs mobs;
    private final Settings settings;
    private final Values values;
    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Long> near;
    private Subscription reads;
    private List<Shape> drawn = List.of();

    VerminMarks(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        near = context.own(values.publish(NEAR));
        context.own((Subscription) this::stop);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> update()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> update()));
        context.own(settings.onChange(RiftVermin.OUTLINE, ignored -> update()));
        context.on(MobsUpdated.class, ignored -> read());
        update();
    }

    private void update() {
        boolean wanted = settings.get(RiftVermin.OUTLINE)
                && values.get(SkyblockValues.HELD_ITEM).filter(item -> item.id().equals(VACUUM)).isPresent()
                && VerminPatterns.AREA.compiled().matcher(values.get(SkyblockValues.AREA).orElse("")).matches();
        if (!wanted) stop();
        else if (reads == null) {
            var need = mobs.need();
            var bodies = mobs.watchBodies(Set.of(SILVERFISH));
            reads = () -> {
                bodies.close();
                need.close();
            };
        }
    }

    private void stop() {
        if (reads == null) return;
        reads.close();
        reads = null;
        near.clear();
        draw(List.of());
    }

    private void read() {
        if (reads == null) return;
        Vec3 feet = mobs.player().orElse(null);
        var found = new ArrayList<Found>();
        if (feet != null) {
            for (var head : mobs.heads())
                if (head.texture().equals(FLY) || head.texture().equals(SPIDER))
                    add(found, Box.around(head.position().add(0, mobs.headBox(head.id())
                            .map(b -> (b.max().y() - b.min().y()) * PART - .35).orElse(LIFT), 0), .7, .7), feet);
            for (var body : mobs.bodies())
                if (body.type().equals(SILVERFISH) && body.maxHealth().orElse(0) == HEALTH) add(found, body.box(), feet);
        }
        found.sort(Comparator.comparingDouble(Found::distance));
        near.set((long) found.size());
        var marks = new ArrayList<Shape>();
        for (var one : found) marks.add(new Shape.Outline(one.box, marks.isEmpty() ? NEAREST : COLOR, false, false));
        draw(marks);
    }

    private static void add(List<Found> found, Box box, Vec3 feet) {
        double distance = box.center().distanceTo(feet);
        if (distance <= RANGE) found.add(new Found(box, distance));
    }

    private void draw(List<Shape> marks) {
        if (marks.equals(drawn)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }
}
