package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_danger", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraDanger implements Feature {
    private static final String ID = "combat.kuudra_danger";
    private static final String PREFIX = ID + ".";
    public static final Setting<Boolean> FLOOR = Setting.toggle(PREFIX + "floor", true);
    public static final Setting<Long> MIN_LEVEL = Setting.wholeNumber(PREFIX + "min_level", 1, 1, 6);
    public static final Setting<Boolean> TILES = Setting.toggle(PREFIX + "tiles", true);
    public static final Setting<Long> TILE_RANGE = Setting.wholeNumber(PREFIX + "tile_range", 4, 1, 8);
    public static final Setting<Boolean> FLOOR_SCAN = Setting.toggle(PREFIX + "floor_scan", false).more();
    public static final Setting<Boolean> DROPSHIP = Setting.toggle(PREFIX + "dropship", true);
    public static final Setting<Long> DROPSHIP_RANGE = Setting.wholeNumber(PREFIX + "dropship_range", 10, 2, 40).onlyIf(DROPSHIP);
    public static final Setting<Boolean> TITLE_DROPSHIP = Setting.toggle(PREFIX + "title_dropship", false).more().onlyIf(DROPSHIP);
    public static final Setting<Boolean> KUUDRA_CLOSE = Setting.toggle(PREFIX + "kuudra_close", true);
    public static final Setting<Long> KUUDRA_RANGE = Setting.wholeNumber(PREFIX + "kuudra_range", 6, 0, 32).onlyIf(KUUDRA_CLOSE);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> COLOR_LOW = Setting.color(PREFIX + "color_low", "FFFFCD65");
    public static final Setting<String> COLOR_HIGH = Setting.color(PREFIX + "color_high", "FFFF687A");
    public static final Setting<String> COLOR_DROPSHIP = Setting.color(PREFIX + "color_dropship", "FFFF9E64").onlyIf(DROPSHIP);

    public static final ValueKey<Long> LEVEL = ValueKey.of(ID + "_level", Long.class);
    public static final ValueKey<Long> TILE_COUNT = ValueKey.of(ID + "_tiles", Long.class);
    public static final ValueKey<Double> DROPSHIP_DISTANCE = ValueKey.of("combat.kuudra_dropship_distance", Double.class);
    public static final ValueKey<Double> BOSS_GAP = ValueKey.of("combat.kuudra_boss_gap", Double.class);
    public static final ValueKey<Boolean> FLOOR_AVAILABLE = ValueKey.of(ID + "_floor_available", Boolean.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of(ID + "_visible", Boolean.class);
    private static final ValueKey<Boolean> CLOSE = ValueKey.of(ID + "_close", Boolean.class);
    private static final Set<String> REACH_PHASES = Set.of("build", "fuel", "boss");

    private final DangerFloor floor = new DangerFloor();
    private Mobs mobs;
    private BlockChanges changes;
    private Subscription watch, scan;
    private WorldShapes.Handle shapes;
    private List<Shape> previous = List.of();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private InstantSource clock;
    private Triggers triggers;
    private ValuePublisher<Long> level, count;
    private ValuePublisher<Double> distance, gap;
    private ValuePublisher<Boolean> available, visible, close;
    private Vec3 feet;
    private OptionalInt lastId = OptionalInt.empty();
    private DangerReach.Overhead ship;
    private boolean shipWarned, bossWarned;
    private Long leftAt;
    private long lastTitle;
    private int warnedLevel;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        changes = context.service(BlockChanges.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        level = context.own(values.publish(LEVEL));
        count = context.own(values.publish(TILE_COUNT));
        distance = context.own(values.publish(DROPSHIP_DISTANCE));
        gap = context.own(values.publish(BOSS_GAP));
        available = context.own(values.publish(FLOOR_AVAILABLE));
        visible = context.own(values.publish(VISIBLE));
        close = context.own(values.publish(CLOSE));
        context.own(() -> {
            if (watch != null) watch.close();
            if (scan != null) scan.close();
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(KuudraSupplies.PHASE, phase -> {
            if ("arrival".equals(phase.orElse("")) || "done".equals(phase.orElse(""))) reset();
            else if (feet != null) boss();
        }));
        context.own(values.observe(KuudraHealth.SEEN, seen -> {
            if (seen.isEmpty()) {
                gap.clear();
                close.clear();
                bossWarned = false;
                lastId = OptionalInt.empty();
            }
        }));
        for (var setting : List.of(FLOOR, MIN_LEVEL, TILES, TILE_RANGE, FLOOR_SCAN, DROPSHIP, DROPSHIP_RANGE,
                TITLE_DROPSHIP, KUUDRA_CLOSE, KUUDRA_RANGE, SOUND, HUD, COLOR_LOW, COLOR_HIGH, COLOR_DROPSHIP)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == FLOOR_SCAN) watches();
                refresh();
            }));
        }
        watches();
        reset();
        context.on(BlockChanged.class, this::changed);
        context.on(MobsUpdated.class, ignored -> update());
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Kuudra danger")
                .placement(Placement.below(Id.of("combat.kuudra_supplies"), 4)).show(Show.ALWAYS)
                .content(KuudraDanger::content).preview(VISIBLE, true).preview(FLOOR_AVAILABLE, true)
                .preview(LEVEL, 5L).preview(DROPSHIP_DISTANCE, 8.2).preview(BOSS_GAP, 12.4)
                .preview(KuudraHealth.SEEN, true).build()));
    }

    private void watches() {
        if (watch == null && changes.available()) watch = changes.watch(DangerFloor.IDS);
        if (scan == null && settings.get(FLOOR_SCAN)) scan = mobs.watchBlocks(DangerFloor.IDS);
        if (scan != null && !settings.get(FLOOR_SCAN)) {
            scan.close();
            scan = null;
            if (watch == null || !changes.available()) floor.clear();
        }
    }

    private String phase() {
        return values.get(KuudraSupplies.PHASE).orElse("unknown");
    }

    private void reset() {
        feet = null;
        ship = null;
        lastId = OptionalInt.empty();
        leftAt = null;
        shipWarned = bossWarned = false;
        warnedLevel = 0;
        floor.clear();
        level.clear();
        count.clear();
        gap.clear();
        distance.clear();
        close.clear();
        available.clear();
        visible.clear();
        replace(List.of());
        refresh();
    }

    private void changed(BlockChanged event) {
        if (watch == null || "done".equals(phase())
                || !DangerFloor.IDS.contains(event.from()) && !DangerFloor.IDS.contains(event.to())) return;
        long now = clock.millis();
        boolean evicted = floor.change(event.from(), event.to(), event.position(), now);
        if (feet == null) return;
        // A burst across the arena must not sort and rebuild all local outlines for each distant tile.
        evaluateFloor(now, evicted || DangerFloor.nearby(event.position(), feet, settings.get(TILE_RANGE)));
    }

    private void update() {
        watches();
        if ("done".equals(phase())) return;
        feet = mobs.player().orElse(null);
        if (feet == null) {
            reset();
            return;
        }
        long now = clock.millis();
        floor.prune(feet, now);
        if (scan != null && mobs.blocksAvailable()) floor.seed(mobs.blocks(), feet, now);
        refresh();
    }

    private void refresh() {
        if ("done".equals(phase()) || values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isEmpty()) {
            return;
        }
        visible.set(settings.get(HUD));
        available.set(watch != null && changes.available() || scan != null && mobs.blocksAvailable());
        if (feet == null) return;
        long now = clock.millis();
        dropship(now);
        boss();
        evaluateFloor(now, true);
    }

    private void evaluateFloor(long now, boolean redraw) {
        int current = 0;
        if (values.get(FLOOR_AVAILABLE).orElse(false)) {
            current = floor.under(feet);
            level.set((long) current);
            if (redraw) {
                var nearby = floor.near(feet, settings.get(TILE_RANGE));
                count.set((long) nearby.size());
                draw(nearby);
            }
        } else {
            level.clear();
            count.clear();
            draw(List.of());
        }
        if (!settings.get(FLOOR) || current < settings.get(MIN_LEVEL)) {
            warnedLevel = 0;
            return;
        }
        boolean rising = current > warnedLevel;
        warnedLevel = current;
        if (rising || now - lastTitle >= 1000) {
            lastTitle = now;
            String word = current >= 5 ? "Floor breaks · move!" : current >= 3 ? "Floor cracking" : "Floor cracks";
            alerts.title(word + " " + current + "/6", 1);
        }
        if (rising) {
            sound();
            fire("floor", current, -1);
        }
    }

    private void dropship(long now) {
        ship = settings.get(DROPSHIP)
                ? DangerReach.dropship(mobs.nearby(), feet, settings.get(DROPSHIP_RANGE)).orElse(null) : null;
        if (ship == null) {
            distance.clear();
            if (!settings.get(DROPSHIP)) shipWarned = false;
            if (leftAt == null) leftAt = now;
            return;
        }
        distance.set(tenth(ship.distance()));
        boolean alert = !shipWarned || leftAt != null && now - leftAt >= 3000;
        leftAt = null;
        if (!alert) return;
        shipWarned = true;
        if (settings.get(TITLE_DROPSHIP)) alerts.title("Dropship overhead", 2);
        else alerts.line("Dropship overhead", 2);
        sound();
        fire("dropship", 0, tenth(ship.distance()));
    }

    private void boss() {
        boolean enabled = settings.get(KUUDRA_CLOSE) && REACH_PHASES.contains(phase());
        if (!enabled) bossWarned = false;
        var body = enabled && mobs.bodiesAvailable() && values.get(KuudraHealth.SEEN).isPresent()
                ? KuudraBody.pick(mobs.bodies(), lastId).orElse(null) : null;
        if (body == null) {
            gap.clear();
            close.clear();
            return;
        }
        lastId = OptionalInt.of(body.id());
        double metres = DangerReach.gap(body.box(), feet);
        long range = settings.get(KUUDRA_RANGE);
        gap.set(tenth(metres));
        close.set(metres <= range);
        if (metres >= range + 2) bossWarned = false;
        if (!bossWarned && metres <= range) {
            bossWarned = true;
            alerts.line("Kuudra close", 2);
            fire("kuudra", 0, tenth(metres));
        }
    }

    private static double tenth(double distance) {
        return Math.round(distance * 10) / 10.0;
    }

    private void sound() {
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
    }

    private void fire(String kind, long severity, double metres) {
        triggers.fire(Id.of(ID), Map.of("kind", kind, "level", severity, "distance", metres, "phase", phase()));
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    private static int ramp(int low, int high, int level) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = (low >>> shift) & 255, b = (high >>> shift) & 255;
            result |= ((a * (6 - level) + b * (level - 1) + 2) / 5) << shift;
        }
        return result;
    }

    private void draw(List<DangerFloor.Tile> nearby) {
        var next = new ArrayList<Shape>();
        if (settings.get(TILES) && !nearby.isEmpty()) {
            int low = color(COLOR_LOW), high = color(COLOR_HIGH);
            for (var tile : nearby) {
                Vec3 top = tile.position().add(0, 1, 0);
                next.add(new Shape.Outline(new Box(top, top.add(1, .05, 1)),
                        ramp(low, high, tile.level()), false, false));
            }
        }
        if (ship != null && ship.box().isPresent()) {
            Box box = ship.box().get();
            int color = color(COLOR_DROPSHIP);
            next.add(new Shape.Outline(box.grow(.1), color, false, false));
            Vec3 center = box.center();
            Vec3 top = new Vec3(center.x(), box.max().y() + .5, center.z());
            next.add(new Shape.Label(top, "Dropship " + Math.round(ship.distance()) + "m", color, false, false));
        }
        replace(next);
    }

    private void replace(List<Shape> next) {
        if (!previous.equals(next)) {
            previous = List.copyOf(next);
            shapes.set(previous);
        }
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false)) return Element.EMPTY;
        long level = reader.get(LEVEL).orElse(0L);
        var ship = reader.get(DROPSHIP_DISTANCE);
        String status = level > 0 ? "Floor " + level + "/6" : ship.isPresent() ? "Dropship"
                : reader.get(CLOSE).orElse(false) ? "Kuudra" : "Safe";
        Tone tone = level >= 5 ? Tone.DANGER : status.equals("Safe") ? Tone.SUCCESS : Tone.WARNING;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Floor", level > 0 ? "Cracks " + level + "/6" : "Safe"));
        rows.add(Ui.row("Dropship", ship.map(m -> m + " m away").orElse("Not seen")));
        rows.add(Ui.row("Kuudra", reader.get(BOSS_GAP).map(m -> m + " m away").orElse("Not seen")));
        if (!reader.get(FLOOR_AVAILABLE).orElse(false)) rows.add(Ui.hint("Cannot read the floor right now"));
        if (reader.get(KuudraHealth.SEEN).isEmpty()) rows.add(Ui.hint("Turn on Kuudra health to see how close he is"));
        return Ui.card(Ui.header("Danger", Ui.value(status, tone)), rows);
    }
}
