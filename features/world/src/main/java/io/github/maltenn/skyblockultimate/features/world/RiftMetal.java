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
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * SkyHanni RiftApi.kt identifies Living Cave and Living Stillness. Block assumptions from
 * LivingCaveLivingMetalHelper.kt (minecraft:lapis_ore) and LivingCaveDefenseBlocks.kt
 * (minecraft:air to minecraft:diamond_block or glass, here all 16 minecraft:*_stained_glass
 * colours). Block changes and hurt NPC ownership await a recording. No title or profile names.
 */
@RegisterFeature(id = "world.rift_metal", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftMetal implements Feature {
    private static final String PREFIX = "world.rift_metal.";
    public static final Setting<Boolean> METAL = Setting.toggle(PREFIX + "metal", true);
    public static final Setting<Boolean> DEFENSE = Setting.toggle(PREFIX + "defense", true);
    public static final Setting<Boolean> OWNER_LINE = Setting.toggle(PREFIX + "owner_line", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 16, 6, 32);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(PREFIX + "max_marks", 8, 1, 16);
    public static final Setting<Long> SHOW_SECONDS = Setting.wholeNumber(PREFIX + "show_seconds", 4, 1, 15);

    static final ValueKey<Long> DEFENSE_BLOCKS = ValueKey.of("world.defense_blocks", Long.class);
    static final ValueKey<Double> DEFENSE_DISTANCE = ValueKey.of("world.defense_distance", Double.class);
    static final ValueKey<Long> METAL_MOVES = ValueKey.of("world.metal_moves", Long.class);
    static final Id DEFENSE_BLOCK = Id.of("world.defense_block");
    static final Id METAL_MOVED = Id.of("world.metal_moved");

    private static final int MOVE_COLOR = 0xC055D8F0, DEFENSE_COLOR = 0xC06C8CFF;
    private static final int NEAREST = 0xFF6C8CFF, WHITE = 0xFFFFFFFF;

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private BlockChanges changes;
    private InstantSource clock;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> blocks, moves;
    private ValuePublisher<Double> distance;
    private final List<Subscription> watches = new ArrayList<>();
    private LivingMetalWatch metal;
    private DefenseBlockWatch defense;
    private long seen;
    private List<LivingMetalWatch.Move> drawnMoves = List.of();
    private List<DefenseBlockWatch.Mark> drawnMarks = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        changes = context.service(BlockChanges.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        blocks = context.own(values.publish(DEFENSE_BLOCKS));
        distance = context.own(values.publish(DEFENSE_DISTANCE));
        moves = context.own(values.publish(METAL_MOVES));
        context.own(this::release);
        for (var key : List.of(SkyblockValues.AREA, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> configure(context, true)));
        for (var setting : List.of(METAL, DEFENSE))
            context.own(settings.onChange(setting, ignored -> configure(context, false)));
        for (var setting : List.of(OWNER_LINE, RANGE, MAX_MARKS, SHOW_SECONDS))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.on(BlockChanged.class, this::change);
        context.on(MobsUpdated.class, ignored -> {
            if (defense != null && !defense.empty()) refresh();
        });
        configure(context, true);
    }

    private void release() {
        watches.forEach(Subscription::close);
        watches.clear();
    }

    private void configure(FeatureContext context, boolean reset) {
        release();
        if (reset) {
            metal = null;
            defense = null;
        }
        String area = values.get(SkyblockValues.AREA).orElse("");
        boolean cave = area.equals("Living Cave");
        Set<String> ids = new HashSet<>();
        if (changes.available() && (cave || area.equals("Living Stillness")) && settings.get(METAL)) {
            if (metal == null) metal = new LivingMetalWatch();
            ids.add(LivingMetalWatch.LAPIS);
        } else metal = null;
        if (reset || metal == null) {
            seen = 0;
            moves.clear();
        }
        if (changes.available() && cave && settings.get(DEFENSE)) {
            if (defense == null) defense = new DefenseBlockWatch();
            ids.addAll(DefenseBlockWatch.IDS);
            watches.add(mobs.need());
            watches.add(mobs.watchBodies(Set.of("minecraft:player")));
        } else defense = null;
        if (!ids.isEmpty()) {
            watches.add(changes.watch(Set.copyOf(ids)));
            watches.add(context.scheduler().every(5, () -> {
                if (!changes.available()) configure(context, true);
                else if ((metal != null && !metal.empty()) || (defense != null && !defense.empty())) refresh();
            }));
        }
        refresh();
    }

    private Vec3 feet() {
        return player.feet().or(mobs::player).orElse(null);
    }

    private void change(BlockChanged event) {
        if (watches.isEmpty() || !changes.available()) return;
        boolean ore = LivingMetalWatch.LAPIS.equals(event.from()) || LivingMetalWatch.LAPIS.equals(event.to());
        boolean block = DefenseBlockWatch.IDS.contains(event.from()) || DefenseBlockWatch.IDS.contains(event.to());
        if (!(ore && metal != null || block && defense != null)) return;
        Vec3 feet = feet();
        long range = settings.get(RANGE);
        var move = ore && metal != null ? metal.change(event, feet, range) : null;
        boolean added = block && defense != null && defense.change(event, feet, range);
        if (move != null) moves.set(++seen);
        refresh();
        if (move != null)
            triggers.fire(METAL_MOVED, Map.of("distance", tenth(LivingMetalWatch.distance(move.to(), feet))));
        if (added && drawnMarks.stream().anyMatch(m -> m.corner().equals(event.position())))
            triggers.fire(DEFENSE_BLOCK, Map.of("count", (long) drawnMarks.size()));
    }

    private static double tenth(double d) { return Math.round(d * 10) / 10.0; }

    private void refresh() {
        Vec3 feet = watches.isEmpty() ? null : feet();
        long now = clock.millis();
        long range = settings.get(RANGE);
        List<LivingMetalWatch.Move> active = metal == null || feet == null ? List.of()
                : metal.active(now, settings.get(SHOW_SECONDS), feet, range);
        List<DefenseBlockWatch.Mark> marks = defense == null || feet == null || defense.empty() ? List.of()
                : defense.marks(now, feet, range, settings.get(MAX_MARKS),
                        settings.get(OWNER_LINE) ? mobs.bodies() : List.of());
        if (marks.isEmpty()) {
            blocks.clear();
            distance.clear();
        } else {
            blocks.set((long) marks.size());
            distance.set(tenth(marks.getFirst().distance()));
        }
        if (active.equals(drawnMoves) && sameTargets(marks)) return;
        drawnMoves = active;
        drawnMarks = marks;
        List<Shape> result = new ArrayList<>();
        for (var move : active) {
            Box box = block(move.to());
            result.add(new Shape.Outline(box, MOVE_COLOR, false, false));
            result.add(new Shape.Line(block(move.from()).center(), box.center(), MOVE_COLOR, false));
        }
        for (var mark : marks) {
            Box box = block(mark.corner());
            int color = mark == marks.getFirst() ? NEAREST : DEFENSE_COLOR;
            result.add(new Shape.Outline(box, color, false, false));
            result.add(new Shape.Label(box.center().add(0, .8, 0), "Break", WHITE, false, false));
            if (mark.owner() != null)
                result.add(new Shape.Line(mark.owner().center(), box.center(), DEFENSE_COLOR, false));
        }
        shapes.set(result);
    }

    // Walking changes the distance value independently of the retained geometry.
    private boolean sameTargets(List<DefenseBlockWatch.Mark> marks) {
        if (marks.size() != drawnMarks.size()) return false;
        for (int i = 0; i < marks.size(); i++) {
            var a = marks.get(i);
            var b = drawnMarks.get(i);
            if (!a.corner().equals(b.corner()) || !java.util.Objects.equals(a.owner(), b.owner())) return false;
        }
        return true;
    }

    private static Box block(Vec3 corner) { return new Box(corner, corner.add(1, 1, 1)); }
}
