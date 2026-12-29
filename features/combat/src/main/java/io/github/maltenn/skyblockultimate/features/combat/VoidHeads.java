package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.void_heads", islands = {"the_end", "combat_3"})
public final class VoidHeads implements Feature {
    private static final double CENTER = 1.75; // unverified, middle of the box VoidGlyphs draws
    private static final String PREFIX = "combat.void_heads.";
    public static final Setting<Long> WARN_COUNT = Setting.wholeNumber(PREFIX + "warn_count", 2, 1, 5);
    public static final Setting<Long> WARN_PERCENT = Setting.wholeNumber(PREFIX + "warn_percent", 25, 0, 100);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> GAZE_TENTHS = Setting.wholeNumber(PREFIX + "gaze_tenths", 5, 2, 20);
    public static final Setting<Long> AIM_TOLERANCE_TENTHS =
            Setting.wholeNumber(PREFIX + "aim_tolerance_tenths", 20, 0, 100);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFE0AF68");
    public static final Setting<String> AIM_COLOR = Setting.color(PREFIX + "aim_color", "FF9ECE6A");

    public static final ValueKey<Long> DPS = ValueKey.of("slayer.void_heads_dps", Long.class);
    public static final ValueKey<Double> DPS_PERCENT = ValueKey.of("slayer.void_heads_dps_percent", Double.class);
    public static final ValueKey<Double> OLDEST = ValueKey.of("slayer.void_heads_oldest", Double.class);
    public static final ValueKey<String> AIM = ValueKey.of("slayer.void_heads_aim", String.class);
    public static final ValueKey<Double> GAZE = ValueKey.of("slayer.void_heads_gaze", Double.class);
    public static final ValueKey<Double> WAVE_SECONDS = ValueKey.of("slayer.void_heads_wave_seconds", Double.class);
    public static final ValueKey<Long> WAVES = ValueKey.of("slayer.void_heads_waves", Long.class);
    public static final ValueKey<Long> BROKEN = ValueKey.of("slayer.void_heads_broken", Long.class);
    public static final ValueKey<Double> BEST_CLEAR = ValueKey.of("slayer.void_heads_best_clear", Double.class);
    public static final ValueKey<Double> LAST_CLEAR = ValueKey.of("slayer.void_heads_last_clear", Double.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.void_heads_visible", Boolean.class);

    private static final Map<Values, Session> SESSIONS = new WeakHashMap<>();
    private static final Told TOLD = new Told(Duration.ofMinutes(2));

    private static final class Session {
        String profile;
        long waves, heads, broken;
        Double best, last;
        /** The latest heads and their fight: met again after a restart they are neither a new wave nor news. */
        String fight = "";
        Set<Integer> latest = Set.of();
    }

    private ValuePublisher<Long> dps;
    private ValuePublisher<Double> dpsPercent;
    private ValuePublisher<Double> oldest;
    private ValuePublisher<String> aim;
    private ValuePublisher<Double> gaze;
    private ValuePublisher<Double> waveSeconds;
    private ValuePublisher<Long> waves;
    private ValuePublisher<Long> broken;
    private ValuePublisher<Double> bestClear;
    private ValuePublisher<Double> lastClear;
    private ValuePublisher<Boolean> visible;
    private Session session;
    private Told.News news;
    private boolean resumed;
    private Mobs mobs;
    private PlayerPosition player;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private final HeadWaves wave = new HeadWaves();
    private SkullWatch watch;
    private int bossId;
    private long missingSince = -1;
    private long confirmAt = -1;
    private long hideAt = -1;
    private List<SkullWatch.Skull> live = List.of();
    private Vec3 eye;
    private Look lastLook;
    private SkullWatch.Skull target;
    private OptionalInt targetId = OptionalInt.empty();
    private HeadAim best;
    private Vec3 point;
    private boolean markersDirty;
    private long lastDraw;
    private int lastProgress;
    private boolean lastLine;
    private boolean countHigh, damageHigh;
    private int estimatedCount;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        values = context.service(Values.class);
        news = TOLD.open(context);
        dps = context.own(values.publish(DPS));
        dpsPercent = context.own(values.publish(DPS_PERCENT));
        oldest = context.own(values.publish(OLDEST));
        aim = context.own(values.publish(AIM));
        gaze = context.own(values.publish(GAZE));
        waveSeconds = context.own(values.publish(WAVE_SECONDS));
        waves = context.own(values.publish(WAVES));
        broken = context.own(values.publish(BROKEN));
        bestClear = context.own(values.publish(BEST_CLEAR));
        lastClear = context.own(values.publish(LAST_CLEAR));
        visible = context.own(values.publish(VISIBLE));
        session = SESSIONS.computeIfAbsent(values, ignored -> new Session());
        profile(values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SlayerTracker.BOSS, ignored -> estimatedCount = 0));
        context.own(values.observe(SkyblockValues.MAX_HEALTH, ignored -> estimatedCount = 0));
        context.own(settings.onChange(WARN_COUNT, ignored -> estimatedCount = 0));
        context.own(settings.onChange(WARN_PERCENT, ignored -> estimatedCount = 0));
        context.own(settings.onChange(HUD, enabled -> visible.set(enabled && (!live.isEmpty() || hideAt >= 0))));
        for (var setting : List.of(LINE, LABELS, COLOR, AIM_COLOR)) {
            context.own(settings.onChange(setting, ignored -> markersDirty = true));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.void_heads").hiddenByDefault()
                .name("Nukekubi heads").placement(Placement.below(Id.of("combat.slayer"), 4))
                .show(Show.ALWAYS).content(this::content)
                .preview(VISIBLE, true).preview(VoidGlyphs.SKULLS, 2L).preview(DPS, 8000L)
                .preview(DPS_PERCENT, 32.0).preview(OLDEST, 2.1).preview(AIM, "on").preview(GAZE, .6).build()));
        // Let VoidGlyphs publish a placement on this same read before choosing title versus line.
        context.on(MobsUpdated.class, EventPriority.LATE, ignored -> read());
        context.scheduler().every(2, this::tick);
    }

    private void profile(Optional<String> id) {
        if (id.isPresent() && !id.get().equals(session.profile)) {
            session = new Session();
            session.profile = id.get();
            SESSIONS.put(values, session);
        }
        reset();
        waves.clear();
        broken.clear();
        lastClear.clear();
        bestClear.clear();
        if (session.waves > 0) publishSession();
    }

    private void publishSession() {
        waves.set(session.waves);
        broken.set(session.broken);
        if (session.last != null) {
            lastClear.set(session.last);
            bestClear.set(session.best);
        }
    }

    private void clearLive() {
        live = List.of();
        eye = null;
        select(null);
        draw(List.of());
        countHigh = damageHigh = false;
        estimatedCount = 0;
        dps.clear();
        dpsPercent.clear();
        oldest.clear();
        aim.clear();
        gaze.clear();
        waveSeconds.clear();
        visible.clear();
    }

    private void reset() {
        clearLive();
        wave.reset();
        watch = null;
        missingSince = confirmAt = hideAt = -1;
    }

    private void read() {
        var feet = mobs.player();
        if (feet.isEmpty()) {
            reset();
            return;
        }
        long now = clock.millis();
        if (missingSince >= 0 && now - missingSince >= 2000) reset();
        var own = mobs.ownBoss().filter(m -> m.name().equalsIgnoreCase("Voidgloom Seraph"));
        if (own.isEmpty()) {
            if (watch != null && missingSince < 0) {
                missingSince = now;
                wave.interruptGaze();
                clearLive();
                hideAt = -1;
            }
            return;
        }
        if (watch != null && bossId != own.get().id()) reset();
        bossId = own.get().id();
        missingSince = -1;
        if (watch == null) watch = new SkullWatch(VoidGlyphs.SKIN_SEEN.of(values));
        var skulls = watch.update(mobs.heads(), own, feet, VoidGlyphs.rivals(mobs), HeadSkins.NUKEKUBI,
                settings.get(VoidGlyphs.EXTRA_TEXTURES), settings.get(VoidGlyphs.SKULL_GUESS)).skulls();
        if (skulls.isEmpty()) {
            if (wave.hasHeads()) {
                clearLive();
                confirmAt = now + 1000;
                events(wave.update(live, OptionalInt.empty(), false, now), now);
            }
            return;
        }
        Vec3 nextEye = feet.get().add(0, 1.62, 0);
        if (!live.equals(skulls) || !nextEye.equals(eye)) {
            live = skulls;
            eye = nextEye;
            select(null);
        }
        confirmAt = -1;
        sample(now);
        session.fight = fight();
        session.latest = live.stream().map(SkullWatch.Skull::id).collect(Collectors.toSet());
    }

    private String fight() {
        return values.get(SkyblockValues.SERVER).orElse("") + " " + bossId;
    }

    private void tick() {
        if (live.isEmpty() && missingSince < 0 && confirmAt < 0 && hideAt < 0) return;
        long now = clock.millis();
        if (missingSince >= 0) {
            if (now - missingSince >= 2000) reset();
        } else if (!live.isEmpty()) {
            sample(now);
        } else if (confirmAt >= 0 && now >= confirmAt) {
            confirmAt = -1;
            events(wave.update(live, OptionalInt.empty(), false, now), now);
        } else if (hideAt >= 0 && now >= hideAt) {
            hideAt = -1;
            visible.clear();
        }
    }

    private void events(List<HeadWaves.Event> events, long now) {
        if (events.isEmpty()) return;
        for (var event : events) {
            switch (event) {
                case HeadWaves.WaveStarted start -> {
                    resumed = session.fight.equals(fight())
                            && live.stream().anyMatch(head -> session.latest.contains(head.id()));
                    if (resumed) continue;
                    session.waves++;
                    publishSession();
                    fire("heads_wave", Map.of("count", (long) start.count()));
                }
                case HeadWaves.HeadGone gone -> {
                    if (gone.broken()) {
                        broken.set(++session.broken);
                        fire("head_broken", Map.of("age", gone.age(), "left", (long) gone.countLeft()));
                    }
                }
                case HeadWaves.WaveCleared clear -> {
                    session.heads += clear.heads();
                    session.last = clear.seconds();
                    if (session.best == null || session.last < session.best) session.best = session.last;
                    publishSession();
                    hideAt = now + 3000;
                    visible.set(settings.get(HUD));
                    fire("heads_cleared", Map.of("seconds", clear.seconds(), "heads", (long) clear.heads(),
                            "broken", (long) clear.broken()));
                }
            }
        }
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("slayer.void_" + suffix), fields);
    }

    private void select(Look look) {
        lastLook = look;
        target = null;
        best = null;
        point = null;
        if (look != null) {
            // SkullWatch is nearest first, so keep the first head on an angular tie.
            for (int i = 0; i < live.size(); i++) {
                var skull = live.get(i);
                var center = skull.position().add(0, CENTER, 0);
                var angle = HeadAim.from(eye, look, center);
                if (best == null || angle.error() < best.error()) {
                    best = angle;
                    point = center;
                    target = skull;
                }
            }
        }
        targetId = target == null ? OptionalInt.empty() : OptionalInt.of(target.id());
        markersDirty = true;
    }

    private void sample(long now) {
        Look look = player.look().orElse(null);
        if (!java.util.Objects.equals(lastLook, look)) select(look);
        boolean on = best != null && HeadAim.onTarget(best.error(), eye.distanceTo(point),
                settings.get(AIM_TOLERANCE_TENTHS) / 10.0);
        wave.gazeTenths(settings.get(GAZE_TENTHS));
        events(wave.update(live, targetId, on, now), now);
        hideAt = -1;
        double progress = on ? wave.gaze(target.id()) : 0;
        aim.set(best == null ? "unavailable" : on ? "on" : HeadAim.direction(best.yaw(), best.pitch()));
        gaze.set(progress);
        oldest.set(round(wave.oldestAge(now)));
        waveSeconds.set(round(wave.seconds(now)));
        visible.set(settings.get(HUD));
        pressure(live.size());
        markers(now, on, (int) Math.round(progress * 100));
    }

    private void pressure(int count) {
        if (count == estimatedCount) return;
        estimatedCount = count;
        int tier = HeadPressure.tier(values.get(SlayerTracker.BOSS).orElse("")).orElse(0);
        var estimate = HeadPressure.dps(tier, count);
        long max = values.get(SkyblockValues.MAX_HEALTH).orElse(0L);
        double percent = HeadPressure.percent(estimate.orElse(0), max);
        if (estimate.isPresent()) dps.set(estimate.getAsLong());
        else dps.clear();
        if (estimate.isPresent() && max > 0) dpsPercent.set(round(percent));
        else dpsPercent.clear();

        long threshold = settings.get(WARN_COUNT);
        long limit = settings.get(WARN_PERCENT);
        boolean many = count >= threshold;
        boolean high = limit > 0 && percent >= limit && (count > 1 || threshold == 1);
        boolean damageWarning = high && !damageHigh;
        boolean warn = damageWarning || many && !countHigh;
        countHigh = many;
        damageHigh = high;
        if (!warn || news.again(fight()) && resumed) return;
        String text = damageWarning ? "Heads deal " + damage(estimate.orElseThrow())
                : count + (count == 1 ? " head" : " heads");
        if (values.get(VoidGlyphs.STATE).orElse("").equals("placed")) alerts.urgent(text, 2);
        else alerts.title(text, 1.5);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
        var fields = new HashMap<String, Object>();
        fields.put("count", (long) count);
        if (estimate.isPresent()) {
            fields.put("dps", estimate.getAsLong());
            if (max > 0) fields.put("percent", round(percent));
        }
        fire("heads_danger", fields);
    }

    private boolean ageChanged(long now) {
        for (int i = 0; i < live.size(); i++) {
            var skull = live.get(i);
            if (skull != target && round(wave.age(skull.id(), now)) != round(wave.age(skull.id(), lastDraw))) {
                return true;
            }
        }
        return false;
    }

    private void markers(long now, boolean on, int progress) {
        boolean labels = settings.get(LABELS);
        boolean line = target != null && !on && settings.get(LINE);
        if (!markersDirty && line == lastLine && (!labels || lastProgress == progress && !ageChanged(now))) return;
        markersDirty = false;
        lastLine = line;
        lastProgress = progress;
        lastDraw = now;
        if (!labels && !line) {
            draw(List.of());
            return;
        }
        var next = new ArrayList<Shape>(live.size() + 1);
        int highlight = ColorCode.of(settings.get(AIM_COLOR), AIM_COLOR);
        if (labels) {
            int color = ColorCode.of(settings.get(COLOR), COLOR);
            for (var skull : live) {
                boolean selected = skull == target;
                String text = selected ? "Look " + progress + "%"
                        : round(wave.age(skull.id(), now)) + "s";
                next.add(new Shape.Label(skull.position().add(0, CENTER - .6, 0), text,
                        selected ? highlight : color, false, false));
            }
        }
        if (line) next.add(new Shape.Line(eye, point, highlight, false));
        draw(next);
    }

    private void draw(List<Shape> next) {
        if (next.equals(drawn)) return;
        drawn = next;
        shapes.set(next);
    }

    private static double round(double n) {
        return Math.round(n * 10) / 10.0;
    }

    private static String damage(long amount) {
        if (amount >= 1000 && amount < 10000) return "~" + amount / 1000 + "k/s";
        return "~" + SlayerTracker.shortNumber(amount) + "/s";
    }

    Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        long count = reader.get(VoidGlyphs.SKULLS).orElse((long) live.size());
        if (reader.get(AIM).isEmpty()) {
            rows.add(Ui.row("Cleared in", round(reader.get(LAST_CLEAR).orElseThrow()) + "s · best "
                    + round(reader.get(BEST_CLEAR).orElseThrow()) + "s"));
            return Ui.card(Ui.header("Heads", Ui.value("Clear", Tone.SUCCESS)), rows);
        }
        var percent = reader.get(DPS_PERCENT);
        long limit = settings.get(WARN_PERCENT);
        Tone tone = limit > 0 && percent.orElse(0.0) >= limit ? Tone.DANGER
                : count >= settings.get(WARN_COUNT) ? Tone.WARNING : Tone.NEUTRAL;
        if (percent.isPresent() && reader.get(DPS).isPresent()) {
            rows.add(Ui.row("Damage taken", damage(reader.get(DPS).orElseThrow()) + " · "
                    + Math.round(percent.get()) + "% of HP", tone));
        }
        String direction = reader.get(AIM).orElseThrow();
        String cue = switch (direction) {
            case "left" -> "←";
            case "right" -> "→";
            case "up" -> "↑";
            case "down" -> "↓";
            case "on" -> "●";
            default -> "";
        };
        // Compact cards have two lines including the header. Keep the cue and damage visible together.
        String action = direction.equals("on") ? "Keep looking" : "Turn";
        String summary = Long.toString(count);
        boolean compact = !reader.get(HudWidget.EXPANDED).orElse(false);
        if (compact) summary += cue.isEmpty() ? " · Look direction unknown" : " · " + action + " " + cue;
        else if (cue.isEmpty()) rows.add(Ui.hint("Look direction unknown"));
        else rows.add(Ui.row(action, cue, tone));
        if (!compact || rows.isEmpty()) rows.add(Ui.row("Oldest", reader.get(OLDEST).orElse(0.0) + "s old"));
        if (!cue.isEmpty()) {
            rows.add(HealthLabel.meter(reader.get(GAZE).orElse(0.0), tone));
        }
        return Ui.card(Ui.header("Heads", Ui.value(summary, tone)), rows);
    }
}
