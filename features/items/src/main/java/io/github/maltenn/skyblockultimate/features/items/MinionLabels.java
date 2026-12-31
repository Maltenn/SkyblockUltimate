package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MinionChatPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.items.PlacedMinion.Beside;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Remembers each minion of the player's own island that was opened, and writes over it when it is full. */
final class MinionLabels {
    static final Setting<Boolean> SHOW = MinionStorage.LABELS;
    private static final String SAVED = "placed";
    private static final int LIMIT = 64;
    /** Not opened for this long, it says nothing about today. */
    private static final long FORGET = 30L * 86_400_000;
    /** In a co-op somebody else may have emptied it by then. */
    private static final long SHARED = 86_400_000;
    /** From the click to its menu, and from closing the menu to the chat line about it. */
    private static final long CLICK = 5_000;
    /** This close every stand is loaded, so a missing one is gone. */
    private static final double CLOSE = 12;
    private static final long GONE = 5_000;
    private static final double SAME = .6, ABOVE = 1.65;

    /** What is remembered on this profile, for {@link #chests}. */
    static String saved(Tracker tracker) { return tracker.label(SAVED).orElse(""); }

    /**
     * Chest slots by the minion's name, from every one that was opened. The smallest counts where they differ, so that
     * it is true for all of them. One whose chest nobody looked into says nothing.
     */
    static Map<String, Integer> chests(String saved) {
        var slots = new HashMap<String, Integer>();
        saved.lines().forEach(line -> PlacedMinion.decode(line).filter(minion -> !minion.chest().unread())
                .ifPresent(minion -> slots.merge(minion.name(), minion.chest().exists() ? minion.chest().slots() : 0, Math::min)));
        return slots;
    }

    private final FeatureContext context;
    private final Settings settings;
    private final Values values;
    private final Tracker tracker;
    private final InstantSource clock;
    private final PlayerPosition player;
    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private final Map<Vec3, PlacedMinion> placed = new LinkedHashMap<>();
    private final Map<Vec3, Long> missing = new HashMap<>();
    private EntityUsed click;
    /** The minion whose menu is open, or was until {@link #leftAt}. */
    private EntityUsed current;
    private long leftAt;
    private boolean open, identified, dirty;
    private Subscription timer, need;
    private List<Shape> drawn = List.of();

    MinionLabels(FeatureContext context, Tracker tracker) {
        this.context = context;
        this.tracker = tracker;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        for (Setting<?> setting : List.of(SHOW, MinionStorage.LABEL_NAME, MinionStorage.LABEL_RANGE)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> update()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            click = current = null;
            update();
        }));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> update()));
        context.on(EntityUsed.class, use -> click = use);
        // A left click opens the menu too, but does not say what stands beside the minion.
        context.on(EntityAttacked.class, ignored -> click = null);
        context.on(MobsUpdated.class, ignored -> look());
        context.own(context.service(ChatPatterns.class).on(context.featureId(), MinionChatPatterns.PICKED_UP, ignored -> {
            if (current == null || !open && clock.millis() - leftAt > CLICK) return;
            if (placed.remove(place(current)) != null) dirty = true;
            current = null;
            save();
            update();
        }));
        context.own(() -> {
            save();
            stop();
        });
    }

    private boolean home() {
        return identified && IslandChests.home(values);
    }

    /** The opened minions, by what is known of them now. Without a hopper only: that one never stops. */
    record Fullness(long known, long full, long nextAt) {}

    /** A chest nobody looked into may have room, so such a minion does not count as full. */
    Fullness fullness() {
        long now = clock.millis(), known = 0, full = 0, next = 0;
        long most = values.get(SkyblockValues.COOP).orElse(false) ? SHARED : FORGET;
        for (var minion : placed.values()) {
            long at = minion.allFullAt();
            if (at == 0 || minion.coins() != PlacedMinion.NONE || minion.chest().unread()
                    || now - minion.readAt() > most) continue;
            known++;
            if (at <= now) full++;
            else if (next == 0 || at < next) next = at;
        }
        return new Fullness(known, full, next);
    }

    /** The saved minions of this profile, or none while it is not known. */
    void profile(boolean known) {
        // The tracker belongs to the next profile already.
        dirty = false;
        identified = known;
        placed.clear();
        missing.clear();
        if (known) tracker.label(SAVED).orElse("").lines().limit(LIMIT)
                .forEach(line -> PlacedMinion.decode(line).ifPresent(m -> placed.put(m.feet(), m)));
        update();
    }

    /** @param follows whether another menu was open just before, as on the way back from one of its own pages */
    void opened(boolean follows) {
        boolean same = follows && open;
        open = true;
        if (same) return;
        current = click != null && clock.millis() - click.atMillis() <= CLICK ? click : null;
        click = null;
    }

    void closed() {
        if (open) leftAt = clock.millis();
        open = false;
        save();
    }

    /** Where the clicked minion is remembered, should its stand have moved a little. */
    private Vec3 place(EntityUsed use) {
        return placed.keySet().stream().filter(at -> at.distanceTo(use.position()) < SAME).findFirst().orElse(use.position());
    }

    /** @param coins what the hopper holds, or {@link PlacedMinion#NONE} */
    void read(MinionStorageReading reading, ProductionEstimate output, double units, long readAt,
              MinionChests.Chest inside, long coins) {
        if (!open || current == null || !home()) return;
        long full = reading.full() ? readAt : output.hoursToFull().isPresent()
                ? readAt + (long) (output.hoursToFull().getAsDouble() * 3_600_000) : 0;
        var chest = current.beside().stream().noneMatch(MinionChests::chest) ? Beside.NOTHING
                : inside == null ? Beside.CLOSED : beside(inside);
        Vec3 at = place(current);
        var before = placed.get(at);
        var next = new PlacedMinion(at, reading.name(), reading.tier(), false, readAt, full,
                output.itemsPerHour() / units, chest, coins, 0).after(before);
        if (next.equals(before)) return;
        // Last in the order, so the one opened longest ago is dropped first.
        placed.remove(at);
        placed.put(at, next);
        if (placed.size() > LIMIT) placed.remove(placed.keySet().iterator().next());
        dirty = true;
        update();
    }

    /**
     * Collect All takes what is in the chest as well.
     *
     * @param sure false when it may have been the last stack taken by hand, which leaves the chest as it was
     */
    void collected(boolean sure) {
        if (current == null) return;
        placed.computeIfPresent(place(current), (at, minion) -> {
            dirty = true;
            return minion.with(sure ? minion.chest().emptied(clock.millis())
                    : minion.chest().exists() ? Beside.CLOSED : Beside.NOTHING);
        });
    }

    void chest(Vec3 corner, MinionChests.Chest inside) {
        if (!home()) return;
        placed.replaceAll((feet, minion) -> {
            if (!minion.chest().exists() || !MinionChests.beside(feet, corner)) return minion;
            dirty = true;
            return minion.with(beside(inside));
        });
    }

    private static Beside beside(MinionChests.Chest chest) {
        return new Beside(chest.free(), chest.slots(), chest.at());
    }

    private void save() {
        if (!dirty || !identified) return;
        dirty = false;
        tracker.setLabel(SAVED, placed.values().stream().map(PlacedMinion::encode).collect(Collectors.joining("\n")));
    }

    private void update() {
        if (!settings.get(SHOW) || !home() || placed.isEmpty()) {
            stop();
            return;
        }
        if (timer == null) {
            timer = context.scheduler().every(10, this::draw);
            need = mobs.need();
        }
        draw();
    }

    private void stop() {
        if (timer != null) timer.close();
        if (need != null) need.close();
        timer = need = null;
        missing.clear();
        show(List.of());
    }

    /** A minion taken away by a co-op member leaves no chat line, only an empty place. */
    private void look() {
        var feet = need == null ? null : mobs.player().orElse(null);
        // Without a single head they may not be readable at all.
        if (feet == null || mobs.heads().isEmpty()) return;
        long now = clock.millis();
        boolean gone = false;
        for (var minion : List.copyOf(placed.values())) {
            Vec3 at = minion.feet();
            if (at.distanceTo(feet) > CLOSE) missing.remove(at);
            else if (mobs.heads().stream().anyMatch(head -> head.position().distanceTo(at) < SAME)) {
                missing.remove(at);
                if (minion.headed()) continue;
                placed.put(at, minion.withHead());
                dirty = true;
            } else if (minion.headed() && now - missing.computeIfAbsent(at, ignored -> now) >= GONE) {
                placed.remove(at);
                missing.remove(at);
                gone = dirty = true;
            }
        }
        save();
        if (gone) update();
    }

    private void draw() {
        var feet = player.feet().orElse(null);
        if (feet == null || player.blinded()) {
            show(List.of());
            return;
        }
        long now = clock.millis();
        boolean named = settings.get(MinionStorage.LABEL_NAME);
        double range = settings.get(MinionStorage.LABEL_RANGE);
        var labels = new ArrayList<Shape>();
        placed.values().stream().filter(m -> m.feet().distanceTo(feet) <= range)
                .sorted(Comparator.comparingDouble(m -> m.feet().distanceTo(feet)))
                .forEach(m -> labels.add(new Shape.Label(m.feet().add(0, ABOVE, 0), m.text(now, named),
                        m.color(now), false, false)));
        show(labels);
    }

    private void show(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
