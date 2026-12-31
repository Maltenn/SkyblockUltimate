package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.RiftTimeRepeated;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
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
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

@RegisterFeature(id = "world.rift_time", islands = {RiftTime.ISLAND})
public final class RiftTime implements Feature {
    public static final String ISLAND = "rift";
    public static final Setting<String> THRESHOLDS = Setting.text("world.rift_time.thresholds", "60, 20");
    public static final Setting<Boolean> TITLE = Setting.toggle("world.rift_time.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("world.rift_time.sound", true);
    public static final Setting<Boolean> CHANGES = Setting.toggle("world.rift_time.changes", true);
    public static final Setting<Boolean> REAL_TIME = Setting.toggle("world.rift_time.real_time", true);
    public static final Setting<Boolean> GATES = Setting.toggle("world.rift_time.gates", true);
    public static final Setting<String> GATE_TIMES = Setting.text("world.rift_time.gate_times", RiftGates.TIMES).more().onlyIf(GATES);

    public static final ValueKey<Long> SECONDS = ValueKey.of("world.rift_seconds", Long.class);
    public static final ValueKey<Long> MAX_SECONDS = ValueKey.of("world.rift_max_seconds", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("world.rift_percent", Double.class);
    public static final ValueKey<Long> REAL_SECONDS = ValueKey.of("world.rift_real_seconds", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("world.rift_rate", Double.class);
    public static final ValueKey<String> STATE = ValueKey.of("world.rift_state", String.class);
    public static final ValueKey<Long> LAST_CHANGE = ValueKey.of("world.rift_last_change", Long.class);
    public static final ValueKey<Long> GAINED_SESSION = ValueKey.of("world.rift_gained_session", Long.class);
    public static final ValueKey<Long> LOST_SESSION = ValueKey.of("world.rift_lost_session", Long.class);

    private static final Id WARNING = Id.of("world.rift_warning");
    private static final Id CHANGE = Id.of("world.rift_change");
    private static final Id RESET = Id.of("world.rift_reset");
    private static final Id PAUSED = Id.of("world.rift_paused");
    private static final Id RESUMED = Id.of("world.rift_resumed");
    private static final Id COLLAPSING = Id.of("world.rift_collapsing");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern COLLAPSE = TextPattern.anchored("chat.rift.collapsing", "COLLAPSING",
            "\\s*THE RIFT IS COLLAPSING!*\\s*", "THE RIFT IS COLLAPSING", "THE RIFT IS COLLAPSING!");

    private InstantSource clock;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> maxSeconds;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Long> realSeconds;
    private ValuePublisher<Double> rate;
    private ValuePublisher<String> state;
    private ValuePublisher<Long> lastChange;
    private ValuePublisher<Long> gainedSession;
    private ValuePublisher<Long> lostSession;

    private final Set<Long> warned = new HashSet<>();
    private long[] thresholds;
    private RiftClock visit;
    private long changeUntil;
    private boolean collapsed;
    private boolean paused;
    private PlayerPosition player;
    private GateWatch gates;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift"));
        context.own(tracker.onReset(() -> {
            gainedSession.set(0L);
            lostSession.set(0L);
        }));
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        seconds = context.own(values.publish(SECONDS));
        maxSeconds = context.own(values.publish(MAX_SECONDS));
        percent = context.own(values.publish(PERCENT));
        realSeconds = context.own(values.publish(REAL_SECONDS));
        rate = context.own(values.publish(RATE));
        state = context.own(values.publish(STATE));
        lastChange = context.own(values.publish(LAST_CHANGE));
        gainedSession = context.own(values.publish(GAINED_SESSION));
        lostSession = context.own(values.publish(LOST_SESSION));

        visit = new RiftClock();
        warned.clear();
        collapsed = false;
        paused = false;
        changeUntil = 0;
        configure(settings.get(THRESHOLDS));
        gates(context, values);
        context.own(settings.onChange(THRESHOLDS, this::configure));
        context.own(settings.onChange(RiftUbik.ROW, ignored ->
                context.service(Hud.class).invalidate(context.featureId())));
        context.own(triggers.listen(RESET, fields -> {
            tracker.removeLabel("max");
            visit.resetMax();
            if (visit.hasReading()) publishMax(visit.max());
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), COLLAPSE, m -> collapse()));
        context.own(values.observe(SkyblockValues.RIFT_SECONDS, value -> value.ifPresent(this::read)));
        context.on(RiftTimeRepeated.class, e -> read(e.seconds()));
        context.scheduler().every(5, this::expire);
        context.own(context.service(Hud.class).add(HudWidget.builder("world.rift_time").hiddenByDefault()
                .name("Rift").show(Show.WHEN_ACTIVE).activity(SECONDS).content(this::card)
                .preview(SECONDS, 272L).preview(MAX_SECONDS, 760L).preview(PERCENT, 35.8)
                .preview(STATE, "slow").preview(REAL_SECONDS, 544L).preview(LAST_CHANGE, 2L).build()));
    }

    private void configure(String text) {
        try {
            thresholds = Arrays.stream(text.split(",", -1)).map(String::strip)
                    .mapToLong(Long::parseLong).distinct().sorted().toArray();
            if (thresholds[0] > 0) return;
        } catch (NumberFormatException ignored) {
            // Keep warnings enabled even when the list is malformed.
        }
        thresholds = new long[] {20, 60};
    }

    /** What a zone needs to let the player in. See {@link GateWatch} for when that is said. */
    private void gates(FeatureContext context, Values values) {
        player = context.service(PlayerPosition.class);
        WalkedPaths paths = context.service(WalkedPaths.class);
        gates = new GateWatch(settings.get(GATE_TIMES));
        context.own(settings.onChange(GATE_TIMES, gates::times));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            gates.known(id.isPresent() ? tracker.label("zones").orElse("") : "");
            values.get(SkyblockValues.AREA).ifPresent(area -> entered(area, id.isPresent()));
        }));
        context.own(values.observe(SkyblockValues.AREA, area -> area.ifPresent(
                name -> entered(name, values.get(SkyblockValues.PROFILE_ID).isPresent()))));
        context.own(triggers.listen(GuideLine.SET, data -> {
            if (!(boolean) data.get("has_y") || !settings.get(GATES)) return;
            Vec3 target = new Vec3((int) data.get("x") + .5, (int) data.get("y") + .5, (int) data.get("z") + .5);
            gates.lead(target, (String) data.get("name"), paths.trail());
        }));
        context.own(triggers.listen(GuideLine.CLEARED, data -> {
            // A line that is replaced goes on to another entrance, or a new wish is on its way.
            if (!"replaced".equals(data.get("reason"))) gates.stop();
        }));
        context.scheduler().every(10, () -> {
            if (!gates.asking() || !visit.hasReading() || visit.state(clock.millis()).equals("stale")) return;
            player.feet().flatMap(feet -> gates.ask(feet, visit.seconds(), visit.rate())).ifPresent(alerts::chat);
        });
    }

    private void entered(String area, boolean save) {
        if (gates.area(area) && save) tracker.setLabel("zones", gates.known());
    }

    private void read(long left) {
        long now = clock.millis();
        long jump = visit.read(now, left);
        seconds.set(left);
        long saved = storedMax();
        if (visit.max() > saved) tracker.setLabel("max", Long.toString(visit.max()));
        publishMax(Math.max(visit.max(), saved));
        if (jump != 0) {
            tracker.add(jump > 0 ? "gained" : "lost", Math.abs(jump));
            lastChange.set(jump);
            changeUntil = now + 4000;
        }
        gainedSession.set((long) tracker.session("gained"));
        lostSession.set((long) tracker.session("lost"));
        rate.set(visit.rate());
        String mode = visit.state(now);
        state.set(mode);
        OptionalLong real = visit.realSeconds(now);
        real.ifPresentOrElse(realSeconds::set, realSeconds::clear);
        if (paused != mode.equals("paused")) {
            paused = !paused;
            triggers.fire(paused ? PAUSED : RESUMED, Map.of());
        }
        if (jump != 0) triggers.fire(CHANGE, Map.of("seconds", jump, "left", left));
        warn(left, real, mode);
        if (settings.get(GATES)) player.feet().flatMap(feet -> gates.approach(feet, left)).ifPresent(text -> alerts.urgent(text, 4));
    }

    private long storedMax() {
        try {
            return Math.max(0, Long.parseLong(tracker.label("max").orElse("0")));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void publishMax(long max) {
        maxSeconds.set(max);
        percent.set(max == 0 ? 0.0 : 100.0 * visit.seconds() / max);
    }

    private void expire() {
        long now = clock.millis();
        if (changeUntil != 0 && now >= changeUntil) {
            lastChange.clear();
            changeUntil = 0;
        }
        if (visit.hasReading() && visit.state(now).equals("stale")) {
            state.set("stale");
            realSeconds.clear();
        }
    }

    private void warn(long left, OptionalLong real, String mode) {
        int lowest = -1;
        for (int i = thresholds.length - 1; i >= 0; i--) {
            long threshold = thresholds[i];
            if (left - threshold >= 10) warned.remove(threshold);
            if (left <= threshold && warned.add(threshold)) {
                lowest = i;
                triggers.fire(WARNING, real.isPresent()
                        ? Map.of("seconds", left, "threshold", threshold, "real_seconds", real.getAsLong())
                        : Map.of("seconds", left, "threshold", threshold));
            }
        }
        if (lowest >= 0) {
            String suffix = mode.equals("slow") ? " · " + RiftClock.format(real.orElseThrow()) + " real" : "";
            alert("Rift " + RiftClock.format(left) + " left" + suffix, lowest == 0);
        }
    }

    private void collapse() {
        if (collapsed) return;
        collapsed = true;
        triggers.fire(COLLAPSING, Map.of());
        alert("Rift collapsing", true);
    }

    private void alert(String text, boolean urgent) {
        if (settings.get(TITLE)) {
            if (urgent) alerts.title(text, 3);
            else alerts.urgent(text, 3);
        }
        if (urgent && settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
    }

    private Element card(ValueReader reader) {
        if (reader.get(SECONDS).isEmpty()) return Element.EMPTY;
        long left = reader.get(SECONDS).orElseThrow();
        long max = reader.get(MAX_SECONDS).orElse(left);
        Tone tone = left <= thresholds[thresholds.length > 2 ? 1 : 0] ? Tone.DANGER
                : left <= thresholds[thresholds.length - 1] ? Tone.WARNING : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.meter(reader.get(PERCENT).orElse(0.0).floatValue() / 100f, tone));
        switch (reader.get(STATE).orElse("")) {
            case "paused" -> rows.add(Ui.hint("Time stands still"));
            case "stale" -> rows.add(Ui.hint("Cannot read the time"));
            case "slow" -> {
                if (settings.get(REAL_TIME)) reader.get(REAL_SECONDS).filter(real -> real - left >= 10)
                        .ifPresent(real -> rows.add(Ui.row("Real time", RiftClock.format(real))));
            }
            default -> { }
        }
        if (settings.get(CHANGES)) reader.get(LAST_CHANGE).ifPresent(delta -> {
            long amount = Math.abs(delta);
            rows.add(Ui.row("Last change", (delta > 0 ? "+" : "−") + RiftClock.format(amount)));
        });
        if (settings.get(RiftUbik.ROW)) reader.get(RiftUbik.LEFT).ifPresent(secondsLeft -> {
            boolean ready = reader.get(RiftUbik.READY).orElse(false);
            String prefix = reader.get(RiftUbik.EXACT).orElse(false) ? "" : "~";
            rows.add(Ui.row("Ubik's Cube", ready ? "Ready" : prefix + RiftUbik.remaining(secondsLeft),
                    ready ? Tone.SUCCESS : Tone.NEUTRAL));
        });
        if (max > left && reader.get(HudWidget.EXPANDED).orElse(false)) rows.add(Ui.row("Full time", RiftClock.format(max)));
        return Ui.card(Ui.header("Rift Time", Ui.value(RiftClock.format(left), TimeText.plain(tone))), rows);
    }
}
