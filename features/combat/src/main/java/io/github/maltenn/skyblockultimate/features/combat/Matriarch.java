package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.MatriarchPiles.Pile;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;

/** Display-only Heavy Pearl route and profile timer. */
@RegisterFeature(id = "combat.matriarch", islands = {"crimson_isle"})
public final class Matriarch implements Feature {
    private static final String ID = "combat.matriarch";
    static final ValueKey<Boolean> IN_BELLY = ValueKey.of(ID + "_in_belly", Boolean.class);
    private static final int NEXT = 0xC05AA9FF;
    private static final int OTHER = 0x7053D18B;
    private static final int LINE = 0xB05AA9FF;
    /** Above the tonsils, where the Belly ends: SkyHanni-REPO CRIMSON_ISLE.json node 2621 (MIT), at foot height. */
    static final Vec3 MOUTH = new Vec3(-540.5, 37, -888.5);
    /** A way that starts further from the pile was not found from there. */
    private static final double BESIDE = 8;
    /** The mapped ways out dip by up to 3 blocks between ledges. */
    private static final double DIP = 4;

    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> ROUTE = Setting.toggle(ID + ".route", true);
    public static final Setting<Long> NEAR = Setting.wholeNumber(ID + ".near", 8, 3, 16);
    public static final Setting<Boolean> DONE_TITLE = Setting.toggle(ID + ".done_title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final Setting<Boolean> LAIR_LINE = Setting.toggle(ID + ".lair_line", true);
    public static final Setting<Boolean> READY_LINE = Setting.toggle(ID + ".ready_line", true);
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(ID + ".death_cooldown_minutes", 10, 1, 60);
    public static final Setting<String> TEXTURES = Setting.text(ID + ".pearl_textures", "");

    private final MatriarchPiles piles = new MatriarchPiles();
    private final Set<String> textures = new HashSet<>();
    private Values values;
    private Settings settings;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private WalkedPaths.Trail trail;
    private WayLine exit;
    private GuideLines.Line ground;
    private Route judged = Route.NONE;
    private boolean climbs;
    private Prices prices;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private MatriarchClock clock;
    private Subscription need;
    private Subscription bodies;
    private ValuePublisher<Boolean> belly;
    private ValuePublisher<String> source, state;
    private ValuePublisher<Long> left, seconds, readyIn, today, session, coins;
    private Instant start, exited;
    private boolean seenArea, inLair, entered, done, died;
    private long taken;
    private Vec3 drawnFrom;
    private List<Pile> drawn = List.of();

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        trail = context.service(WalkedPaths.class).trail();
        exit = new WayLine(context);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.ESCAPE, this::lead));
        context.own(this::release);
        belly = context.own(values.publish(IN_BELLY));
        source = publisher(context, "pile_source", String.class);
        state = publisher(context, "state", String.class);
        left = publisher(context, "piles", Long.class);
        seconds = publisher(context, "belly_seconds", Long.class);
        readyIn = publisher(context, "ready_in", Long.class);
        today = publisher(context, "pearls_today", Long.class);
        session = publisher(context, "pearls_session", Long.class);
        coins = publisher(context, "value_session", Long.class);

        travel();
        load();
        profiled = values.get(SkyblockValues.PROFILE_ID).isPresent();
        configureTextures();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> {
            // Only another profile ends the visit: the first id comes after the area.
            if (profiled) travel();
            profiled = true;
            load();
        })));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.AREA, area -> area(area.orElse(""))));
        context.own(settings.onChange(TEXTURES, ignored -> configureTextures()));
        for (var setting : List.of(ROUTE, OUTLINE)) {
            context.own(settings.onChange(setting, ignored -> {
                drawnFrom = null;
                if (start == null) return;
                if (!done && !died) mobs.player().ifPresent(this::draw);
                lead();
            }));
        }
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MatriarchPatterns.CUBS, match -> bonus(match.group("count"))));
        context.own(chat.on(context.featureId(), MatriarchPatterns.DEATH, ignored -> death()));
        context.on(MobsUpdated.class, ignored -> scan());
        context.scheduler().every(20, this::tick);
        values.get(SkyblockValues.AREA).ifPresent(this::area);
    }

    private <T> ValuePublisher<T> publisher(FeatureContext context, String key, Class<T> type) {
        return context.own(values.publish(ValueKey.of(ID + "_" + key, type)));
    }

    private boolean onIsland() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("crimson_isle");
    }

    private boolean profiled;

    private void load() {
        clock = MatriarchClock.restore(tracker.label("clock").orElse(""), time.instant());
        publish(time.instant());
    }

    private void configureTextures() {
        textures.clear();
        textures.addAll(HeadSkins.HEAVY_PEARL);
        var tokens = new StringTokenizer(settings.get(TEXTURES), ",");
        while (tokens.hasMoreTokens()) {
            String hash = tokens.nextToken().strip();
            if (!hash.isEmpty()) textures.add(hash);
        }
        if (start != null) {
            piles.forgetPiles();
            scan();
        }
    }

    private void travel() {
        leave();
        exited = null;
        seenArea = false;
        inLair = false;
        if (onIsland()) belly.set(false);
        else belly.clear();
    }

    private void area(String name) {
        if (!onIsland() || name.isBlank()) {
            travel();
            return;
        }
        Instant now = time.instant();
        boolean lair = MatriarchPatterns.LAIR.compiled().matcher(name).matches();
        if (MatriarchPatterns.BELLY.compiled().matcher(name).matches()) {
            if (start == null) {
                start = now;
                exited = null;
                entered = done = died = false;
                taken = 0;
                clock.advance(now);
                clock.enter();
                tracker.add("visits", 1);
                need = mobs.need();
                bodies = mobs.watchBodies(Set.of(MatriarchPiles.SLIME));
                belly.set(true);
                left.set(0L);
                seconds.set(0L);
                publish(now);
            }
        } else if (start != null) {
            leave();
            exited = now;
        }
        if (lair && !inLair && seenArea && settings.get(LAIR_LINE) && clock.remind(now)) {
            alerts.line("Heavy Pearls in " + waitText(clock.remaining(now)), 4);
            tracker.setLabel("clock", clock.save());
        }
        seenArea = true;
        inLair = lair;
    }

    private static String waitText(long s) {
        return s >= 600 && s < 3600 ? SkyblockCalendar.rough(s) : SkyblockCalendar.countdown(s);
    }

    private void release() {
        if (bodies != null) bodies.close();
        if (need != null) need.close();
        bodies = need = null;
    }

    private void leave() {
        release();
        start = null;
        piles.reset();
        drawnFrom = null;
        drawn = List.of();
        shapes.set(List.of());
        exit.hide();
        ground.rest();
        belly.set(false);
        left.clear();
        source.clear();
        seconds.clear();
    }

    private void tick() {
        if (!onIsland()) return;
        Instant now = time.instant();
        long before = clock.today();
        String reason = clock.advance(now);
        if (start != null) {
            seconds.set(Duration.between(start, now).toSeconds());
            if (piles.pending()) scan();
            announceEntry(now);
        }
        if (reason != null || before != clock.today()) tracker.setLabel("clock", clock.save());
        publishValues(now);
        if (reason != null) {
            if (settings.get(READY_LINE)) alerts.line("Heavy Pearls ready", 4);
            fire("ready", Map.of("reason", reason));
        }
    }

    private void announceEntry(Instant now) {
        if (!entered && (piles.next() != null || !now.isBefore(start.plusSeconds(3)))) {
            entered = true;
            fire("entered", Map.of("piles", piles.route().size()));
        }
    }

    private void scan() {
        if (start == null || died || mobs.player().isEmpty()) return;
        if (!done) read();
        lead();
    }

    private void read() {
        Vec3 feet = mobs.player().orElseThrow();
        Instant now = time.instant();
        var ends = piles.read(mobs.heads(), textures, mobs.bodies(), mobs.bodiesAvailable(), feet, now,
                settings.get(NEAR));
        int count = piles.route().size();
        left.set((long) count);
        if (count == 0) source.clear();
        else source.set(piles.next().source());
        draw(feet);
        announceEntry(now);
        int remaining = count + ends.size();
        for (var end : ends) {
            remaining--;
            if (!end.near()) continue;
            collect(1, now);
            fire("pearl", Map.of("left", remaining));
            if (remaining == 0) {
                done = true;
                clock.clear(now);
                publish(now);
                if (settings.get(DONE_TITLE)) alerts.title("Pearls done · exit", 2);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                fire("done", Map.of("pearls", taken, "seconds", Duration.between(start, now).toSeconds()));
            }
        }
    }

    /**
     * The way out: faint from the last pile while some are left, then from the player. It goes before every other
     * line, also one the player asked for: the acid rises, and that line does not know the way out.
     */
    private void lead() {
        var last = piles.route().isEmpty() ? null : piles.route().getLast();
        if (start == null || died || !settings.get(ROUTE) || !done && last == null) {
            exit.hide();
            ground.rest();
            return;
        }
        if (done) {
            mobs.player().ifPresent(feet -> {
                Route way = trail.to(feet, MOUTH);
                boolean up = climbs(way) && !way.isEmpty();
                ground.lead(up);
                exit.show(up ? way : Route.NONE, null, LINE);
            });
            return;
        }
        Vec3 centre = last.centre(), foot = new Vec3(centre.x(), last.box().min().y(), centre.z());
        Route way = trail.to(foot, MOUTH);
        boolean ours = !way.isEmpty() && way.points().getFirst().distanceTo(foot) <= BESIDE && climbs(way);
        ground.lead(ours);
        exit.show(ours ? way : Route.NONE, centre, Route.faint(LINE));
    }

    private boolean climbs(Route way) {
        if (way != judged) {
            judged = way;
            climbs = !descends(way);
        }
        return climbs;
    }

    /** Whether a way leads back down, towards the acid. Ground the player walked can. */
    static boolean descends(Route way) {
        double top = Double.NEGATIVE_INFINITY;
        for (Vec3 point : way.points()) {
            top = Math.max(top, point.y());
            if (top - point.y() > DIP) return true;
        }
        return false;
    }

    private void draw(Vec3 feet) {
        if (drawnFrom != null && drawnFrom.distanceTo(feet) <= 1 && drawn.equals(piles.route())) return;
        drawnFrom = feet;
        drawn = piles.route();
        var marks = new ArrayList<Shape>();
        Vec3 previous = feet.add(0, 1, 0);
        for (var pile : drawn) {
            if (settings.get(OUTLINE)) {
                marks.add(new Shape.Outline(pile.box(), pile == piles.next() ? NEXT : OTHER, false, false));
            }
            if (settings.get(ROUTE)) marks.add(new Shape.Line(previous, pile.centre(), LINE, false));
            previous = pile.centre();
        }
        shapes.set(marks);
    }

    private boolean recent(Instant now, long grace) {
        return onIsland() && (start != null || exited != null && !now.isAfter(exited.plusSeconds(grace)));
    }

    private void bonus(String text) {
        Instant now = time.instant();
        if (!recent(now, 10)) return;
        long count;
        try {
            count = Long.parseLong(text);
        } catch (NumberFormatException invalid) {
            return;
        }
        tracker.add("bonus", count);
        collect(count, now);
        fire("bonus", Map.of("count", count));
    }

    private void collect(long count, Instant now) {
        clock.advance(now);
        clock.collect(count);
        taken += count;
        tracker.add("pearls", count);
        publish(now);
    }

    private void death() {
        Instant now = time.instant();
        if (died || !recent(now, 3)) return;
        died = true;
        long minutes = settings.get(COOLDOWN);
        clock.advance(now);
        clock.die(now, minutes);
        tracker.add("deaths", 1);
        if (start != null) {
            piles.forgetPiles();
            shapes.set(List.of());
            exit.hide();
            ground.rest();
            source.clear();
            left.set(0L);
        }
        publish(now);
        fire("died", Map.of("pearls", taken, "cooldown_minutes", minutes));
    }

    private void publish(Instant now) {
        tracker.setLabel("clock", clock.save());
        publishValues(now);
    }

    private void publishValues(Instant now) {
        if (clock.state() == MatriarchClock.State.UNKNOWN) state.clear();
        else state.set(clock.state().name().toLowerCase(Locale.ROOT));
        if (clock.remaining(now) > 0) readyIn.set(clock.remaining(now));
        else readyIn.clear();
        today.set(clock.today());
        long pearls = (long) tracker.session("pearls");
        session.set(pearls);
        var price = prices.worthOf(MatriarchPiles.ITEM);
        if (price.isPresent()) coins.set(Math.round(pearls * price.getAsDouble()));
        else coins.clear();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of(ID + "_" + suffix), fields);
    }
}
