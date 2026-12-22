package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Marks the Blobbercysts of the Bacte fight. Name from SkyHanni BlobbercystsHighlight.kt and Skyblocker
 * RiftGlowAdder.java, area from SkyHanni. They are NPCs drawn as players, so no name tag tells them apart.
 */
@RegisterFeature(id = "world.rift_blobbercysts", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftBlobbercysts implements Feature {
    private static final String PREFIX = "world.rift_blobbercysts.";
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 48);

    static final ValueKey<Long> COUNT = ValueKey.of("world.blobbercysts", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.blobbercyst_distance", Double.class);
    static final Id APPEARED = Id.of("world.blobbercysts_appeared");
    static final Id CLEARED = Id.of("world.blobbercysts_cleared");

    static final String AREA = "Colosseum", AROUND = "Around Colosseum", NAME = "Blobbercyst";
    private static final int COLOR = 0x90FF6B7A, NEAREST = 0xFFFF6B7A, WHITE = 0xFFFFFFFF;
    /** Two reads without any before the group counts as gone. */
    private static final int MISSES = 2;

    private Mobs mobs;
    private Settings settings;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> count;
    private ValuePublisher<Double> distance;
    private Triggers triggers;
    private Subscription need, watch;
    private int most, missed;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        count = context.own(values.publish(COUNT));
        distance = context.own(values.publish(DISTANCE));
        context.own((Subscription) this::stop);
        context.own(values.observe(SkyblockValues.AREA, area -> area(area.orElse(""))));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        for (var setting : List.of(LABEL, RANGE)) context.own(settings.onChange(setting, ignored -> read()));
        context.on(MobsUpdated.class, ignored -> read());
        area(values.get(SkyblockValues.AREA).orElse(""));
    }

    private void area(String name) {
        if (!AREA.equals(name) && !AROUND.equals(name)) {
            stop();
        } else if (need == null) {
            need = mobs.need();
            watch = mobs.watchBodies(java.util.Set.of("minecraft:player"));
        }
    }

    private void stop() {
        if (need != null) {
            watch.close();
            need.close();
        }
        need = watch = null;
        clear();
    }

    private void clear() {
        most = missed = 0;
        shapes.set(List.of());
        count.clear();
        distance.clear();
    }

    private void read() {
        Vec3 feet = need == null ? null : mobs.player().orElse(null);
        if (feet == null) return;
        var found = new ArrayList<BodySeen>();
        long range = settings.get(RANGE);
        for (var body : mobs.bodies()) {
            if ("npc".equals(body.variant()) && body.position().distanceTo(feet) <= range
                    && mobs.npcName(body.id()).filter(NAME::equals).isPresent()) found.add(body);
        }
        if (found.isEmpty()) {
            if (most == 0) return;
            shapes.set(List.of());
            if (++missed < MISSES) return;
            long killed = most;
            clear();
            triggers.fire(CLEARED, Map.of("count", killed));
            return;
        }
        missed = 0;
        boolean first = most == 0;
        most = Math.max(most, found.size());
        double metres = Math.round(found.getFirst().position().distanceTo(feet) * 10) / 10.0;
        count.set((long) found.size());
        distance.set(metres);
        draw(found);
        if (first) triggers.fire(APPEARED, Map.of("count", (long) found.size()));
    }

    /** Bodies come nearest first. */
    private void draw(List<BodySeen> found) {
        var next = new ArrayList<Shape>();
        for (var body : found)
            next.add(new Shape.Outline(body.box(), next.isEmpty() ? NEAREST : COLOR, false, false));
        if (settings.get(LABEL)) {
            var box = found.getFirst().box();
            String text = found.size() == 1 ? NAME : NAME + " · " + found.size() + " left";
            next.add(new Shape.Label(new Vec3(box.center().x(), box.max().y() + .5, box.center().z()), text, WHITE,
                    false, false));
        }
        shapes.set(next);
    }
}
