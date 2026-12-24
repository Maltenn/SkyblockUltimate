package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.TerracottaSpots.*;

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

/** Read-only turn labels for the Forest Temple floor. */
@RegisterFeature(id = "foraging.terracotta", islands = {"foraging_2", "galatea"})
public final class Terracotta implements Feature {
    public static final Setting<Boolean> LABELS = Setting.toggle("foraging.terracotta.labels", true);
    public static final Setting<Boolean> REVERSE = Setting.toggle("foraging.terracotta.reverse", false);
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.terracotta_left", Long.class);
    public static final ValueKey<Long> CLICKS = ValueKey.of("foraging.terracotta_clicks", Long.class);
    public static final ValueKey<Boolean> SOLVED = ValueKey.of("foraging.terracotta_solved", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("foraging.terracotta_available", Boolean.class);
    private static final Id DONE = Id.of("foraging.terracotta_done");
    private static final int BLUE = 0xFF7AA2F7, WHITE = 0xFFFFFFFF;

    private final int[] current = new int[2 * PAIRS], previous = new int[2 * PAIRS];
    private ValuePublisher<Long> left, clicks;
    private ValuePublisher<Boolean> solved, available;
    private Mobs mobs;
    private PlayerPosition player;
    private Settings settings;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private Subscription need, watch;
    private TerracottaBoard board;
    private Boolean readable;
    private Long started;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        left = context.own(values.publish(LEFT));
        clicks = context.own(values.publish(CLICKS));
        solved = context.own(values.publish(SOLVED));
        available = context.own(values.publish(AVAILABLE));
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::leave);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            leave();
            checkPosition();
        }));
        context.on(MobsUpdated.class, ignored -> scan());
        context.own(settings.onChange(LABELS, ignored -> draw()));
        context.own(settings.onChange(REVERSE, reverse -> {
            if (board != null) {
                board = new TerracottaBoard(previous, reverse);
                draw();
            }
        }));
        context.scheduler().every(10, this::checkPosition);
        checkPosition();
    }

    private static boolean near(Vec3 feet) {
        if (feet == null || Math.abs(feet.y() - CENTRE.y()) > VERTICAL + 4) return false;
        double dx = feet.x() - CENTRE.x(), dz = feet.z() - CENTRE.z();
        return dx * dx + dz * dz <= REACH * REACH;
    }

    private void checkPosition() {
        if (!near(player.feet().orElse(null))) {
            leave();
            return;
        }
        if (watch == null) {
            need = mobs.need();
            watch = mobs.watchBlocks(Set.of(BLOCK), REACH, VERTICAL);
        }
        checkAvailability();
    }

    private void checkAvailability() {
        boolean canRead = mobs.blocksAvailable() && mobs.blockFacingAvailable();
        if (readable != null && readable == canRead) return;
        readable = canRead;
        available.set(canRead);
        if (!canRead) reset();
    }

    private void leave() {
        if (need == null) return;
        if (watch != null) watch.close();
        need.close();
        watch = need = null;
        readable = null;
        available.clear();
        reset();
    }

    private void reset() {
        started = null;
        board = null;
        clearProgress();
        shapes.set(List.of());
    }

    private void clearProgress() {
        left.clear();
        clicks.clear();
        solved.clear();
    }

    private void scan() {
        if (watch == null) return;
        // A session reset can clear the entity snapshot after the server observer ran.
        Vec3 feet = mobs.player().orElse(null);
        if (feet == null) {
            leave();
            checkPosition();
            return;
        }
        if (!near(feet)) {
            leave();
            return;
        }
        checkAvailability();
        if (!readable) return;
        Arrays.fill(current, -1);
        var rows = mobs.blocks();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (row.holder() != BlockSeen.Holder.PLACED || !BLOCK.equals(row.block())) continue;
            Integer slot = SLOTS.get(row.position());
            if (slot == null) continue;
            current[slot] = switch (mobs.blockFacing(row.position()).orElse("")) {
                case "north" -> 0;
                case "east" -> 1;
                case "south" -> 2;
                case "west" -> 3;
                default -> -1;
            };
        }
        if (board != null && Arrays.equals(current, previous)) return;
        System.arraycopy(current, 0, previous, 0, current.length);
        var before = board;
        board = new TerracottaBoard(previous, settings.get(REVERSE));
        draw();
        boolean known = before != null && before.complete();
        if (!board.complete()) {
            if (known) clearProgress();
            return;
        }
        if (!known || before.left() != board.left()) left.set((long) board.left());
        if (!known || before.clicks() != board.clicks()) clicks.set((long) board.clicks());
        if (!known || before.solved() != board.solved()) solved.set(board.solved());
        // Only complete reads establish a baseline or finish a run.
        if (!board.solved()) {
            if (started == null) started = clock.millis();
        } else if (started != null) {
            double seconds = Math.max(0, clock.millis() - started) / 1000.0;
            started = null;
            triggers.fire(DONE, Map.of("seconds", seconds));
        }
    }

    private void draw() {
        if (board == null) return;
        var labels = new ArrayList<Shape>();
        if (settings.get(LABELS)) {
            for (int i = 0; i < PAIRS; i++) {
                int turns = board.turns(i);
                if (turns == 0) continue;
                String text = turns < 0 ? "Left ×1" : turns == 2 ? "Right ×2" : "Right ×1";
                labels.add(new Shape.Label(floor(i).add(.5, 1.2, .5), text,
                        turns < 0 ? WHITE : BLUE, false, false));
            }
        }
        shapes.set(labels);
    }
}
