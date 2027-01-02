package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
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
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Guidance only. Never move the camera, control input or edit a sign without Tab. */
@RegisterFeature(id = "garden.farm_guide", islands = {"garden"})
public final class FarmGuide implements Feature {
    public static final ValueKey<Long> SPEED = ValueKey.of("garden.speed", Long.class);
    public static final ValueKey<Long> SPEED_TARGET = ValueKey.of("garden.speed_target", Long.class);
    public static final ValueKey<Long> SPEED_TUNED = ValueKey.of("garden.speed_tuned", Long.class);
    public static final ValueKey<Long> SPEED_DELTA = ValueKey.of("garden.speed_delta", Long.class);
    public static final ValueKey<String> SPEED_STATE = ValueKey.of("garden.speed_state", String.class);
    public static final ValueKey<String> LOOK_STATE = ValueKey.of("garden.look_state", String.class);
    public static final ValueKey<String> LOOK_SOURCE = ValueKey.of("garden.look_source", String.class);
    public static final ValueKey<String> GUIDE_CROP = ValueKey.of("garden.guide_crop", String.class);
    public static final ValueKey<String> GUIDE_CROP_ICON = ValueKey.of("garden.guide_crop_icon", String.class);
    public static final ValueKey<Double> YAW = ValueKey.of("garden.yaw", Double.class);
    public static final ValueKey<Double> PITCH = ValueKey.of("garden.pitch", Double.class);
    public static final ValueKey<Double> YAW_TARGET = ValueKey.of("garden.yaw_target", Double.class);
    public static final ValueKey<Double> PITCH_TARGET = ValueKey.of("garden.pitch_target", Double.class);
    public static final ValueKey<Double> YAW_ERROR = ValueKey.of("garden.yaw_error", Double.class);
    public static final ValueKey<Double> PITCH_ERROR = ValueKey.of("garden.pitch_error", Double.class);

    private static final String PREFIX = "garden.farm_guide.";
    public static final Setting<Long> SPEED_TOLERANCE = Setting.wholeNumber(PREFIX + "speed_tolerance", 3, 0, 20);
    public static final Setting<Double> YAW_TOLERANCE = Setting.number(PREFIX + "yaw_tolerance", 1, .1, 10);
    public static final Setting<Double> PITCH_TOLERANCE = Setting.number(PREFIX + "pitch_tolerance", 1, .1, 10);
    public static final Setting<Boolean> SPEED_TITLE = Setting.toggle(PREFIX + "speed_title", false);
    public static final Setting<Boolean> LOOK_TITLE = Setting.toggle(PREFIX + "look_title", false);
    public static final Setting<Boolean> SIGN_SUGGEST = Setting.toggle(PREFIX + "sign_suggest", true);
    public static final Setting<Boolean> SAVE_LOOK = Setting.toggle(PREFIX + "save_look", false);
    public static final Setting<Boolean> RESET_LOOK = Setting.toggle(PREFIX + "reset_look", false);

    public static final Setting<Double> LAYOUT_WHEAT = layoutSetting("wheat");
    public static final Setting<Double> LAYOUT_CARROT = layoutSetting("carrot");
    public static final Setting<Double> LAYOUT_POTATO = layoutSetting("potato");
    public static final Setting<Double> LAYOUT_NETHER_WART = layoutSetting("nether_wart");
    public static final Setting<Double> LAYOUT_MELON = layoutSetting("melon");
    public static final Setting<Double> LAYOUT_PUMPKIN = layoutSetting("pumpkin");
    public static final Setting<Double> LAYOUT_COCOA_BEANS = layoutSetting("cocoa_beans");
    public static final Setting<Double> LAYOUT_SUGAR_CANE = layoutSetting("sugar_cane");
    public static final Setting<Double> LAYOUT_SUNFLOWER = layoutSetting("sunflower");
    public static final Setting<Double> LAYOUT_MOONFLOWER = layoutSetting("moonflower");
    public static final Setting<Double> LAYOUT_WILD_ROSE = layoutSetting("wild_rose");
    public static final Setting<Double> LAYOUT_MUSHROOM = layoutSetting("mushroom");
    public static final Setting<Double> LAYOUT_CACTUS = layoutSetting("cactus");
    static final Map<String, Setting<Double>> LAYOUTS = Map.ofEntries(
            Map.entry("Wheat", LAYOUT_WHEAT),
            Map.entry("Carrot", LAYOUT_CARROT),
            Map.entry("Potato", LAYOUT_POTATO),
            Map.entry("Nether Wart", LAYOUT_NETHER_WART),
            Map.entry("Melon", LAYOUT_MELON),
            Map.entry("Pumpkin", LAYOUT_PUMPKIN),
            Map.entry("Cocoa Beans", LAYOUT_COCOA_BEANS),
            Map.entry("Sugar Cane", LAYOUT_SUGAR_CANE),
            Map.entry("Sunflower", LAYOUT_SUNFLOWER),
            Map.entry("Moonflower", LAYOUT_MOONFLOWER),
            Map.entry("Wild Rose", LAYOUT_WILD_ROSE),
            Map.entry("Mushroom", LAYOUT_MUSHROOM),
            Map.entry("Cactus", LAYOUT_CACTUS));

    private static Setting<Double> layoutSetting(String key) {
        return Setting.number(PREFIX + "layout_" + key, 0, 0, 10);
    }

    private ValuePublisher<Long> speed;
    private ValuePublisher<Long> speedTarget;
    private ValuePublisher<Long> speedTuned;
    private ValuePublisher<Long> speedDelta;
    private ValuePublisher<String> speedState;
    private ValuePublisher<String> lookState;
    private ValuePublisher<String> lookSource;
    private ValuePublisher<String> guideCrop;
    private ValuePublisher<String> guideCropIcon;
    private ValuePublisher<Double> yaw;
    private ValuePublisher<Double> pitch;
    private ValuePublisher<Double> yawTarget;
    private ValuePublisher<Double> pitchTarget;
    private ValuePublisher<Double> yawError;
    private ValuePublisher<Double> pitchError;
    private List<ValuePublisher<?>> outputs;
    private RancherSign sign;
    private MousematSign mousemat;
    private Values values;
    private PlayerPosition player;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private Settings settings;
    private InstantSource clock;
    private final Map<String, Integer> tuned = new HashMap<>();
    private final Map<String, Long> nextWarning = new HashMap<>();
    private String crop, lastCrop, runCrop;
    private Layout layout;
    private Look saved, previousLook;
    private AngleModel.Target aim;
    private AngleModel.Status previousStatus;
    private boolean refreshTool;
    private boolean held, off, lookWarned, bpsPresent, counting;
    private String state, warnedState;
    private long clearAt, offSince, nextLook, lastBreak;
    private int target, live, speedCountdown;
    private float yawMiss, pitchMiss;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        speed = context.own(values.publish(SPEED));
        speedTarget = context.own(values.publish(SPEED_TARGET));
        speedTuned = context.own(values.publish(SPEED_TUNED));
        speedDelta = context.own(values.publish(SPEED_DELTA));
        speedState = context.own(values.publish(SPEED_STATE));
        lookState = context.own(values.publish(LOOK_STATE));
        lookSource = context.own(values.publish(LOOK_SOURCE));
        guideCrop = context.own(values.publish(GUIDE_CROP));
        guideCropIcon = context.own(values.publish(GUIDE_CROP_ICON));
        yaw = context.own(values.publish(YAW));
        pitch = context.own(values.publish(PITCH));
        yawTarget = context.own(values.publish(YAW_TARGET));
        pitchTarget = context.own(values.publish(PITCH_TARGET));
        yawError = context.own(values.publish(YAW_ERROR));
        pitchError = context.own(values.publish(PITCH_ERROR));
        outputs = List.of(speed, speedTarget, speedTuned, speedDelta, speedState, lookState, lookSource,
                guideCrop, guideCropIcon, yaw, pitch, yawTarget, pitchTarget, yawError, pitchError);
        sign = new RancherSign(() -> settings.get(SIGN_SUGGEST), () -> lastCrop, tuned,
                name -> SpeedModel.speedFor(layout(name).blocksPerStep()));
        mousemat = new MousematSign(() -> settings.get(SIGN_SUGGEST), player::look, () -> lastCrop, this::angles);
        reset();
        runCrop = values.get(BlocksPerSecond.CROP).orElse(null);
        bpsPresent = values.get(BlocksPerSecond.BPS).orElse(0.0) > 0;
        counting = values.get(BlocksPerSecond.BLOCKS_RUN).isPresent();
        lastBreak = clock.millis() - 2001;
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(BlocksPerSecond.CROP, name -> runCrop = name.orElse(null)));
        context.own(values.observe(BlocksPerSecond.BLOCKS_RUN, blocks -> {
            counting = blocks.isPresent();
            if (counting) lastBreak = clock.millis();
        }));
        context.own(values.observe(BlocksPerSecond.BPS, rate -> {
            bpsPresent = rate.orElse(0.0) > 0;
            if (!counting && bpsPresent) lastBreak = clock.millis();
            if (!bpsPresent) stopWarnings();
        }));
        context.own(triggers.listen(Id.of("garden.bps_run_end"), this::finish));
        context.own(settings.onChange(SAVE_LOOK, on -> { if (on) calibrate(true); }));
        context.own(settings.onChange(RESET_LOOK, on -> { if (on) calibrate(false); }));
        context.own(settings.onChange(SPEED_TOLERANCE, ignored -> {
            state = null;
            speedCountdown = 0;
        }));
        context.own(settings.onChange(YAW_TOLERANCE, ignored -> previousLook = null));
        context.own(settings.onChange(PITCH_TOLERANCE, ignored -> previousLook = null));
        LAYOUTS.forEach((name, setting) -> context.own(settings.onChange(setting, ignored -> {
            tuned.remove(name);
            signs();
            if (name.equals(crop)) configure();
        })));
        context.own(context.service(SignSuggestions.class).add(context.featureId(), sign));
        context.own(context.service(SignSuggestions.class).add(context.featureId(), mousemat));
        context.own(context.service(Hud.class).add(widget()));
        hold(values.get(SkyblockValues.HELD_ITEM));
        context.scheduler().every(2, this::tick);
    }

    private void signs() {
        sign.invalidate();
        mousemat.invalidate();
    }

    private void reset() {
        clear();
        refreshTool = true;
        lastCrop = runCrop = null;
        tuned.clear();
        signs();
        nextWarning.clear();
        nextLook = 0;
        counting = bpsPresent = false;
    }

    private void clear() {
        outputs.forEach(ValuePublisher::clear);
        crop = null;
        held = false;
        previousLook = saved = null;
        live = 0;
        state = null;
        off = false;
        stopWarnings();
    }

    private void hold(Optional<SkyblockItem> item) {
        refreshTool = false;
        var tool = item.flatMap(FarmingRate::crop);
        if (tool.isEmpty()) {
            if (held) clearAt = clock.millis() + 10_000;
            held = false;
            stopWarnings();
            return;
        }
        var selected = tool.orElseThrow();
        if (selected.name().equals("Sunflower")) {
            int hour = SkyblockCalendar.at(clock.instant()).hour();
            if (hour >= 18 || hour < 6) selected = new FarmingRate.Crop("Moonflower", "MOONFLOWER", "blue_orchid");
        }
        if (held && selected.name().equals(crop)) return;
        clear();
        held = true;
        crop = lastCrop = selected.name();
        signs();
        guideCrop.set(crop);
        guideCropIcon.set(selected.icon());
        configure();
        tick();
    }

    private Layout layout(String name) {
        return SpeedModel.defaultLayout(name).withSteps(settings.get(LAYOUTS.get(name)));
    }

    private void configure() {
        mousemat.invalidate();
        layout = layout(crop);
        target = SpeedModel.speedFor(layout.blocksPerStep());
        speedTarget.set((long) target);
        if (tuned.containsKey(crop)) speedTuned.set(tuned.get(crop).longValue());
        else speedTuned.clear();
        state = null;
        speedCountdown = 0;
        saved = tracker.label(label()).map(FarmGuide::parse).orElse(null);
        lookSource.set(saved == null ? "default" : "saved");
        previousLook = null;
    }

    /** Your saved angles for a crop, or its usual ones, turned to the lane nearest to where you look. */
    private Look angles(String name, Look now) {
        Look own = tracker.label(label(name)).map(FarmGuide::parse).orElse(null);
        if (own != null) return new Look(AngleModel.nearest(now.yaw(), own.yaw()), own.pitch());
        var usual = layout(name);
        return new Look(AngleModel.targetYaw(now.yaw(), usual), (usual.pitchLow() + usual.pitchHigh()) / 2);
    }

    private String label() {
        return label(crop);
    }

    private static String label(String crop) {
        return "look_" + crop.toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static Look parse(String text) {
        int split = text.indexOf(';');
        if (split < 1) return null;
        try {
            float offset = Float.parseFloat(text.substring(0, split));
            return Math.abs(offset) <= 45 ? new Look(offset, Float.parseFloat(text.substring(split + 1))) : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void calibrate(boolean save) {
        settings.reset(save ? SAVE_LOOK : RESET_LOOK);
        if (!held) return;
        if (save) {
            Look current = player.look().orElse(null);
            if (current == null) return;
            float offset = AngleModel.relative(current.yaw());
            tracker.setLabel(label(), offset + ";" + current.pitch());
            configure();
            updateLook(current);
            triggers.fire(Id.of("garden.look_saved"), Map.of("crop", crop,
                    "yaw_offset", (double) offset, "pitch", (double) current.pitch()));
        } else {
            tracker.removeLabel(label());
            configure();
        }
    }

    private void tick() {
        if (refreshTool) {
            hold(values.get(SkyblockValues.HELD_ITEM));
            return;
        }
        if (!held) {
            if (crop != null && clock.millis() >= clearAt) clear();
            return;
        }
        if (speedCountdown-- <= 0) {
            speedCountdown = 4;
            updateSpeed();
        }
        updateLook(player.look().orElse(null));
        warnings(clock.millis());
    }

    private void updateSpeed() {
        var read = player.walkSpeed();
        if (read.isEmpty()) {
            if ("unknown".equals(state)) return;
            speed.clear();
            speedDelta.clear();
            live = 0;
            state = "unknown";
        } else {
            int measured = (int) Math.round(read.getAsDouble());
            if (live == measured && state != null && !state.equals("unknown")) return;
            live = measured;
            int delta = live - target;
            speed.set((long) live);
            speedDelta.set((long) delta);
            state = Math.abs(delta) <= settings.get(SPEED_TOLERANCE) ? "ok" : delta < 0 ? "slow" : "fast";
        }
        speedState.set(state);
    }

    private static double tenth(float value) {
        return Math.round(value * 10) / 10.0;
    }

    private void updateLook(Look current) {
        if (current == null) {
            previousLook = null;
            off = false;
            yaw.clear();
            pitch.clear();
            yawTarget.clear();
            pitchTarget.clear();
            yawError.clear();
            pitchError.clear();
            lookState.set("unknown");
            return;
        }
        if (current.equals(previousLook)) return;
        float facing = saved == null ? AngleModel.targetYaw(current.yaw(), layout)
                : AngleModel.nearest(current.yaw(), saved.yaw());
        if (previousLook == null || aim.yaw() != facing) {
            aim = saved == null ? new AngleModel.Target(facing, layout.pitchLow(), layout.pitchHigh())
                    : new AngleModel.Target(facing, saved.pitch(), saved.pitch());
            yawTarget.set(tenth(facing));
            pitchTarget.set(tenth((aim.low() + aim.high()) / 2));
        }
        // Keep full precision for tolerance checks. Box numbers only when displayed tenths change.
        float nextYawMiss = AngleModel.yawError(current.yaw(), facing);
        float nextPitchMiss = aim.pitchError(current.pitch());
        if (previousLook == null || tenth(current.yaw()) != tenth(previousLook.yaw())) yaw.set(tenth(current.yaw()));
        if (previousLook == null || tenth(current.pitch()) != tenth(previousLook.pitch())) pitch.set(tenth(current.pitch()));
        if (previousLook == null || tenth(nextYawMiss) != tenth(yawMiss)) yawError.set(tenth(nextYawMiss));
        if (previousLook == null || tenth(nextPitchMiss) != tenth(pitchMiss)) pitchError.set(tenth(nextPitchMiss));
        yawMiss = nextYawMiss;
        pitchMiss = nextPitchMiss;
        var status = AngleModel.status(current, aim, settings.get(YAW_TOLERANCE).floatValue(),
                settings.get(PITCH_TOLERANCE).floatValue());
        boolean changed = previousLook == null || previousStatus != status;
        previousLook = current;
        previousStatus = status;
        if (!changed) return;
        off = status == AngleModel.Status.OFF;
        lookState.set(switch (status) {
            case ON -> "on";
            case CLOSE -> "close";
            case OFF -> "off";
        });
    }

    private void stopWarnings() {
        warnedState = null;
        offSince = -1;
        lookWarned = false;
    }

    private void warnings(long now) {
        if (!bpsPresent || now - lastBreak > 2000 || (runCrop != null && !crop.equals(runCrop))) {
            stopWarnings();
            return;
        }
        if (!state.equals(warnedState)) {
            warnedState = state;
            if ((state.equals("slow") || state.equals("fast")) && now >= nextWarning.getOrDefault(crop, 0L)) {
                nextWarning.put(crop, now + 30_000);
                triggers.fire(Id.of("garden.speed_wrong"), Map.of("crop", crop, "speed", (long) live,
                        "target", (long) target, "state", state));
                if (settings.get(SPEED_TITLE)) alerts.title("Speed too " + (state.equals("slow") ? "low" : "high") + ": " + live + ", aim for " + target, 1.5);
            }
        }
        if (!off) {
            offSince = -1;
            lookWarned = false;
        } else if (offSince < 0) {
            offSince = now;
        } else if (!lookWarned && now - offSince >= 1000 && now >= nextLook) {
            nextLook = now + 20_000;
            lookWarned = true;
            triggers.fire(Id.of("garden.look_off"), Map.of("crop", crop, "yaw_error", tenth(yawMiss),
                    "pitch_error", tenth(pitchMiss)));
            if (settings.get(LOOK_TITLE)) alerts.title("Check your angle for " + crop, 1.5);
        }
    }

    private void finish(Map<String, Object> fields) {
        stopWarnings();
        bpsPresent = false;
        if (crop == null || live <= 0 || !crop.equals(fields.getOrDefault("crop", runCrop == null ? crop : runCrop))
                || "suspect".equals(values.get(BlocksPerSecond.STATE).orElse(""))) return;
        double rate = fields.get("bps") instanceof Number n ? n.doubleValue() : values.get(BlocksPerSecond.RUN).orElse(0.0);
        long seconds = fields.get("seconds") instanceof Number n ? n.longValue()
                : values.get(BlocksPerSecond.RUN_SECONDS).orElse(0L);
        SpeedModel.tuned(live, rate, seconds).ifPresent(result -> {
            Integer previous = tuned.put(crop, result);
            speedTuned.set((long) result);
            signs();
            if (Math.abs(result - target) >= 3 && (previous == null || previous != result)) {
                triggers.fire(Id.of("garden.speed_tuned"), Map.of("crop", crop, "speed", (long) result,
                        "previous", previous == null ? (long) target : previous.longValue()));
            }
        });
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.farm_guide").hiddenByDefault().name("Farm guide").settings("garden.farm_guide")
                .placement(Placement.below(Id.of("garden.bps"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(GUIDE_CROP).isPresent()).activity(SPEED, YAW, PITCH, GUIDE_CROP)
                .content(FarmGuide::content).preview(GUIDE_CROP, "Melon").preview(GUIDE_CROP_ICON, "melon")
                .preview(SPEED, 160L).preview(SPEED_TARGET, 155L).preview(SPEED_TUNED, 152L)
                .preview(SPEED_STATE, "fast").preview(YAW, 90.2).preview(YAW_TARGET, 90.0).preview(YAW_ERROR, -0.2)
                .preview(PITCH, -57.9).preview(PITCH_TARGET, -58.0).preview(PITCH_ERROR, -0.1)
                .preview(LOOK_STATE, "on").preview(LOOK_SOURCE, "default").build();
    }

    static Element content(ValueReader v) {
        if (v.get(GUIDE_CROP).isEmpty()) return Element.EMPTY;
        Element chip = switch (v.get(LOOK_STATE).orElse("")) {
            case "on" -> Ui.chip("On target", Tone.SUCCESS);
            case "close" -> Ui.chip("Almost right", Tone.INFO);
            case "off" -> Ui.chip("Off target", Tone.WARNING);
            default -> Ui.chip("Look unknown", Tone.INFO);
        };
        var rows = new ArrayList<Element>();
        String speedStatus = v.get(SPEED_STATE).orElse("unknown");
        String aim = v.get(SPEED_TARGET).map(n -> "aim for " + n).orElse("");
        rows.add(Ui.row("Speed", v.get(SPEED).map(n -> n + (aim.isEmpty() ? "" : ", ")).orElse("") + aim + switch (speedStatus) {
                    case "slow" -> " · too slow";
                    case "fast" -> " · too fast";
                    default -> "";
                },
                speedStatus.equals("ok") ? Tone.SUCCESS : Tone.WARNING));
        v.get(SPEED_TUNED).ifPresent(n -> rows.add(Ui.row("Best speed measured", n.toString())));
        v.get(YAW).ifPresent(n -> rows.add(Ui.row("Yaw", angle(n, v.get(YAW_ERROR).orElse(0.0)))));
        v.get(PITCH).ifPresent(n -> rows.add(Ui.row("Pitch", angle(n, v.get(PITCH_ERROR).orElse(0.0)))));
        if (v.get(LOOK_SOURCE).orElse("").equals("saved")) rows.add(Ui.hint("Your saved angles"));
        if (speedStatus.equals("unknown")) rows.add(Ui.hint("Your Speed is not readable"));
        return Ui.card(Ui.header(v.get(GUIDE_CROP_ICON).orElse("wheat"), v.get(GUIDE_CROP).orElseThrow(), chip), rows);
    }

    // The card shows displacement from target. Rules receive the correction to apply.
    private static String angle(double value, double correction) {
        return (value + "°" + (correction == 0 ? "" : String.format(Locale.ROOT, " · %+.1f° off", -correction))).replace('-', '−');
    }
}
