package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/** Read-only, depth-tested guidance at the two Desert Temple puzzles. */
@RegisterFeature(id = "foraging.desert_temple", islands = {"torrhus_canyon", "foraging_3"})
public final class DesertTemple implements Feature {
    private static final String PREFIX = "foraging.desert_temple.";
    public static final Setting<Boolean> FLOOR = Setting.toggle(PREFIX + "floor", true);
    public static final Setting<Boolean> PROGRESS = Setting.toggle(PREFIX + "progress", true);
    public static final Setting<Boolean> STATUES = Setting.toggle(PREFIX + "statues", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 20, 12, 32);

    public static final ValueKey<String> ORDER = ValueKey.of("foraging.temple_order", String.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("foraging.temple_next", Long.class);
    public static final ValueKey<Long> PRESSED = ValueKey.of("foraging.temple_pressed", Long.class);
    public static final ValueKey<Long> TIES = ValueKey.of("foraging.temple_ties", Long.class);
    public static final ValueKey<Long> OTHER = ValueKey.of("foraging.temple_other_glass", Long.class);
    public static final ValueKey<Boolean> OPEN = ValueKey.of("foraging.temple_open", Boolean.class);

    private static final double LABEL_X = 0.5, LABEL_Y = 0.2, LABEL_Z = 0.7, ARROW_HEAD = 0.4;
    private static final int BLUE = 0xFF7AA2F7, WHITE = 0xFFFFFFFF, DIM = 0x80A9B1D6, NAME = 0xFFC0CAF5;
    private enum Door { UNKNOWN, CLOSED, OPEN }

    private ValuePublisher<String> order;
    private ValuePublisher<Long> next, pressed, ties, other;
    private ValuePublisher<Boolean> open;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private Subscription need, watch;
    private boolean area, atFloor, inRoom;
    private int reach;
    private Door door = Door.UNKNOWN;
    private TempleFloor floor;
    private TemplePress sequence;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        order = context.own(values.publish(ORDER));
        next = context.own(values.publish(NEXT));
        pressed = context.own(values.publish(PRESSED));
        ties = context.own(values.publish(TIES));
        other = context.own(values.publish(OTHER));
        open = context.own(values.publish(OPEN));
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        context.own(this::release);
        context.own(values.observe(SkyblockValues.AREA, ignored -> location()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> serverChanged()));
        context.on(MobsUpdated.class, ignored -> scan());
        context.on(BlockUsed.class, this::use);
        context.own(settings.onChange(RANGE, ignored -> checkPosition()));
        context.own(settings.onChange(FLOOR, ignored -> draw()));
        context.own(settings.onChange(STATUES, ignored -> draw()));
        context.own(settings.onChange(PROGRESS, ignored -> {
            resetPresses();
            publishProgress();
            draw();
        }));
        // Mobs.player() only updates while somebody already holds need().
        context.scheduler().every(5, this::checkPosition);
        location();
    }

    private void location() {
        area = TemplePatterns.AREA.compiled().matcher(values.get(SkyblockValues.AREA).orElse("").strip()).matches();
        if (area) checkPosition();
        else clear();
    }

    private void checkPosition() {
        if (area) position(player.feet().orElse(null));
    }

    private void serverChanged() {
        clear();
        // The area can stay identical across a transfer. Arm the first scan
        // without restoring marks from the previous server's position.
        if (!area) return;
        Vec3 feet = player.feet().orElse(null);
        int range = settings.get(RANGE).intValue();
        if (near(feet, TempleSpots.FLOOR, range) || near(feet, TempleSpots.ROOM, TempleSpots.STATUE_RANGE)) {
            watch(range);
        }
    }

    private static boolean near(Vec3 feet, Vec3 centre, int radius) {
        return feet != null && Math.hypot(feet.x() - centre.x(), feet.z() - centre.z()) <= radius;
    }

    private void position(Vec3 feet) {
        int range = settings.get(RANGE).intValue();
        boolean floorHere = near(feet, TempleSpots.FLOOR, range);
        boolean roomHere = near(feet, TempleSpots.ROOM, TempleSpots.STATUE_RANGE);
        if (!floorHere && !roomHere) {
            clear();
            return;
        }
        watch(range);
        if (atFloor != floorHere || inRoom != roomHere) {
            atFloor = floorHere;
            inRoom = roomHere;
            draw();
        }
    }

    private void watch(int range) {
        if (need == null) need = mobs.need();
        if (watch != null && range == reach) return;
        if (watch != null) watch.close();
        reach = range;
        watch = mobs.watchBlocks(TempleSpots.GLASS.keySet(), reach, TempleSpots.VERTICAL);
    }

    private void release() {
        if (watch != null) watch.close();
        if (need != null) need.close();
        watch = need = null;
    }

    private void clear() {
        if (need == null) return;
        release();
        floor = null;
        sequence = null;
        door = Door.UNKNOWN;
        inRoom = atFloor = false;
        order.clear();
        ties.clear();
        other.clear();
        pressed.clear();
        next.clear();
        open.clear();
        shapes.set(List.of());
    }

    private void scan() {
        if (!area) return;
        Vec3 feet = mobs.player().orElse(null);
        if (feet == null) {
            serverChanged();
            return;
        }
        boolean watching = watch != null;
        position(feet);
        if (!watching || watch == null || !mobs.blocksAvailable()) return;
        var blocks = mobs.blocks();
        var read = TempleFloor.read(blocks, feet, reach, floor);
        boolean changed = false;
        if (read.complete() && read != floor) {
            changed = floor == null || !floor.order().equals(read.order()) || !floor.ties().equals(read.ties())
                    || (sequence != null && sequence.count() > 0);
            floor = read;
            order.set(String.join(",", floor.order()));
            ties.set((long) floor.ties().size());
            other.set(floor.other());
            resetPresses();
        }
        if (TempleFloor.covers(feet, reach, TempleSpots.WHEEL)) {
            boolean glass = blocks.stream().anyMatch(b -> b.holder() == BlockSeen.Holder.PLACED
                    && TempleSpots.WHEEL.equals(b.position()) && TempleSpots.GLASS.containsKey(b.block()));
            if (glass && door != Door.CLOSED) {
                if (door == Door.OPEN) resetPresses();
                door = Door.CLOSED;
                open.set(false);
                changed = true;
            } else if (!glass && read.complete() && door == Door.CLOSED) {
                door = Door.OPEN;
                open.set(true);
                next.clear();
                Long start = sequence == null ? null : sequence.started();
                triggers.fire(Id.of("foraging.temple_open"), start == null ? Map.of()
                        : Map.of("seconds", Math.max(0, clock.millis() - start) / 1000.0));
                changed = true;
            }
        }
        if (changed) {
            publishProgress();
            draw();
        }
    }

    private void resetPresses() {
        sequence = floor == null || !settings.get(PROGRESS) ? null : new TemplePress(floor);
    }

    private void publishProgress() {
        if (sequence == null) pressed.clear();
        else pressed.set((long) sequence.count());
        String colour = sequence == null ? null : sequence.next();
        if (door == Door.OPEN || colour == null) next.clear();
        else next.set(1L + floor.order().indexOf(colour));
    }

    private void use(BlockUsed event) {
        if (!atFloor || door == Door.OPEN || sequence == null) return;
        int before = sequence.count();
        sequence.use(event.position(), event.atMillis()).ifPresent(result -> {
            if (before != sequence.count()) {
                publishProgress();
                draw();
            }
            if (result.wrong()) {
                triggers.fire(Id.of("foraging.temple_wrong"),
                        Map.of("expected", result.expected(), "pressed", result.pressed()));
            } else if (result.done()) {
                triggers.fire(Id.of("foraging.temple_done"), Map.of("presses", (long) sequence.count()));
            }
        });
    }

    private void draw() {
        var marks = new ArrayList<Shape>();
        if (atFloor && settings.get(FLOOR) && door != Door.OPEN && floor != null) {
            String bright = sequence == null ? null : sequence.next();
            for (int i = 0; i < floor.order().size(); i++) {
                String colour = floor.order().get(i);
                int tint = colour.equals(bright) ? BLUE : sequence != null && sequence.pressed(colour) ? DIM : WHITE;
                var point = TempleSpots.BUTTONS.get(colour).add(LABEL_X, LABEL_Y, LABEL_Z);
                marks.add(new Shape.Label(point, floor.label(i), tint, false, false));
            }
        }
        if (inRoom && settings.get(STATUES)) {
            for (var statue : TempleSpots.STATUES) arrow(marks, statue);
        }
        shapes.set(marks);
    }

    private static void arrow(List<Shape> marks, TempleSpots.Statue statue) {
        var from = statue.corner().add(.5, .5, .5);
        var to = statue.target().add(.5, .5, .5);
        double x = Math.signum(to.x() - from.x()) * ARROW_HEAD;
        double z = Math.signum(to.z() - from.z()) * ARROW_HEAD;
        marks.add(new Shape.Line(from, to, WHITE, false));
        marks.add(new Shape.Line(to, to.add(-x + z, 0, -z - x), WHITE, false));
        marks.add(new Shape.Line(to, to.add(-x - z, 0, -z + x), WHITE, false));
        marks.add(new Shape.Label(from.add(0, .8, 0), statue.name(), NAME, false, false));
    }
}
