package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

@RegisterFeature(id = "combat.void_laser", islands = {"the_end", "combat_3"})
public final class VoidLaser implements Feature {
    private static final String PREFIX = "combat.void_laser.";
    /** Show a title when the laser begins. */
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    /** Sound a warning when the laser begins. */
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    /** Show a line and ping when the laser ends. */
    public static final Setting<Boolean> END_ALERT = Setting.toggle(PREFIX + "end_alert", true);
    /** Warn before a Tier IV laser. */
    public static final Setting<Boolean> SOON = Setting.toggle(PREFIX + "soon", true);
    /** Warn within this percentage of maximum health. */
    public static final Setting<Long> SOON_PERCENT = Setting.wholeNumber(PREFIX + "soon_percent", 3, 1, 15);
    /** Float the countdown above your boss. */
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    /** Countdown text colour in ARGB. */
    public static final Setting<String> LABEL_COLOR = Setting.color(PREFIX + "label_color", "FF7DCFFF").onlyIf(LABEL);
    /** Initial length in tenths of a second. */
    public static final Setting<Long> LASER_TENTHS = Setting.wholeNumber(PREFIX + "laser_tenths", 80, 40, 150);
    /** Use the median of measured lasers. */
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    /** Estimate from stationary health if seats cannot be read. */
    public static final Setting<Boolean> ESTIMATE = Setting.toggle(PREFIX + "estimate", true).more();
    /** Tier IV laser points as fractions of maximum health. */
    public static final Setting<String> LASER_AT = Setting.text(PREFIX + "laser_at", LaserThresholds.DEFAULT);

    public static final ValueKey<String> STATE = ValueKey.of("slayer.void_laser_state", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("slayer.void_laser_seconds", Double.class);
    public static final ValueKey<Double> LENGTH = ValueKey.of("slayer.void_laser_length", Double.class);
    public static final ValueKey<Long> INDEX = ValueKey.of("slayer.void_laser_index", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("slayer.void_laser_total", Long.class);
    public static final ValueKey<Long> NEXT_HEALTH = ValueKey.of("slayer.void_laser_next_health", Long.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("slayer.void_laser_source", String.class);
    public static final ValueKey<Boolean> LEARNED = ValueKey.of("slayer.void_laser_learned", Boolean.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("slayer.void_lasers_session", Long.class);
    public static final ValueKey<Double> LAST_SECONDS = ValueKey.of("slayer.void_laser_last_seconds", Double.class);
    public static final ValueKey<String> FIGHT_PHASE = ValueKey.of("slayer.void_fight_phase", String.class);

    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();
    private static final class Session {
        final LaserTiming timing = new LaserTiming();
        String profile;
        long ended;
        Double last;
    }

    private ValuePublisher<String> state;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Double> length;
    private ValuePublisher<Long> index;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> nextHealth;
    private ValuePublisher<String> source;
    private ValuePublisher<Boolean> learned;
    private ValuePublisher<Long> ended;
    private ValuePublisher<Double> lastSeconds;
    private ValuePublisher<String> fightPhase;
    private Values values;
    private Mobs mobs;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription ticker;
    private WorldShapes.Handle shapes;
    private Session session;
    private final LaserPhase phase = new LaserPhase();
    private List<Double> thresholds;
    private LaserPhase.Options options;
    private LaserPhase.Snapshot snapshot;
    private Mob boss;
    private long missingSince = -1;
    private long nextSound;
    private boolean leaving;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        values = context.service(Values.class);
        state = context.own(values.publish(STATE));
        seconds = context.own(values.publish(SECONDS));
        length = context.own(values.publish(LENGTH));
        index = context.own(values.publish(INDEX));
        total = context.own(values.publish(TOTAL));
        nextHealth = context.own(values.publish(NEXT_HEALTH));
        source = context.own(values.publish(SOURCE));
        learned = context.own(values.publish(LEARNED));
        ended = context.own(values.publish(SESSION));
        lastSeconds = context.own(values.publish(LAST_SECONDS));
        fightPhase = context.own(values.publish(FIGHT_PHASE));
        thresholds = LaserThresholds.parse(settings.get(LASER_AT));
        context.own(settings.onChange(LASER_AT, text -> {
            thresholds = LaserThresholds.parse(text);
            reconfigure();
        }));
        for (var setting : List.of(LABEL, LABEL_COLOR, LEARN, LASER_TENTHS, ESTIMATE, SOON_PERCENT)) {
            context.own(settings.onChange(setting, ignored -> reconfigure()));
        }
        session = SESSIONS.computeIfAbsent(values, ignored -> new Session());
        profile(values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> leave()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> leave()));
        context.on(MobDied.class, event -> {
            if (boss != null && boss.id() == event.id()) reset();
        });
        context.on(MobsUpdated.class, ignored -> read());
    }

    private void profile(Optional<String> id) {
        leave();
        if (id.isPresent() && !id.get().equals(session.profile)) {
            session = new Session();
            session.profile = id.get();
            SESSIONS.put(values, session);
        }
        ended.set(session.ended);
        if (session.last == null) lastSeconds.clear();
        else lastSeconds.set(session.last);
    }

    /** Walking away from a laser is not its end: nothing is said or counted. */
    private void leave() {
        leaving = true;
        reset();
        leaving = false;
    }

    private void reset() {
        if (boss == null) return;
        boss = null;
        missingSince = -1;
        publish(phase.gone(clock.millis()));
        length.clear();
        learned.clear();
    }

    private void read() {
        long now = clock.millis();
        if (mobs.player().isEmpty() || missingSince >= 0 && now - missingSince > 2000) reset();
        var own = mobs.ownBoss().filter(m -> m.name().equalsIgnoreCase("Voidgloom Seraph"));
        if (own.isEmpty()) {
            if (boss != null && missingSince < 0) {
                missingSince = now;
                shapes.set(List.of());
            }
            return;
        }
        boss = own.get();
        missingSince = -1;
        update(now, true);
    }

    private void reconfigure() {
        if (boss != null && missingSince < 0) update(clock.millis(), false);
    }

    private void update(long now, boolean newRead) {
        int tier = switch (values.get(SlayerTracker.BOSS).orElse("")) {
            case "Voidgloom Seraph IV" -> 4;
            case "Voidgloom Seraph III" -> 3;
            case "Voidgloom Seraph II" -> 2;
            case "Voidgloom Seraph I" -> 1;
            default -> 0;
        };
        var sample = new LaserPhase.Sample(now, boss.id(), mobs.riding(boss.id()), mobs.ridingAvailable(),
                boss.health(), boss.maxHealth(), BossHighlight.phase(boss.lines()).isPresent(), tier);
        options = new LaserPhase.Options(thresholds, settings.get(SOON_PERCENT), settings.get(ESTIMATE), duration());
        publish(phase.update(sample, options, newRead));
    }

    private double duration() {
        long tenths = settings.get(LASER_TENTHS);
        return settings.get(LEARN) ? session.timing.length(tenths) : tenths / 10.0;
    }

    private void publishTiming() {
        length.set(duration());
        learned.set(settings.get(LEARN) && session.timing.learned());
    }

    private void publish(LaserPhase.Snapshot current) {
        snapshot = current;
        var events = leaving ? List.<LaserPhase.Event>of() : current.events();
        for (var event : events) {
            if (event instanceof LaserPhase.Ended e) {
                ended.set(++session.ended);
                if (e.measured()) {
                    session.last = e.lastedSeconds();
                    lastSeconds.set(session.last);
                    session.timing.add(session.last);
                }
            }
        }
        if (boss == null) fightPhase.clear();
        else {
            publishTiming();
            fightPhase.set(current.stage().name().toLowerCase(Locale.ROOT));
        }
        current.healthToNext().ifPresentOrElse(nextHealth::set, nextHealth::clear);
        if (current.stage() == LaserPhase.Stage.LASER) {
            state.set("laser");
            source.set(current.source().name().toLowerCase(Locale.ROOT));
            index.set((long) current.index());
            if (current.total() > 0) total.set((long) current.total());
            else total.clear();
            if (ticker == null) ticker = scheduler.every(2, this::refresh);
            refresh();
        } else {
            if (ticker != null) {
                ticker.close();
                ticker = null;
                shapes.set(List.of());
            }
            seconds.clear();
            source.clear();
            index.clear();
            total.clear();
            if (current.healthToNext().isPresent() && current.healthToNext().getAsLong()
                    <= options.margin(boss.maxHealth().orElseThrow())) {
                state.set("soon");
            } else state.clear();
        }
        for (var event : events) handle(event);
    }

    private void refresh() {
        long now = clock.millis();
        if (missingSince >= 0 && now - missingSince > 2000) {
            reset();
            return;
        }
        double left = round(phase.left(now, duration()));
        seconds.set(left);
        if (missingSince >= 0 || !settings.get(LABEL)) {
            shapes.set(List.of());
            return;
        }
        double height = boss.box().map(box -> box.max().y() - boss.position().y()).orElse(2.9);
        String text = "Laser " + display(left, snapshot.source() == LaserPhase.Source.HEALTH,
                snapshot.index(), snapshot.total());
        shapes.set(List.of(new Shape.Label(boss.position().add(0, height + .6, 0), text,
                ColorCode.of(settings.get(LABEL_COLOR), LABEL_COLOR), false, false)));
    }

    static String display(double left, boolean estimate, long index, long total) {
        return (estimate ? "~" : "") + left + "s" + (total > 0 ? " · " + index + " of " + total : "");
    }

    private static double round(double seconds) {
        return Math.round(seconds * 10) / 10.0;
    }

    private void sound(Alerts.Sound sound) {
        long now = clock.millis();
        if (now < nextSound) return;
        alerts.sound(sound);
        nextSound = now + 500;
    }

    private void handle(LaserPhase.Event event) {
        switch (event) {
            case LaserPhase.Started e -> {
                triggers.fire(Id.of("slayer.void_laser_start"), Map.of("index", e.index(), "total", e.total(),
                        "seconds", round(e.secondsLeft()), "source", e.source().name().toLowerCase(Locale.ROOT)));
                if (settings.get(TITLE)) alerts.title("Laser", 1.0);
                if (settings.get(SOUND)) sound(Alerts.Sound.WARNING);
            }
            case LaserPhase.Soon e -> {
                triggers.fire(Id.of("slayer.void_laser_soon"), Map.of("index", e.index(), "health_left", e.healthLeft()));
                if (settings.get(SOON)) alerts.urgent("Laser soon · " + SlayerTracker.shortNumber(e.healthLeft()) + " HP", 2);
            }
            case LaserPhase.Ended e -> {
                triggers.fire(Id.of("slayer.void_laser_end"), Map.of("index", e.index(),
                        "lasted", e.lastedSeconds(), "measured", e.measured()));
                if (settings.get(END_ALERT)) {
                    alerts.urgent("Laser over", 1.5);
                    sound(Alerts.Sound.PING);
                }
            }
        }
    }
}
