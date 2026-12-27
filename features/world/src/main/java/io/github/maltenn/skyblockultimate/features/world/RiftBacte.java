package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_bacte", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftBacte implements Feature {
    private static final String PREFIX = "world.rift_bacte.";
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> TENTACLES = Setting.toggle(PREFIX + "tentacles", true);
    public static final Setting<Boolean> HITS = Setting.toggle(PREFIX + "hits", true).onlyIf(TENTACLES);
    public static final Setting<Boolean> KILL_ZONE = Setting.toggle(PREFIX + "kill_zone", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(KILL_ZONE);
    public static final Setting<Boolean> WAY_BACK = Setting.toggle(PREFIX + "way_back", true);
    public static final Setting<Boolean> KILL_LINE = Setting.toggle(PREFIX + "kill_line", true).more();
    public static final Setting<Boolean> PHASE_LINE = Setting.toggle(PREFIX + "phase_line", false).more();
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(PREFIX + "max_marks", 6, 1, 12).onlyIf(TENTACLES);

    static final ValueKey<Long> PHASE = ValueKey.of("world.bacte_phase", Long.class);
    static final ValueKey<Long> HEALTH = ValueKey.of("world.bacte_health", Long.class);
    static final ValueKey<Long> HEALTH_MAX = ValueKey.of("world.bacte_health_max", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("world.bacte_tentacles", Long.class);
    static final ValueKey<Long> TENTACLE_DISTANCE = ValueKey.of("world.bacte_tentacle_distance", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("world.bacte_seconds", Long.class);
    static final ValueKey<Double> ARENA_SECONDS = ValueKey.of("world.bacte_arena_seconds", Double.class);
    static final ValueKey<Long> KILLS = ValueKey.of("world.bacte_kills", Long.class);
    static final ValueKey<Double> BEST_SECONDS = ValueKey.of("world.bacte_best_seconds", Double.class);
    static final Id UP = Id.of("world.bacte_phase_up"), NEW = Id.of("world.bacte_tentacle"),
            OUT = Id.of("world.bacte_kill_zone"), DOWN = Id.of("world.bacte_killed");

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T next) {
            if (Objects.equals(last, next)) return;
            last = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private Output<Long> phase, health, max, count, distance, seconds, kills;
    private Output<Double> outside, best;
    private Output<BacteCard> card;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Settings settings;
    private Tracker tracker;
    private Mobs mobs;
    private PlayerPosition player;
    private Subscription need, watch, hurts;
    private BacteFight fight;
    private TentacleBook book;
    private KillZone zone;
    private WorldShapes.Handle shapes;
    private List<Shape> shown;
    private final ArrayList<Shape> next = new ArrayList<>();
    private long record, total;

    @Override
    public void activate(FeatureContext c) {
        clock = c.service(InstantSource.class);
        alerts = c.service(Alerts.class);
        settings = c.service(Settings.class);
        triggers = c.service(Triggers.class);
        player = c.service(PlayerPosition.class);
        mobs = c.service(Mobs.class);
        tracker = c.service(Trackers.class).tracker(Id.of("world_rift_bacte"));
        shapes = c.own(c.service(WorldShapes.class).add(List.of()));
        shown = List.of();
        c.own(c.service(Hud.class).add(BacteCard.widget()));
        phase = new Output<>(c, PHASE);
        health = new Output<>(c, HEALTH);
        max = new Output<>(c, HEALTH_MAX);
        count = new Output<>(c, COUNT);
        distance = new Output<>(c, TENTACLE_DISTANCE);
        seconds = new Output<>(c, SECONDS);
        outside = new Output<>(c, ARENA_SECONDS);
        kills = new Output<>(c, KILLS);
        best = new Output<>(c, BEST_SECONDS);
        card = new Output<>(c, BacteCard.KEY);
        c.own(this::release);
        var values = c.service(Values.class);
        zone = new KillZone();
        c.own(values.observe(SkyblockValues.AREA, ignored -> configure(values)));
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            c.own(values.observe(key, ignored -> {
                zone = new KillZone();
                release();
                configure(values);
            }));
        for (var setting : List.of(CARD, TENTACLES, HITS, MAX_MARKS, WAY_BACK, KILL_ZONE))
            c.own(settings.onChange(setting, ignored -> refresh()));
        var chat = c.service(ChatPatterns.class);
        c.own(chat.on(c.featureId(), BactePatterns.ZONE, m -> warning(m.group("marks").length())));
        c.own(chat.on(c.featureId(), BactePatterns.GROW, m -> {
            if (fight == null) return;
            boolean up = fight.grow(m.group("name").length(), clock.millis());
            refresh();
            if (up) announce();
        }));
        c.on(MobsUpdated.class, ignored -> scan());
        c.on(BodyDeath.class, this::death);
        // A wall that crushes one is no hit: only a player's comes as generic damage (SkyHanni TentacleWaypoint.kt).
        c.on(BodyHurt.class, e -> {
            if (fight != null && fight.phase > 0 && (e.source().isEmpty() || e.source().equals("generic")) && book.hurt(e.id())) refresh();
        });
        c.on(EntityAttacked.class, e -> {
            if (fight != null && fight.phase > 0 && (e.id() == fight.id || book.hit(e.id(), e.atMillis()))) {
                fight.participant = true;
                refresh();
            }
        });
        c.scheduler().every(5, this::tick);
        configure(values);
    }

    private void release() {
        if (watch != null) watch.close();
        if (hurts != null) hurts.close();
        if (need != null) need.close();
        watch = hurts = need = null;
        fight = null;
        book = null;
    }

    private void configure(Values values) {
        String area = values.get(SkyblockValues.AREA).orElse("");
        // The fight throws you around: both areas belong to it, so a step between them keeps it.
        if (!area.equals("Colosseum") && !area.equals("Around Colosseum")) release();
        else if (fight == null) {
            fight = new BacteFight();
            book = new TentacleBook();
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:slime"));
            hurts = mobs.watchHurts();
        }
        total = (long) tracker.total("kills");
        try {
            record = Math.max(0, Long.parseLong(tracker.label("best_ms").orElse("0")));
        } catch (NumberFormatException damaged) {
            record = 0;
        }
        kills.update(total);
        best.update(record > 0 ? record / 1000.0 : null);
        refresh();
    }

    private Vec3 feet() {
        var current = player.feet();
        return current.isPresent() ? current.get() : mobs.player().orElse(null);
    }

    private void tick() {
        long now = clock.millis();
        if (fight != null) {
            zone.sample(now, feet());
            if (fight.expire(now)) {
                book.clear();
                refresh();
            } else if (fight.phase > 0 && fight.elapsed(now) >= 0) display(now);
        }
        if (zone.active) {
            zone.expire(now);
            outside.update(zone.active ? zone.left(now) / 1000.0 : null);
            if (!zone.active) draw();
        }
    }

    private void warning(int marks) {
        long now = clock.millis();
        zone.line(marks, now);
        double left = zone.left(now) / 1000.0;
        outside.update(left);
        if (zone.first) triggers.fire(OUT, Map.of("seconds", left));
        if (settings.get(KILL_ZONE)) {
            alerts.title(String.format(Locale.ROOT, "Back to the arena · %.1fs", left), .6);
            if (zone.sound && settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
        draw();
    }

    private void scan() {
        if (fight == null) return;
        long now = clock.millis();
        var nearby = mobs.nearby();
        Mob boss = null;
        for (int i = 0; i < nearby.size(); i++) {
            var mob = nearby.get(i);
            if (mob.boss() && mob.name().startsWith("B") && BactePatterns.NAME.compiled().matcher(mob.name()).matches()) {
                boss = mob;
                break;
            }
        }
        boolean baseline = fight.baseline;
        boolean idle = fight.phase == 0 && boss == null;
        if (fight.expire(now)) book.clear();
        Vec3 feet = idle ? null : feet();
        boolean up = fight.read(boss, feet, now);
        double floor = boss != null && boss.box().isPresent() ? boss.position().y() : feet == null ? 0 : feet.y();
        boolean added = book.scan(mobs.bodies(), nearby, mobs.nameTags(), fight, feet, floor, now);
        if (idle) return;
        refresh();
        if (up) announce();
        if (added && !baseline && fight.participant)
            triggers.fire(NEW, Map.of("count", (long) book.ground.size()));
    }

    private void announce() {
        if (!fight.participant) return;
        triggers.fire(UP, Map.of("phase", (long) fight.phase));
        if (settings.get(PHASE_LINE)) alerts.urgent("Phase " + fight.phase + "/5", 2);
    }

    private void death(BodyDeath e) {
        if (fight == null) return;
        long now = clock.millis();
        book.death(e.id());
        if (fight.death(e.id(), now)) {
            if (fight.participant) {
                long ms = fight.elapsed(now);
                tracker.add("kills", 1);
                kills.update(++total);
                boolean faster = ms > 0 && record > 0 && ms < record;
                if (ms > 0 && (record == 0 || faster)) {
                    record = ms;
                    tracker.setLabel("best_ms", Long.toString(ms));
                    best.update(ms / 1000.0);
                }
                if (settings.get(KILL_LINE)) alerts.line("Bacte down"
                        + (ms > 0 ? " · " + BacteCard.time(ms / 1000) : "")
                        + (faster ? " · fastest yet" : ""), 4);
                triggers.fire(DOWN, ms > 0 ? Map.of("seconds", ms / 1000.0) : Map.of());
            }
            fight.clear();
            book.clear();
        }
        refresh();
    }

    private void refresh() {
        if (!zone.active) outside.update(null);
        display(clock.millis());
        draw();
    }

    private void display(long now) {
        boolean active = fight != null && fight.phase > 0;
        phase.update(active ? (long) fight.phase : null);
        health.update(active && fight.health > 0 ? fight.health : null);
        max.update(active && fight.max > 0 ? fight.max : null);
        int n = active ? book.ground.size() : 0;
        long metres = n == 0 ? 0 : Math.round(book.ground.getFirst().distance);
        count.update(active && mobs.bodiesAvailable() ? (long) n : null);
        distance.update(n > 0 ? metres : null);
        long ms = active ? fight.elapsed(now) : -1;
        seconds.update(ms >= 0 ? ms / 1000 : null);
        card.update(active && fight.participant && settings.get(CARD)
                ? new BacteCard(fight.phase, fight.health, fight.max, n, metres, ms / 1000, total, record / 1000)
                : null);
    }

    private void draw() {
        next.clear();
        if (zone.arena != null && settings.get(KILL_ZONE) && settings.get(WAY_BACK)) {
            next.add(new Shape.Outline(Box.around(zone.arena, 1, .15), 0xFF73CEFF, false, false));
            next.add(new Shape.Label(zone.arena.add(0, .6, 0), "Arena", 0xFF73CEFF, false, false));
        }
        if (fight != null && fight.phase > 0 && fight.participant) {
            if (settings.get(TENTACLES)) {
                int limit = Math.min(settings.get(MAX_MARKS).intValue(), book.ground.size());
                for (int i = 0; i < limit; i++) {
                    var arm = book.ground.get(i);
                    Box box = arm.body.box();
                    next.add(new Shape.Outline(box, i == 0 ? 0xFF92FFAB : 0xB045CB77, false, false));
                    String label = settings.get(HITS) ? arm.label(fight.phase) : "";
                    if (!label.isEmpty()) next.add(new Shape.Label(arm.body.position().add(0,
                            box.max().y() - box.min().y() + .25, 0), label, 0xFFFFFFFF, false, false));
                }
            }
        }
        if (!next.equals(shown)) {
            shown = List.copyOf(next);
            shapes.set(shown);
        }
    }
}
