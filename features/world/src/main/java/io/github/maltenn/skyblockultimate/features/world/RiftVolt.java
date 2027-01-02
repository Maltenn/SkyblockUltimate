package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.VoltWatch.State;
import io.github.maltenn.skyblockultimate.features.world.VoltWatch.Volt;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Local, line-of-sight markers and warnings for paired Volt bodies. */
@RegisterFeature(id = "world.rift_volt", islands = {RiftTime.ISLAND})
public final class RiftVolt implements Feature {
    private static final String PREFIX = "world.rift_volt.";
    public static final Setting<String> NAMES = Setting.text(PREFIX + "names", "Volt");
    public static final Setting<Long> RADIUS = Setting.wholeNumber(PREFIX + "radius", 8, 3, 20);
    public static final Setting<Long> CHARGE_SECONDS = Setting.wholeNumber(PREFIX + "charge_seconds", 12, 2, 30);
    // SkyHanni-REPO constants/Skulls.json VOLT_* (MIT, notice in data/world/head_skins.LICENSE.txt), read by SkyHanni
    // VoltHighlighter.kt, which also has the 12 seconds. Not seen in our recordings.
    public static final Setting<String> TEXTURES = Setting.text(PREFIX + "textures",
            "charging=e1b1bfb536b6416b26a283d2d8ad4b1771bbe5b76896e2727d5e833bc894982d, "
                    + "friendly=7aea6251e58e3d20552a035d424561eaee083feacd1e6cb3c2a5cf945ce6d76e, "
                    + "hostile=8f9ede970d40c5b245cbd651349ee166f695d250345f8f0e63fcb10cfb5a2b78");
    public static final Setting<String> STRIKE_SOUNDS = Setting.text(PREFIX + "strike_sounds",
            "minecraft:entity.lightning_bolt.thunder, minecraft:entity.lightning_bolt.impact");
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<Boolean> GUESS = Setting.toggle(PREFIX + "guess", true).more();
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> COUNTDOWN = Setting.toggle(PREFIX + "countdown", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);

    static final ValueKey<Long> NEARBY = ValueKey.of("world.volt_nearby", Long.class);
    static final ValueKey<String> STATE = ValueKey.of("world.volt_nearest_state", String.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.volt_nearest_distance", Double.class);
    static final ValueKey<Long> IN_RANGE = ValueKey.of("world.volt_charging_in_range", Long.class);
    static final ValueKey<Double> SECONDS = ValueKey.of("world.volt_strike_seconds", Double.class);
    static final ValueKey<Long> STRIKES = ValueKey.of("world.volt_strikes_session", Long.class);
    static final Id CHARGING = Id.of("world.volt_charging");
    static final Id TRANSITION = Id.of("world.volt_state");
    static final Id STRIKE = Id.of("world.volt_strike");
    static final Id LEARNED = Id.of("world.volt_learned");

    private final VoltWatch watch = new VoltWatch();
    private FeatureContext context;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Mobs mobs;
    private Triggers triggers;
    private Alerts alerts;
    private WorldShapes.Handle shapes;
    private Subscription sounds, widget;
    private Set<String> names, soundIds;
    private boolean defaultNames;
    private final TextMemo<Boolean> matches = new TextMemo<>(name -> defaultNames
            ? CruxPatterns.VOLT.compiled().matcher(name).matches()
            : names.contains(name.toLowerCase(Locale.ROOT)));
    private ValuePublisher<Long> nearby, inRange, strikes;
    private ValuePublisher<String> state;
    private ValuePublisher<Double> distance, seconds;
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    private long[] count;
    private long radius;
    private boolean present, near;
    private final List<Shape.Line> ring = new ArrayList<>(32);
    private Vec3 ringHead;
    private long ringRadius;
    private int ringTint;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_volt"));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        Values values = context.service(Values.class);
        nearby = context.own(values.publish(NEARBY));
        state = context.own(values.publish(STATE));
        distance = context.own(values.publish(DISTANCE));
        inRange = context.own(values.publish(IN_RANGE));
        seconds = context.own(values.publish(SECONDS));
        strikes = context.own(values.publish(STRIKES));
        count = COUNTS.of(values);
        if (count[0] > 0) strikes.set(count[0]);
        context.own(this::close);
        load();
        refresh();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        for (var setting : List.of(NAMES, RADIUS, CHARGE_SECONDS, TEXTURES, STRIKE_SOUNDS, LEARN, GUESS,
                TITLE, SOUND, RING, OUTLINE, COUNTDOWN, HUD))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.on(MobsUpdated.class, ignored -> scan());
        context.on(SoundHeard.class, this::heard);
    }

    private void close() {
        if (sounds != null) sounds.close();
        if (widget != null) widget.close();
        sounds = widget = null;
    }

    private static Set<String> tokens(String text) {
        Set<String> result = new HashSet<>();
        for (String token : text.toLowerCase(Locale.ROOT).split("[,;]"))
            if (!token.isBlank()) result.add(token.strip());
        return Set.copyOf(result);
    }

    private void refresh() {
        close();
        radius = settings.get(RADIUS);
        names = tokens(settings.get(NAMES));
        defaultNames = names.equals(tokens(NAMES.defaultValue()));
        soundIds = tokens(settings.get(STRIKE_SOUNDS));
        sounds = context.service(Sounds.class).watch(soundIds);
        watch.configure(settings.get(TEXTURES), radius, settings.get(CHARGE_SECONDS),
                settings.get(LEARN), settings.get(GUESS));
        if (settings.get(HUD)) {
            widget = context.service(Hud.class).add(HudWidget.builder("world.rift_volt").hiddenByDefault().takesTurns("world.rift_effigies", 40).name("Volt")
                    .show(Show.WHEN_ACTIVE).happening(r -> r.get(NEARBY).orElse(0L) > 0)
                    .content(this::card).preview(NEARBY, 1L).preview(STATE, "charging").preview(DISTANCE, 5.2)
                    .preview(IN_RANGE, 1L).preview(SECONDS, 3.4).preview(STRIKES, 2L).build());
        }
        if (present) scan();
    }

    private void load() {
        watch.restore(tracker.label("volt_learned").orElse(""));
        present = false;
        clear();
        shapes.set(List.of());
    }

    private void save() {
        if (!watch.dirty()) return;
        String label = watch.label();
        if (!tracker.label("volt_learned").orElse("").equals(label)) tracker.setLabel("volt_learned", label);
    }

    private void scan() {
        matches.begin(names, CruxPatterns.VOLT.compiled());
        List<Mob> tags = null;
        for (Mob mob : mobs.nearby()) {
            if (!matches.get(mob.name())) continue;
            if (tags == null) tags = new ArrayList<>();
            tags.add(mob);
        }
        if (tags == null || mobs.player().isEmpty()) {
            if (present) {
                present = false;
                shapes.set(List.of());
                clear();
            }
            return;
        }
        present = true;
        var reading = watch.read(tags, mobs.heads(), mobs.player().orElseThrow(), clock.millis());
        save();
        publish(reading.volts());
        List<Shape> markers = new ArrayList<>();
        List<Shape.Label> words = new ArrayList<>();
        for (Volt volt : reading.volts()) {
            for (var change : reading.transitions()) {
                if (change.headId() == volt.headId())
                    triggers.fire(TRANSITION, Map.of("from", word(change.from()), "to", word(change.to()),
                            "distance", volt.distance()));
            }
            if (volt.guessed()) alerts.urgent("Volt changed mood nearby", 2);
            if (watch.firstWarning(volt)) {
                double left = volt.chargeLeftSeconds().orElse(0);
                if (settings.get(TITLE)) alerts.title("Volt charging" + (left > 0 ? " " + time(left) : ""), 1.5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
                triggers.fire(CHARGING, Map.of("distance", volt.distance(), "seconds", left, "guessed", volt.guessed()));
            }
            draw(volt, markers, words);
        }
        shapes.set(markers, words);
    }

    private void heard(SoundHeard event) {
        if (!present || !soundIds.contains(event.id())) return;
        Vec3 offset = event.position();
        Vec3 source = event.relative() ? mobs.player().orElseThrow().add(offset.x(), offset.y(), offset.z()) : offset;
        watch.strike(source, event.atMillis()).ifPresent(hit -> {
            boolean inside = hit.volt().distance() <= radius;
            if (inside) strikes.set(++count[0]);
            triggers.fire(STRIKE, Map.of("distance", hit.volt().distance(), "inside", inside));
            if (hit.learned()) triggers.fire(LEARNED, Map.of("texture", hit.texture(), "votes", (long) hit.votes()));
            save();
        });
    }

    private static String word(State mood) { return mood.name().toLowerCase(Locale.ROOT); }
    private static String time(double left) {
        return BigDecimal.valueOf(left).setScale(1, RoundingMode.HALF_UP).toPlainString() + "s";
    }
    private static double tenth(double value) { return Math.round(value * 10) / 10.0; }

    private void clear() {
        near = false;
        nearby.clear();
        state.clear();
        distance.clear();
        inRange.clear();
        seconds.clear();
    }

    private void publish(List<Volt> volts) {
        long total = 0, charging = 0;
        Volt countdown = null;
        for (Volt volt : volts) {
            if (volt.distance() > 20) continue;
            total++;
            if (volt.state() == State.CHARGING && volt.distance() <= radius) charging++;
            if (countdown == null && volt.chargeLeftSeconds().isPresent()) countdown = volt;
        }
        if (total == 0) {
            if (near) clear();
            return;
        }
        near = true;
        Volt first = volts.getFirst();
        nearby.set(total);
        state.set(word(first.state()));
        distance.set(tenth(first.distance()));
        inRange.set(charging);
        if (countdown == null) seconds.clear();
        else seconds.set(tenth(countdown.chargeLeftSeconds().getAsDouble()));
        strikes.set(count[0]);
    }

    private void draw(Volt volt, List<Shape> markers, List<Shape.Label> words) {
        Vec3 head = volt.position();
        int color = switch (volt.state()) {
            case FRIENDLY -> 0x7655DA83;
            case HOSTILE -> 0x7AF25155;
            case CHARGING -> 0x80BCDFFF;
            case UNKNOWN -> 0x709DA5AA;
        };
        if (settings.get(OUTLINE) && volt.distance() <= 20) {
            markers.add(new Shape.Outline(Box.around(head.add(0, -.35, 0), .7, .7), color, false, false));
            String mood = switch (volt.state()) {
                case FRIENDLY -> "Friendly";
                case HOSTILE -> "Hostile";
                case CHARGING -> "Charging";
                case UNKNOWN -> "";
            };
            if (!mood.isEmpty()) words.add(new Shape.Label(head.add(0, .65, 0), mood, color | 0xFF000000, false, false));
        }
        if (volt.state() != State.CHARGING || volt.distance() > radius + 10) return;
        if (settings.get(COUNTDOWN)) volt.chargeLeftSeconds().ifPresent(left ->
                markers.add(new Shape.Label(head.add(0, 1, 0), "Strike " + time(left), color, false, false)));
        if (!settings.get(RING)) return;
        int tint = volt.distance() <= radius ? 0x68FF6047 : 0x61FFC65A;
        if (!head.equals(ringHead) || radius != ringRadius || tint != ringTint) rebuildRing(head, tint);
        markers.addAll(ring);
    }

    private void rebuildRing(Vec3 head, int tint) {
        ringHead = head;
        ringRadius = radius;
        ringTint = tint;
        ring.clear();
        Vec3 center = head.add(0, -1.5, 0);
        Vec3 start = center.add(radius, 0, 0);
        Vec3 last = start;
        for (int i = 1; i <= 32; i++) {
            double angle = i * Math.PI / 16;
            Vec3 end = i == 32 ? start : center.add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
            ring.add(new Shape.Line(last, end, tint, false));
            last = end;
        }
    }

    private Element card(ValueReader reader) {
        String mood = reader.get(STATE).orElse("unknown");
        Tone tone = switch (mood) {
            case "charging" -> reader.get(IN_RANGE).orElse(0L) > 0 ? Tone.DANGER : Tone.WARNING;
            case "hostile" -> Tone.WARNING;
            case "friendly" -> Tone.SUCCESS;
            default -> Tone.NEUTRAL;
        };
        List<Element> rows = new ArrayList<>();
        reader.get(DISTANCE).ifPresent(d -> rows.add(Ui.row("Distance", Math.round(d) + " m")));
        reader.get(SECONDS).ifPresent(s -> rows.add(Ui.row("Strikes in", time(s), tone)));
        reader.get(STRIKES).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("This session", n.toString())));
        return Ui.card(Ui.header("Volt", Ui.value(Character.toUpperCase(mood.charAt(0)) + mood.substring(1), tone)), rows);
    }
}
