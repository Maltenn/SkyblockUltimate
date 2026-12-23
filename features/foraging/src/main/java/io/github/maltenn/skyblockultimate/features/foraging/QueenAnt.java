package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the anthill announcement and visible Queen Ant tags in Torrhus Canyon.
 * Marks only what the client shows. Skysoft's time and radius are search defaults.
 */
@RegisterFeature(id = "foraging.queen_ant", islands = {"torrhus_canyon", "foraging_3"})
public final class QueenAnt implements Feature {
    private static final int COLOR = 0xFFF7768E;
    private static final Set<String> CANYON = Set.of("torrhus_canyon", "foraging_3");
    private static final String PREFIX = "foraging.queen_ant.";
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> DIRECTION = Setting.toggle(PREFIX + "direction", true).more();
    public static final Setting<Boolean> MISSED_LINE = Setting.toggle(PREFIX + "missed_line", false).more();
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Long> SEARCH_SECONDS = Setting.wholeNumber(PREFIX + "search_seconds", 3, 1, 10);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 10, 4, 24);

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("foraging.queen_ant_active", Boolean.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("foraging.queen_ant_distance", Long.class);
    public static final ValueKey<String> BEARING = ValueKey.of("foraging.queen_ant_direction", String.class);
    public static final ValueKey<Long> HEALTH = ValueKey.of("foraging.queen_ant_health", Long.class);
    public static final ValueKey<Long> ANTHILLS = ValueKey.of("foraging.anthills_session", Long.class);
    public static final ValueKey<Long> QUEENS = ValueKey.of("foraging.queen_ants_session", Long.class);

    static final Id DESTROYED = Id.of("foraging.anthill_destroyed");
    static final Id FOUND = Id.of("foraging.queen_ant_found");
    static final Id MISSED = Id.of("foraging.queen_ant_missed");
    static final Id KILLED = Id.of("foraging.queen_ant_killed");
    static final Id LOST = Id.of("foraging.queen_ant_lost");

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition position;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private Subscription demand;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> distance, health, anthills, queens;
    private ValuePublisher<String> bearing;

    private final TextMemo<Boolean> queensByName = new TextMemo<>(
            name -> AntPatterns.QUEEN.compiled().matcher(name.strip()).matches());
    private final Set<Integer> known = new HashSet<>();
    private List<Shape> drawn = List.of();
    private QueenSearch search;
    private Mob queen;
    private Vec3 feet;
    private long foundAt, lastSeen;
    /** Counts of this session, which a warp does not end. */
    private static final class Session {
        long hills;
        long hits;
    }

    private static final Kept<Session> KEPT = new Kept<>(Session::new);
    private Session session;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        active = context.own(values.publish(ACTIVE));
        distance = context.own(values.publish(DISTANCE));
        bearing = context.own(values.publish(BEARING));
        health = context.own(values.publish(HEALTH));
        anthills = context.own(values.publish(ANTHILLS));
        queens = context.own(values.publish(QUEENS));
        context.own(this::stop);
        start(KEPT.open(context));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            var next = KEPT.of(values);
            if (next != session) start(next);
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> island()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), AntPatterns.ANTHILL,
                ignored -> destroyed()));
        context.on(MobsUpdated.class, read -> {
            if (demand != null) scan(read.mobs());
        });
        context.on(MobDied.class, death -> {
            if (queen == null || death.id() != queen.id()) return;
            long seconds = (clock.millis() - foundAt) / 1000;
            finish();
            triggers.fire(KILLED, Map.of("seconds", seconds));
        });
        for (var setting : List.of(TITLE, SOUND, DIRECTION, MISSED_LINE, OUTLINE, LABEL, LINE))
            context.own(settings.onChange(setting, ignored -> render()));
        context.scheduler().every(5, () -> {
            if (search != null) expire(clock.millis());
            if (queen != null && clock.millis() - lastSeen >= 2000) lost();
        });
        island();
    }

    private void island() {
        if (values.get(SkyblockValues.ISLAND).filter(CANYON::contains).isEmpty()) {
            stop();
        } else if (demand == null) {
            demand = mobs.need();
            scan(mobs.nearby());
        }
    }

    private void stop() {
        if (demand != null) demand.close();
        demand = null;
        clear();
    }

    private void start(Session next) {
        clear();
        session = next;
        set(ANTHILLS, anthills, session.hills);
        set(QUEENS, queens, session.hits);
    }

    private void clear() {
        known.clear();
        search = null;
        finish();
    }

    private void finish() {
        queen = null;
        feet = null;
        render();
    }

    private void destroyed() {
        if (demand == null) return;
        set(ANTHILLS, anthills, ++session.hills);
        triggers.fire(DESTROYED, Map.of());
        if (queen != null) return;
        long now = clock.millis();
        expire(now);
        position.feet().or(mobs::player).ifPresent(from -> {
            search = new QueenSearch();
            search.start(from, known, now);
        });
    }

    private long window() {
        return settings.get(SEARCH_SECONDS) * 1000;
    }

    private void expire(long now) {
        if (search == null || !search.expired(now, window())) return;
        search = null;
        triggers.fire(MISSED, Map.of());
        if (settings.get(MISSED_LINE)) alerts.line("No Queen Ant", 2);
    }

    private void scan(List<Mob> read) {
        long now = clock.millis();
        expire(now);
        // The search owns a frozen snapshot. Keep the latest ids ready for another anthill.
        known.clear();
        List<Mob> candidates = search == null ? null : new ArrayList<>();
        Mob current = null;
        queensByName.begin(AntPatterns.QUEEN.compiled());
        for (Mob mob : read) {
            // An unpaired stand has its own id and could look like a second spawn.
            if (mob.box().isEmpty() || !queensByName.get(mob.name())) continue;
            known.add(mob.id());
            if (candidates != null) candidates.add(mob);
            if (queen != null && mob.id() == queen.id()) current = mob;
        }
        if (queen == null && search == null) return;
        Vec3 player = mobs.player().or(position::feet).orElse(null);
        if (player == null) return;
        if (search != null) {
            search.pick(candidates, now, settings.get(RANGE), window()).ifPresent(hit -> found(hit, player, now));
        } else if (current != null) {
            if (current.position().distanceTo(player) > settings.get(RANGE) * 3) {
                lost();
                return;
            }
            queen = current;
            lastSeen = now;
            feet = player;
            render();
        } else if (now - lastSeen >= 2000) {
            lost();
        }
    }

    private void lost() {
        finish();
        triggers.fire(LOST, Map.of());
    }

    private void found(Mob hit, Vec3 player, long now) {
        double seconds = Math.round(search.elapsed(now) / 100.0) / 10.0;
        search = null;
        queen = hit;
        feet = player;
        lastSeen = foundAt = now;
        set(QUEENS, queens, ++session.hits);
        render();
        if (settings.get(TITLE)) alerts.notice("minecraft:spider_eye", "Queen Ant!", 2.5);
        else alerts.line("Queen Ant!", 2.5);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
        if (settings.get(DIRECTION)) alerts.line("Queen Ant · " + values.get(BEARING).orElseThrow(), 3);
        var fields = new HashMap<String, Object>();
        fields.put("distance", values.get(DISTANCE).orElseThrow());
        fields.put("seconds_after", seconds);
        hit.health().ifPresent(hp -> fields.put("health", hp));
        triggers.fire(FOUND, fields);
    }

    private <T> void set(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void render() {
        set(ACTIVE, active, queen != null);
        set(DISTANCE, distance, queen == null ? null : Math.round(feet.distanceTo(queen.position())));
        set(BEARING, bearing, queen == null ? null : CritterCard.direction(feet, queen.position(), position.look()));
        set(HEALTH, health, queen == null || queen.health().isEmpty() ? null : queen.health().getAsLong());
        if (queen == null) {
            draw(List.of());
            return;
        }
        var marks = new ArrayList<Shape>(3);
        Vec3 target = queen.position();
        if (settings.get(OUTLINE)) queen.box().ifPresent(box ->
                marks.add(new Shape.Outline(box.grow(.05), COLOR, false, false)));
        if (settings.get(LABEL)) {
            double top = queen.box().map(box -> box.max().y()).orElse(target.y());
            String text = "Queen Ant";
            if (queen.health().isPresent()) {
                text += " · " + compact(queen.health().getAsLong());
                if (queen.maxHealth().isPresent()) text += "/" + compact(queen.maxHealth().getAsLong());
            }
            marks.add(new Shape.Label(new Vec3(target.x(), top + .6, target.z()), text, COLOR, false, true));
        }
        if (settings.get(LINE)) {
            Vec3 eye = new Vec3(feet.x(), feet.y() + 1.62, feet.z());
            marks.add(new Shape.Line(eye, queen.box().map(Box::center).orElse(target), COLOR, false));
        }
        draw(marks);
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }

    private static String compact(long hp) {
        if (hp < 1000) return Long.toString(hp);
        long unit = hp >= 1_000_000_000 ? 1_000_000_000 : hp >= 1_000_000 ? 1_000_000 : 1000;
        long tenths = Math.round(hp * 10.0 / unit);
        String suffix = unit == 1000 ? "k" : unit == 1_000_000 ? "M" : "B";
        return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + suffix;
    }
}
