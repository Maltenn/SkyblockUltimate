package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_snake", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftSnake implements Feature {
    private static final String PREFIX = "world.rift_snake.";
    public static final Setting<Boolean> MARKS = Setting.toggle(PREFIX + "marks", true);
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> SOLO = Setting.toggle(PREFIX + "solo", true);
    public static final Setting<Boolean> CLEARED_LINE = Setting.toggle(PREFIX + "cleared_line", false);
    public static final Setting<Boolean> MOVING_LINE = Setting.toggle(PREFIX + "moving_line", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 8, 32);
    public static final Setting<Long> MAX_SNAKES = Setting.wholeNumber(PREFIX + "max_snakes", 3, 1, 6).onlyIf(MARKS);

    static final ValueKey<Long> COUNT = ValueKey.of("world.snake_count", Long.class);
    static final ValueKey<Long> BLOCKS = ValueKey.of("world.snake_blocks", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.snake_distance", Long.class);
    static final ValueKey<Long> CALM_MS = ValueKey.of("world.snake_calm_ms", Long.class);
    static final ValueKey<String> STATE = ValueKey.of("world.snake_state", String.class);
    static final ValueKey<String> BODY = ValueKey.of("world.snake_body", String.class);
    static final Id CLEARED = Id.of("world.snake_cleared");
    static final Id CALMED = Id.of("world.snake_calmed");
    static final Id MOVING = Id.of("world.snake_moving");

    static final String PUNGI = "FROZEN_WATER_PUNGI";
    private static final Set<String> PICKS = Set.of("SELF_RECURSIVE_PICKAXE", "ANTI_SENTIENT_PICKAXE",
            "EON_PICKAXE", "CHRONO_PICKAXE");

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private InventoryQuery inventory;
    private BlockChanges changes;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private SnakeMarks marks;
    private ValuePublisher<Long> count, blocks, distance, median;
    private ValuePublisher<String> state, body;
    private ValuePublisher<SnakeCard> card;
    private Subscription scan, need, watch, task;
    private SnakeWatch tracker;
    private SnakeAir air;
    private final List<SnakeChain> nearby = new ArrayList<>();
    private boolean pungi, pick, both;
    private int polls;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        inventory = context.service(InventoryQuery.class);
        changes = context.service(BlockChanges.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        air = new SnakeAir(mobs);
        marks = new SnakeMarks(context.own(context.service(WorldShapes.class).add(List.of())));
        context.own(context.service(Hud.class).add(SnakeCard.widget()));
        count = context.own(values.publish(COUNT));
        blocks = context.own(values.publish(BLOCKS));
        distance = context.own(values.publish(DISTANCE));
        median = context.own(values.publish(CALM_MS));
        state = context.own(values.publish(STATE));
        body = context.own(values.publish(BODY));
        card = context.own(values.publish(SnakeCard.KEY));
        context.own(this::release);
        for (var key : List.of(SkyblockValues.AREA, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> configure(context)));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> {
            if (tracker != null) {
                tools();
                refresh();
            }
        }));
        for (var setting : List.of(MARKS, CARD, SOLO, RANGE, MAX_SNAKES))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.on(BlockChanged.class, this::change);
        context.on(BlockMined.class, e -> {
            if (tracker != null) tracker.click(e.position(), e.atMillis(), true);
        });
        context.on(BlockUsed.class, e -> {
            if (tracker != null) tracker.click(e.position(), e.atMillis(), false);
        });
        context.on(MobsUpdated.class, ignored -> {
            if (tracker == null || !mobs.blocksAvailable()) return;
            Vec3 feet = feet();
            if (feet == null) return;
            int before = tracker.snakes.size();
            air.read();
            tracker.scan(mobs.blocks(), feet, clock.millis());
            if (before > 0 || !tracker.snakes.isEmpty()) refresh();
        });
        configure(context);
    }

    private void release() {
        if (task != null) task.close();
        task = null;
        if (watch != null) watch.close();
        if (scan != null) scan.close();
        if (need != null) need.close();
        watch = scan = need = null;
        tracker = null;
        air.follow(null);
        nearby.clear();
        polls = 0;
    }

    private void configure(FeatureContext context) {
        release();
        String area = values.get(SkyblockValues.AREA).orElse("");
        if (area.equals("Living Cave") || area.equals("Living Stillness")) {
            if (changes.available()) {
                tracker = new SnakeWatch();
                watch = changes.watch(Set.copyOf(tracker.ids));
                need = mobs.need();
                scan = mobs.watchBlocks(Set.of(SnakeWatch.LAPIS), SnakeWatch.HORIZONTAL, SnakeWatch.VERTICAL);
                tools();
            }
            task = context.scheduler().every(5, () -> {
                if (changes.available() != (tracker != null)) configure(context);
                else if (tracker != null) {
                    if (++polls % 8 == 0) tools();
                    if (!tracker.snakes.isEmpty()) {
                        tracker.expire(clock.millis(), feet());
                        refresh();
                    }
                }
            });
        }
        refresh();
    }

    private Vec3 feet() { return player.feet().or(mobs::player).orElse(null); }

    private void tools() {
        String held = values.get(SkyblockValues.HELD_ITEM).map(i -> i.id()).orElse("");
        pungi = PUNGI.equals(held);
        pick = PICKS.contains(held);
        both = inventory.contains(i -> PUNGI.equals(i.id())) && inventory.contains(i -> PICKS.contains(i.id()));
    }

    private boolean solo() { return both && settings.get(SOLO); }
    private boolean participating() { return pungi || pick || solo(); }

    private void change(BlockChanged e) {
        if (tracker == null || !changes.available()) return;
        int watched = tracker.ids.size();
        Vec3 feet = feet();
        var update = tracker.change(e, feet);
        if (update == null) return;
        if (tracker.ids.size() != watched) {
            watch.close();
            watch = changes.watch(Set.copyOf(tracker.ids));
        }
        refresh();
        var s = update.snake();
        if (update.cleared() && SnakeChain.distance(e.position(), feet) <= settings.get(RANGE)) {
            long total = Math.max(s.clearedBlocks, s.broken);
            if (participating() && update.own() && settings.get(CLEARED_LINE))
                alerts.asked("Snake cleared · " + total + " " + Plural.of(total, "block"), 3);
            triggers.fire(CLEARED, Map.of("blocks", total, "by_you", update.own()));
        } else if (pick && update.calm() > 0 && !nearby.isEmpty() && nearby.getFirst() == s) {
            if (settings.get(MOVING_LINE)) alerts.urgent("Snake moving", 2);
            triggers.fire(MOVING, Map.of("blocks", (long) s.size(), "calm_ms", update.calm()));
        }
    }

    private static long metres(Vec3 p, Vec3 feet) {
        return Math.max(1, Math.round(SnakeChain.distance(p, feet)));
    }

    private void refresh() {
        nearby.clear();
        Vec3 feet = tracker == null ? null : feet();
        if (feet != null) {
            long range = settings.get(RANGE);
            for (var snake : tracker.snakes)
                if (SnakeChain.distance(snake.head(), feet) <= range) nearby.add(snake);
            nearby.sort(Comparator.comparingDouble(s -> SnakeChain.distance(s.head(), feet)));
            count.set((long) nearby.size());
        } else count.clear();
        air.follow(nearby.isEmpty() ? null : nearby.getFirst());
        long typical = tracker == null ? 0 : tracker.timing.median();
        if (typical > 0) median.set(typical);
        else median.clear();
        if (tracker != null && tracker.body != null) body.set(tracker.body);
        else body.clear();
        long now = clock.millis();
        boolean settled = false;
        if (tracker != null) {
            for (var snake : tracker.snakes)
                if (snake.settle(now) && !nearby.isEmpty() && snake == nearby.getFirst()) settled = true;
        }
        boolean active = !nearby.isEmpty() && participating();
        marks.update(nearby, active && settings.get(MARKS) ? settings.get(MAX_SNAKES) : 0,
                pungi || solo(), pick || solo(), now, typical);
        if (nearby.isEmpty()) {
            state.clear();
            blocks.clear();
            distance.clear();
            card.clear();
            return;
        }
        var s = nearby.getFirst();
        state.set(s.enclosed ? "no_air" : s.state.name().toLowerCase(Locale.ROOT));
        if (s.seenOnly) blocks.clear();
        else blocks.set((long) s.size());
        boolean tail = (pick || (!pungi && solo())) && s.calm();
        long metres = metres(tail ? s.tail() : s.head(), feet);
        distance.set(metres);
        if (active && settings.get(CARD)) {
            var others = new ArrayList<String>();
            for (int i = 1; i < nearby.size(); i++) {
                var other = nearby.get(i);
                String label = other.seenOnly ? "Snake head" : other.label() + " · " + other.size() + " " + Plural.of(other.size(), "block");
                others.add(label + " · " + metres(other.head(), feet) + " m");
            }
            long elapsed = typical > 0 && s.state == SnakeChain.State.CALM ? s.elapsed(now) / 100 * 100 : 0;
            card.set(new SnakeCard(s.state, s.seenOnly ? 0 : s.size(), tail, metres, s.broken,
                    elapsed, tracker.timing.remaining(elapsed), tracker.timing.count(), List.copyOf(others), s.enclosed));
        } else card.clear();
        if (active && settled) triggers.fire(CALMED, Map.of("blocks", (long) s.size(), "distance", metres));
    }
}
