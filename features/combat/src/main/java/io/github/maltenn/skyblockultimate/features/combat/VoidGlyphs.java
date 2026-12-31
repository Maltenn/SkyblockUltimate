package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@RegisterFeature(id = "combat.void_glyph", islands = {"the_end", "combat_3"})
public final class VoidGlyphs implements Feature {
    /** Whether a head with a known skin was seen since the game started; shared with {@link VoidHeads}. */
    static final AcrossWarps<AtomicBoolean> SKIN_SEEN = new AcrossWarps<>(AtomicBoolean::new);
    private static final Told TOLD = new Told(Duration.ofMinutes(2));
    // Unverified. Await a recording of the helmet height.
    private static final double SKULL_OFFSET = 1.4;

    public static final Setting<Boolean> WARN_CARRIED = Setting.toggle("combat.void_glyph.warn_carried", true);
    public static final Setting<Boolean> TITLE = Setting.toggle("combat.void_glyph.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("combat.void_glyph.sound", true);
    public static final Setting<Boolean> URGENT = Setting.toggle("combat.void_glyph.urgent", true);
    public static final Setting<Boolean> MISS_CHAT = Setting.toggle("combat.void_glyph.miss_chat", false).more();
    public static final Setting<Long> GLYPH_TENTHS = Setting.wholeNumber("combat.void_glyph.glyph_tenths", 50, 20, 100);
    public static final Setting<Long> REACH_TENTHS = Setting.wholeNumber("combat.void_glyph.reach_tenths", 45, 20, 80);
    public static final Setting<Long> LINK_RANGE = Setting.wholeNumber("combat.void_glyph.link_range", 12, 4, 24);
    public static final Setting<Boolean> MARKER = Setting.toggle("combat.void_glyph.marker", true);
    public static final Setting<Boolean> LINE = Setting.toggle("combat.void_glyph.line", true).more();
    public static final Setting<String> GLYPH_COLOR = Setting.color("combat.void_glyph.glyph_color", "FFFF3355");
    public static final Setting<Boolean> SHOW_SKULLS = Setting.toggle("combat.void_glyph.skulls", true);
    public static final Setting<String> SKULL_MARK = MarkStyle.seen("combat.void_glyph.skull_mark", MarkStyle.OUTLINE).onlyIf(SHOW_SKULLS);
    public static final Setting<String> SKULL_COLOR = Setting.color("combat.void_glyph.skull_color", "FFFFAA00").onlyIf(SHOW_SKULLS);
    public static final Setting<String> EXTRA_TEXTURES = Setting.text("combat.void_glyph.skull_textures", "");
    public static final Setting<Boolean> SKULL_GUESS = Setting.toggle("combat.void_glyph.skull_guess", true).more();
    public static final Setting<Boolean> SKULL_ALERT = Setting.toggle("combat.void_glyph.skull_alert", false).more();

    public static final ValueKey<String> STATE = ValueKey.of("slayer.void_glyph_state", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("slayer.void_glyph_seconds", Double.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("slayer.void_glyph_distance", Double.class);
    public static final ValueKey<Boolean> IN_REACH = ValueKey.of("slayer.void_glyph_in_reach", Boolean.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("slayer.void_glyph_count", Long.class);
    public static final ValueKey<Long> CLEARED = ValueKey.of("slayer.void_glyphs_cleared", Long.class);
    public static final ValueKey<Long> MISSED = ValueKey.of("slayer.void_glyphs_missed", Long.class);
    public static final ValueKey<Double> LIFETIME = ValueKey.of("slayer.void_glyph_lifetime", Double.class);
    public static final ValueKey<Boolean> LEARNED = ValueKey.of("slayer.void_glyph_learned", Boolean.class);
    public static final ValueKey<Long> SKULLS = ValueKey.of("slayer.void_skulls", Long.class);
    public static final ValueKey<Double> SKULL_DISTANCE = ValueKey.of("slayer.void_skull_distance", Double.class);

    // Feature instances are per island visit. Keep only numbers and profile identity across visits.
    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();

    private static final class Session {
        final GlyphTracker.Timing timing = new GlyphTracker.Timing();
        String profile;
        long cleared;
        long missed;
    }

    private ValuePublisher<String> state;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Boolean> inReach;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> cleared;
    private ValuePublisher<Long> missed;
    private ValuePublisher<Double> lifetime;
    private ValuePublisher<Boolean> learned;
    private ValuePublisher<Long> skulls;
    private ValuePublisher<Double> skullDistance;
    private Session session;
    private Values values;
    private Told.News news;
    private Mobs mobs;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes, skullMarks;
    private Subscription watch;
    private GlyphTracker tracker;
    private GlyphTracker.Snapshot snapshot;
    private SkullWatch heads;
    private List<SkullWatch.Skull> live = List.of();
    private Mob boss;
    private long missingSince = -1;
    private long nextPing;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        skullMarks = context.own(context.service(WorldShapes.class).add(List.of()));
        skullMarks.style(SKULL_MARK);
        values = context.service(Values.class);
        news = TOLD.open(context);
        state = context.own(values.publish(STATE));
        seconds = context.own(values.publish(SECONDS));
        distance = context.own(values.publish(DISTANCE));
        inReach = context.own(values.publish(IN_REACH));
        count = context.own(values.publish(COUNT));
        cleared = context.own(values.publish(CLEARED));
        missed = context.own(values.publish(MISSED));
        lifetime = context.own(values.publish(LIFETIME));
        learned = context.own(values.publish(LEARNED));
        skulls = context.own(values.publish(SKULLS));
        skullDistance = context.own(values.publish(SKULL_DISTANCE));
        session = SESSIONS.computeIfAbsent(values, ignored -> new Session());
        profile(values, values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(values, id)));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own((Subscription) this::stopWatching);
        context.on(BlockMined.class, event -> {
            if (tracker != null) tracker.broken(event);
        });
        context.on(MobDied.class, event -> {
            if (boss != null && boss.id() == event.id()) reset();
        });
        context.on(MobsUpdated.class, ignored -> read());
        context.scheduler().every(2, () -> {
            if (boss == null) return;
            long now = clock.millis();
            if (missingSince >= 0 && now - missingSince > 2000) reset();
            else if (snapshot != null && (!snapshot.state().equals("none") || !live.isEmpty())) refresh(now);
        });
    }

    private void profile(Values values, Optional<String> id) {
        if (id.isPresent() && !id.get().equals(session.profile)) {
            session = new Session();
            session.profile = id.get();
            SESSIONS.put(values, session);
        }
        reset();
        cleared.set(session.cleared);
        missed.set(session.missed);
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void reset() {
        stopWatching();
        boss = null;
        tracker = null;
        snapshot = null;
        heads = null;
        live = List.of();
        missingSince = -1;
        nextPing = 0;
        shapes.set(List.of());
        skullMarks.set(List.of());
        for (var value : List.of(state, count, seconds, distance, inReach, lifetime, learned, skulls, skullDistance)) {
            value.clear();
        }
    }

    private void read() {
        long now = clock.millis();
        // MobState clears the player on world changes, before the next sidebar server id.
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        var own = mobs.ownBoss().filter(m -> m.name().equalsIgnoreCase("Voidgloom Seraph"));
        if (own.isEmpty()) {
            stopWatching();
            if (boss != null && missingSince < 0) missingSince = now;
            if (boss != null && now - missingSince > 2000) reset();
            return;
        }
        if (boss != null && (boss.id() != own.get().id() || missingSince >= 0 && now - missingSince > 2000)) reset();
        boss = own.get();
        missingSince = -1;
        if (heads == null) heads = new SkullWatch(SKIN_SEEN.of(values));
        var result = heads.update(mobs.heads(), own, mobs.player(), rivals(mobs), HeadSkins.NUKEKUBI,
                settings.get(EXTRA_TEXTURES), settings.get(SKULL_GUESS));
        live = result.skulls();
        skulls.set((long) live.size());
        if (live.isEmpty()) skullDistance.clear();
        else skullDistance.set(round(live.getFirst().distance()));
        String fight = values.get(SkyblockValues.SERVER).orElse("") + " " + boss.id();
        if (result.spawned() && !news.again(fight)) {
            fire("skulls", Map.of("count", (long) live.size()));
            if (settings.get(SKULL_ALERT)) alerts.sound(Alerts.Sound.PING);
        }
        if (result.cleared()) {
            news.over(fight);
            fire("skulls_clear", Map.of());
        }

        boolean starting = watch == null;
        if (starting) watch = mobs.watchBlocks(Set.of(GlyphTracker.BEACON));
        if (tracker == null || !mobs.blocksAvailable()) tracker = new GlyphTracker(session.timing);
        tracker.configure(settings.get(GLYPH_TENTHS), settings.get(LINK_RANGE));
        // Normally the first watched read comes next. Another watcher or replay may already supply it.
        boolean sampled = mobs.blocksAvailable() && (!starting || mobs.blocks().stream()
                .anyMatch(b -> GlyphTracker.BEACON.equals(b.block())));
        if (!mobs.blocksAvailable()) snapshot = null;
        else if (sampled) snapshot = tracker.update(own, mobs.blocks(), mobs.player(), now);
        lifetime.set(tracker.lifetime() / 1000.0);
        learned.set(session.timing.learned());
        refresh(now);
        if (sampled) {
            for (var event : snapshot.events()) handle(event, now);
        }
    }

    /** Other players' Voidglooms, whose heads are not yours to clear. */
    static List<Vec3> rivals(Mobs mobs) {
        return mobs.nearby().stream().filter(m -> m.spawnedBy().isPresent() && !m.ownedByPlayer()
                && m.name().equalsIgnoreCase("Voidgloom Seraph")).map(Mob::position).toList();
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("slayer.void_" + suffix), fields);
    }

    private void step(String stage, Vec3 position, double left) {
        fire("glyph", Map.of("state", stage, "seconds", round(left),
                "distance", round(mobs.player().map(position::distanceTo).orElse(0.0))));
    }

    private void handle(GlyphTracker.Event event, long now) {
        switch (event) {
            case GlyphTracker.Carried e -> {
                step("carried", e.position(), 0);
                if (settings.get(WARN_CARRIED)) {
                    alerts.title("Glyph in hand", 1.0);
                    alerts.sound(Alerts.Sound.PING);
                }
            }
            case GlyphTracker.Thrown e -> step("thrown", e.position(), 0);
            case GlyphTracker.Placed e -> {
                step("placed", e.glyph().center(), e.glyph().left(now));
                if (settings.get(TITLE)) alerts.title("Break the glyph", 1.5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
            }
            case GlyphTracker.Cleared e -> {
                cleared.set(++session.cleared);
                fire("glyph_cleared", Map.of("seconds_left", round(e.secondsLeft()), "cleared", session.cleared));
            }
            case GlyphTracker.Missed ignored -> {
                missed.set(++session.missed);
                fire("glyph_missed", Map.of("missed", session.missed, "lifetime", tracker.lifetime() / 1000.0));
                if (settings.get(MISS_CHAT)) alerts.chat("Glyph exploded (" + session.missed + " this session)");
            }
            case GlyphTracker.Gone ignored -> { }
        }
    }

    private void refresh(long now) {
        List<GlyphTracker.Glyph> placed = snapshot == null ? List.of() : snapshot.glyphs();
        count.set((long) placed.size());
        if (placed.isEmpty()) {
            seconds.clear();
            distance.clear();
            inReach.clear();
        } else {
            var nearest = placed.getFirst();
            seconds.set(round(nearest.left(now)));
            mobs.player().ifPresent(player -> {
                double meters = player.distanceTo(nearest.center());
                distance.set(round(meters));
                double reach = settings.get(REACH_TENTHS) / 10.0;
                inReach.set(meters <= reach);
                if (settings.get(URGENT) && now >= nextPing && placed.stream().anyMatch(g ->
                        g.left(now) > 0 && g.left(now) < 2 && player.distanceTo(g.center()) > reach)) {
                    alerts.sound(Alerts.Sound.PING);
                    nextPing = now + 1000;
                }
            });
        }
        if (!mobs.blocksAvailable()) state.set("unavailable");
        else if (snapshot == null || snapshot.state().equals("none")) state.clear();
        else state.set(snapshot.state());

        var draw = new ArrayList<Shape>();
        if (snapshot != null && !snapshot.state().equals("none")) drawGlyphs(draw, now);
        shapes.set(draw);
        var marks = new ArrayList<Shape>();
        if (settings.get(SHOW_SKULLS) && !live.isEmpty()) {
            int color = ColorCode.of(settings.get(SKULL_COLOR), SKULL_COLOR);
            for (var skull : live) {
                var p = skull.position().add(0, SKULL_OFFSET, 0);
                marks.add(new Shape.Outline(Box.around(p, .7, .7), color, false, false));
                marks.add(new Shape.Label(p.add(0, .8, 0), "Head", color, false, true));
            }
        }
        skullMarks.set(marks);
    }

    private void drawGlyphs(List<Shape> draw, long now) {
        int color = ColorCode.of(settings.get(GLYPH_COLOR), GLYPH_COLOR);
        if (settings.get(MARKER)) {
            for (var glyph : snapshot.glyphs()) {
                var p = glyph.block();
                var box = Box.block((int) p.x(), (int) p.y(), (int) p.z());
                draw.add(new Shape.Outline(box.grow(.02), color, true, false));
                draw.add(new Shape.Beam(p.add(.5, 0, .5), color));
                draw.add(new Shape.Label(glyph.center().add(0, 1.2, 0),
                        "Glyph " + round(glyph.left(now)) + "s", color, false, true));
            }
            for (var path : snapshot.trails()) {
                draw.add(new Shape.Label(path.getLast().add(0, 2, 0), "Glyph", color, false, false));
                for (int i = 1; i < path.size(); i++) {
                    draw.add(new Shape.Line(path.get(i - 1), path.get(i), color, false));
                }
            }
            if (snapshot.held()) {
                double height = boss.box().map(box -> box.max().y() - boss.position().y()).orElse(2.9);
                draw.add(new Shape.Label(boss.position().add(0, height + .5, 0), "Glyph in hand", color, false, false));
            }
        }
        if (settings.get(LINE) && mobs.player().isPresent()) {
            var eye = mobs.player().get().add(0, 1.62, 0);
            if (!snapshot.glyphs().isEmpty()) {
                draw.add(new Shape.Line(eye, snapshot.glyphs().getFirst().center(), color, false));
            } else if (!snapshot.trails().isEmpty()) {
                draw.add(new Shape.Line(eye, snapshot.trails().getFirst().getLast(), color, false));
            }
        }
    }
}
