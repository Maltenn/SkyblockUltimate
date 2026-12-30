package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

@RegisterFeature(id = "combat.ashfang", islands = {"crimson_isle"})
public final class Ashfang implements Feature {
    private static final String ID = "combat.ashfang";
    private static final CrimsonBoss BOSS = CrimsonBoss.ASHFANG;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> SOULS = Setting.toggle(ID + ".souls", true);
    public static final Setting<Boolean> ORBS = Setting.toggle(ID + ".orbs", true);
    public static final Setting<String> MARK = MarkStyle.seen(ID + ".mark", MarkStyle.OUTLINE);
    public static final Setting<Boolean> BLAZES = Setting.toggle(ID + ".blazes", true);
    public static final Setting<Boolean> RECALL = Setting.toggle(ID + ".recall", true).more();
    public static final Setting<Boolean> FREEZE = Setting.toggle(ID + ".freeze", true).more();
    public static final Setting<Boolean> ORB_LINE = Setting.toggle(ID + ".orb_line", true);
    public static final Setting<Boolean> ORB_SOUND = Setting.toggle(ID + ".orb_sound", false);
    public static final Setting<Long> ORB_WARN = Setting.wholeNumber(ID + ".orb_warn", 4, 2, 8);
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle(ID + ".hide_particles", false);
    public static final Setting<Boolean> KILL_LINE = Setting.toggle(ID + ".kill_line", true).more();
    public static final Setting<String> SOUL_COLOR = Setting.color(ID + ".soul_color", "FF55FF55").onlyIf(SOULS);
    public static final Setting<String> ORB_COLOR = Setting.color(ID + ".orb_color", "FFFF5555").onlyIf(ORBS);
    public static final Setting<String> FOLLOWER_COLOR = Setting.color(ID + ".follower_color", "FF8A8A8A").onlyIf(BLAZES);
    public static final Setting<String> UNDERLING_COLOR = Setting.color(ID + ".underling_color", "FFFF5555").onlyIf(BLAZES);
    public static final Setting<String> ACOLYTE_COLOR = Setting.color(ID + ".acolyte_color", "FF5599FF").onlyIf(BLAZES);
    public static final Setting<String> SOUL_TEXTURES = Setting.text(ID + ".soul_textures", "");
    public static final Setting<String> ORB_TEXTURES = Setting.text(ID + ".orb_textures", "");

    static final ValueKey<AshfangCard> CARD = key("card", AshfangCard.class);
    static final ValueKey<Boolean> RECENT = key("recent", Boolean.class);
    static final ValueKey<String> STATE = key("state", String.class);

    private static <T> ValueKey<T> key(String name, Class<T> type) {
        return ValueKey.of(ID + "_" + name, type);
    }

    private final List<Runnable> publishers = new ArrayList<>();
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private Mobs mobs;
    private PlayerPosition player;
    private WorldShapes.Handle shapes;
    private Subscription need;
    private RenderLimits.Handle limits;
    private Vec3 cleared;
    private AshfangFight fight;
    private AshfangScan scan;
    private AshfangScan.Frame frame = AshfangScan.Frame.EMPTY;
    private Set<String> souls, orbs;
    private boolean baseline;
    private AshfangCard card;
    private long now;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        limits = context.own(context.service(RenderLimits.class).apply(RenderLimits.Limits.NONE));
        cleared = null;
        context.own(this::release);
        context.own(settings.onChange(HIDE_PARTICLES, ignored -> particles()));
        textures();
        for (var setting : List.of(SOUL_TEXTURES, ORB_TEXTURES))
            context.own(settings.onChange(setting, ignored -> textures()));
        register(context);
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND))
            context.own(values.observe(key, ignored -> reset(fight.stats)));
        context.own(values.observe(SkyblockValues.AREA, ignored -> demand()));
        context.on(MobsUpdated.class, ignored -> read());
        context.on(MobDied.class, death -> {
            if (need == null || baseline) return;
            if (BOSS.displayName().equals(death.name())) kill();
            else if (fight.active()) scan.died(death.id(), clock.millis());
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CrimsonPatterns.DOWN, match -> {
            if (BOSS.displayName().equalsIgnoreCase(match.group("name"))) kill();
        }));
        context.own(chat.on(context.featureId(), AshfangPatterns.OWN_DEATH, match -> {
            if (need != null && fight.active()) {
                fight.deaths++;
                publish();
            }
        }));
        context.own(chat.on(context.featureId(), AshfangPatterns.FREEZE, match -> {
            if (need == null) return;
            boolean started = fight.freeze(clock.millis(), baseline);
            publish();
            if (!baseline && fight.active()) {
                if (started) fire("started", Map.of());
                fire("frozen", Map.of());
            }
        }));
        context.scheduler().every(20, () -> {
            demand();
            if (fight.active() || fight.state == AshfangFight.State.DONE) {
                fight.tick(clock.millis());
                publish();
            }
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 30).name("hud." + ID)
                .placement(Placement.below(Id.of("combat.rescue"), 4))
                .show(Show.WHEN_ACTIVE).activity(STATE, RECENT)
                .happening(r -> r.get(STATE).orElse("").equals("on") || r.get(RECENT).orElse(false))
                .content(AshfangCard::content).preview(CARD, AshfangCard.PREVIEW).build()));
    }

    private void textures() {
        souls = AshfangTextures.with(AshfangTextures.KNOWN_SOUL, settings.get(SOUL_TEXTURES));
        orbs = AshfangTextures.with(AshfangTextures.KNOWN_ORB, settings.get(ORB_TEXTURES));
    }

    private void load() {
        reset(AshfangFight.Stats.decode(tracker.label("fights").orElse("")));
    }

    private void reset(AshfangFight.Stats stats) {
        release();
        fight = new AshfangFight(stats);
        demand();
        publish();
    }

    private void release() {
        if (need != null) need.close();
        need = null;
        baseline = true;
        frame = AshfangScan.Frame.EMPTY;
        shapes.set(List.of());
        particles();
    }

    /** All of them, but only around Ashfang and only while the fight runs. */
    private void particles() {
        Vec3 next = need != null && fight != null && fight.active() && settings.get(HIDE_PARTICLES) && frame.boss() != null
                ? frame.boss().position() : null;
        // Souls are flung about for a second without Ashfang in a reading: keep the last place.
        if (next == null && cleared != null && need != null && fight.active() && settings.get(HIDE_PARTICLES)) return;
        if (next == null ? cleared == null : cleared != null && cleared.distanceTo(next) < 2) return;
        cleared = next;
        limits.set(next == null ? RenderLimits.Limits.NONE : RenderLimits.Limits.of(
                RenderLimits.Local.particles(Set.of(new RenderLimits.Spot(next, 24, Set.of())))));
    }

    private void demand() {
        boolean here = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("crimson_isle")
                && (BOSS.zone().equals(values.get(SkyblockValues.AREA).orElse(""))
                || player.feet().filter(p -> p.distanceTo(BOSS.seed().orElseThrow()) <= 40).isPresent());
        if (here && need == null) {
            scan = new AshfangScan();
            need = mobs.need();
        } else if (!here && need != null) {
            release();
            fight.baseline();
            publish();
        }
    }

    private void read() {
        if (need == null || mobs.player().isEmpty()) return;
        long at = clock.millis();
        frame = scan.read(mobs.nearby(), mobs.heads(), mobs.player().orElseThrow(), at, souls, orbs);
        var changes = fight.read(frame, at, settings.get(ORB_WARN), baseline);
        if (fight.active()) {
            var colors = new AshfangScan.Colors(color(FOLLOWER_COLOR), color(UNDERLING_COLOR),
                    color(ACOLYTE_COLOR), color(SOUL_COLOR), color(ORB_COLOR));
            shapes.set(frame.shapes(colors, settings.get(BLAZES), settings.get(SOULS), settings.get(ORBS)));
            if (changes.delivered()) save("souls");
            publish();
            if (changes.started()) fire("started", Map.of());
            if (changes.delivered()) fire("soul_delivered", Map.of());
            if (changes.seenRecall()) fire("recall", Map.of("seen", true));
            for (double distance : changes.warnings()) {
                fire("orb_close", Map.of("distance", distance));
                if (settings.get(ORB_LINE)) alerts.urgent("Gravity Orb close", 2);
                if (settings.get(ORB_SOUND)) alerts.sound(Alerts.Sound.WARNING);
            }
        }
        baseline = false;
    }

    private int color(Setting<String> key) { return ColorCode.of(settings.get(key), key); }

    private void save(String counter) {
        tracker.add(counter, 1);
        tracker.setLabel("fights", fight.stats.encode());
    }

    private void kill() {
        if (need == null || baseline || !fight.kill(clock.millis())) return;
        save("kills");
        scan = new AshfangScan();
        publish();
        fire("killed", Map.of("seconds", fight.elapsed(now) / 1000, "souls", fight.delivered,
                "best", fight.stats.bestMs / 1000));
        if (settings.get(KILL_LINE)) alerts.line("Ashfang · " + recap(), 4);
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of(ID + "_" + suffix), fields);
    }

    private String recap() {
        return (fight.timed ? "Killed in " + AshfangCard.duration(fight.elapsed(now) / 1000) : "Killed")
                + (fight.stats.timed == 0 ? "" : " · best " + AshfangCard.duration(fight.stats.bestMs / 1000));
    }

    private void publish() {
        now = clock.millis();
        if (!fight.active()) shapes.set(List.of());
        particles();
        card = need != null && settings.get(HUD) && (fight.active() || fight.recent(now)) ? snapshot() : null;
        publishers.forEach(Runnable::run);
        if (fight.due(now) && !baseline) fire("recall", Map.of("seen", false));
    }

    private AshfangCard snapshot() {
        long dps = Math.round(fight.rate.perSecond(Instant.ofEpochMilli(now)).orElse(0));
        return new AshfangCard(fight.health, fight.maximum, fight.elapsed(now) / 1000,
                settings.get(RECALL) ? fight.recall(now) : -1, settings.get(FREEZE) ? fight.frozen(now) : 0,
                frame.souls().size(), fight.delivered, frame.count("Follower"), frame.count("Underling"),
                frame.count("Acolyte"), dps, dps > 0 ? Math.round((double) fight.health / dps) : 0,
                fight.deaths, tracker.perHour("kills"), fight.active() ? null : recap());
    }

    private <T> void bind(FeatureContext context, ValueKey<T> key, Supplier<T> read) {
        var out = context.own(values.publish(key));
        publishers.add(() -> {
            T value = need != null && (fight.active() || fight.recent(now)) ? read.get() : null;
            if (value == null) out.clear();
            else out.set(value);
        });
    }

    private <T> void live(FeatureContext context, String name, Class<T> type, Supplier<T> read) {
        bind(context, key(name, type), () -> fight.active() ? read.get() : null);
    }

    private void register(FeatureContext c) {
        bind(c, CARD, () -> card);
        bind(c, RECENT, () -> fight.recent(now));
        bind(c, STATE, () -> fight.active() ? "on" : "done");
        bind(c, key("kills", Long.class), () -> fight.stats.kills);
        bind(c, key("best_seconds", Long.class), () -> fight.stats.timed == 0 ? null : fight.stats.bestMs / 1000);
        bind(c, key("average_seconds", Long.class), () -> fight.stats.timed == 0 ? null : fight.stats.averageMs() / 1000);
        live(c, "health", Long.class, () -> fight.health > 0 ? fight.health : null);
        live(c, "max_health", Long.class, () -> fight.maximum > 0 ? fight.maximum : null);
        live(c, "fight_seconds", Long.class, () -> fight.elapsed(now) / 1000);
        live(c, "recall_seconds", Double.class, () -> fight.recall(now) < 0 ? null : fight.recall(now) / 1000.);
        live(c, "souls", Long.class, () -> (long) frame.souls().size());
        live(c, "souls_delivered", Long.class, () -> fight.delivered);
        live(c, "orbs", Long.class, () -> (long) frame.orbs().size());
        live(c, "nearest_orb", Double.class, () -> frame.orbs().isEmpty() ? null : frame.nearestOrb());
        live(c, "followers", Long.class, () -> frame.count("Follower"));
        live(c, "underlings", Long.class, () -> frame.count("Underling"));
        live(c, "acolytes", Long.class, () -> frame.count("Acolyte"));
        live(c, "frozen", Boolean.class, () -> fight.frozen(now) > 0);
        live(c, "frozen_ms", Long.class, () -> fight.frozen(now));
        live(c, "soul_candidate", String.class, () -> fight.candidate);
    }
}
