package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.CameraInput;
import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;
import io.github.maltenn.skyblockultimate.api.world.CameraLockReleased;
import io.github.maltenn.skyblockultimate.api.world.CameraLockToggled;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;
import java.util.Optional;

/** Requests mouse suppression only. The platform reports what actually took effect. */
@RegisterFeature(id = "garden.mouse_lock", islands = {"garden"}, rating = RulesRating.GREY, enabledByDefault = false)
public final class MouseLock implements Feature {
    private static final String PREFIX = "garden.mouse_lock.";
    public static final Setting<String> AXES = Setting.choice(PREFIX + "axes", "both", "both", "yaw", "pitch");
    public static final Setting<Boolean> AUTO = Setting.toggle(PREFIX + "auto", false);
    public static final Setting<Boolean> TOOL_RELEASE = Setting.toggle(PREFIX + "tool_release", true);
    public static final Setting<Long> TELEPORT = Setting.wholeNumber(PREFIX + "teleport_blocks", 8, 3, 64);
    public static final Setting<Boolean> MENU = Setting.toggle(PREFIX + "menu_release", true);
    public static final Setting<Boolean> INDICATOR = Setting.toggle(PREFIX + "indicator", true);
    public static final Setting<Long> KEPT = Setting.wholeNumber(PREFIX + "movement_left", 0, 0, 90);
    public static final Setting<Boolean> GROUND = Setting.toggle(PREFIX + "ground_only", false);
    public static final Setting<Boolean> TOOLS = Setting.toggle(PREFIX + "pest_tools", false);
    public static final Setting<Boolean> MOUSEMAT = Setting.toggle(PREFIX + "mousemat", false);
    /** Source: SkyHanni MouseSensitivityReducer.kt; OBSERVED */
    static final TextPattern SNAPPED = TextPattern.anchored("chat.garden.mousemat_snapped", "Snapped to",
            "Snapped to squeaky mousemat!", "Snapped to squeaky mousemat!");
    public static final ValueKey<Boolean> LOCKED = ValueKey.of("garden.mouse_locked", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("garden.mouse_lock_available", Boolean.class);
    public static final ValueKey<String> LOCK_AXES = ValueKey.of("garden.mouse_lock_axes", String.class);
    /** Percent of the mouse movement that stays while slowed, absent while it is held still. */
    public static final ValueKey<Long> LEFT = ValueKey.of("garden.mouse_lock_left", Long.class);
    private static final Id ON = Id.of("garden.mouse_lock_on");
    private static final Id OFF = Id.of("garden.mouse_lock_off");

    private Values values;
    private CameraInput camera;
    private CameraInput.Handle handle;
    private PlayerPosition player;
    private Settings settings;
    private Triggers triggers;
    private ValuePublisher<Boolean> locked, available;
    private ValuePublisher<String> axes;
    private ValuePublisher<Long> movement;
    private Lock wanted = Lock.NONE;
    private Vec3 last;
    private boolean garden, tool, plot, manual, autoSuppressed, auto;
    private boolean reported, healthy, baseline = true, silentStart;
    private long threshold, kept;
    private boolean groundOnly, grounded = true;
    private String source, reason, publishedAxes, mode;
    private Hud hud;
    private Subscription indicator;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        camera = context.service(CameraInput.class);
        handle = context.own(camera.lock(Lock.NONE));
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        locked = context.own(values.publish(LOCKED));
        available = context.own(values.publish(AVAILABLE));
        axes = context.own(values.publish(LOCK_AXES));
        movement = context.own(values.publish(LEFT));
        healthy = camera.available();
        available.set(healthy);
        locked.set(false);
        garden = garden(values.get(SkyblockValues.ISLAND));
        auto = settings.get(AUTO);
        mode = settings.get(AXES);
        threshold = settings.get(TELEPORT);
        kept = settings.get(KEPT);
        groundOnly = settings.get(GROUND);
        hold();
        context.own(values.observe(SkyblockValues.ISLAND, island -> {
            garden = garden(island);
            last = null;
            baseline = true;
            manual = autoSuppressed = plot = false;
            decide("island");
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> hold()));
        context.own(values.observe(EquipmentSnapshot.KEY, ignored -> hold()));
        Alerts alerts = context.service(Alerts.class);
        context.on(CameraLockToggled.class, event -> {
            if (!camera.available()) {
                alerts.chat("Mouse lock does not work right now. See /sbu diagnostics.");
            } else if (wanted.active()) {
                release(event.source());
            } else {
                manual = true;
                decide(event.source());
            }
        });
        context.on(CameraLockReleased.class, event -> release(event.reason()));
        context.own(settings.onChange(AXES, next -> {
            mode = next;
            decide("auto");
        }));
        context.own(settings.onChange(MENU, ignored -> decide("auto")));
        context.own(settings.onChange(AUTO, enabled -> {
            auto = enabled;
            decide("tool");
        }));
        context.own(settings.onChange(KEPT, left -> {
            kept = left;
            publishedAxes = null;
            decide("auto");
        }));
        context.own(settings.onChange(GROUND, only -> {
            groundOnly = only;
            grounded = true;
        }));
        context.own(settings.onChange(TOOLS, ignored -> hold()));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SNAPPED, line -> {
            if (!settings.get(MOUSEMAT) || !camera.available() || manual) return;
            manual = true;
            decide("mousemat");
        }));
        context.own(settings.onChange(TELEPORT, blocks -> threshold = blocks));
        hud = context.service(Hud.class);
        show(settings.get(INDICATOR));
        context.own(settings.onChange(INDICATOR, this::show));
        context.own(() -> {
            if (indicator != null) indicator.close();
            if (reported && !garden(values.get(SkyblockValues.ISLAND))) off("island");
        });
        context.scheduler().every(1, this::tick);
    }

    private static boolean garden(Optional<String> island) {
        return island.map(Islands::id).filter("garden"::equals).isPresent();
    }

    private void hold() {
        var held = values.get(SkyblockValues.HELD_ITEM);
        boolean next = held.flatMap(FarmingRate::crop).isPresent() || SunsGrasp.active(values)
                || settings.get(TOOLS) && held.filter(MouseLock::pestTool).isPresent();
        if (tool == next) return;
        tool = next;
        if (tool) autoSuppressed = false;
        else if (settings.get(TOOL_RELEASE)) manual = false;
        decide("tool");
    }

    private static boolean pestTool(SkyblockItem item) {
        return VacuumRead.vacuum(item) || SprayTable.isSprayonator(item.id());
    }

    private void release(String why) {
        manual = false;
        autoSuppressed = true;
        decide(why);
    }

    private void decide(String cause) {
        var rule = MouseLockRule.decide(manual, auto && !autoSuppressed && (!groundOnly || grounded),
                tool, plot, garden, mode, settings.get(MENU), kept);
        Lock next = rule.lock();
        if (next.equals(wanted)) return;
        if (!wanted.active()) {
            source = manual ? cause : rule.reason();
            silentStart = baseline && !manual;
        } else if (!next.active()) {
            reason = cause;
        }
        wanted = next;
        handle.set(next);
    }

    private void tick() {
        Vec3 feet = player.available() ? player.feet().orElse(null) : null;
        if (wanted.active() && feet != null && last != null && feet.distanceTo(last) > threshold) {
            release("teleport");
        }
        if (feet == null || last == null || feet.x() != last.x() || feet.z() != last.z()) {
            boolean inside = feet != null && PlotGrid.locate(feet.x(), feet.z()).isPresent();
            if (plot != inside) {
                plot = inside;
                decide("tool");
            }
        }
        // A jump or a step down between two lanes frees the mouse at once; landing takes it again.
        if (groundOnly && grounded != player.onGround()) {
            grounded = !grounded;
            decide("ground");
        }
        last = feet;
        baseline = false;
        if (healthy != camera.available()) {
            healthy = camera.available();
            available.set(healthy);
            show(settings.get(INDICATOR));
        }
        boolean applied = camera.locked();
        String label = applied ? mode : null;
        if (!java.util.Objects.equals(label, publishedAxes)) {
            publishedAxes = label;
            if (label == null) axes.clear();
            else axes.set(label);
            if (label == null || kept == 0) movement.clear();
            else movement.set(kept);
        }
        if (reported == applied) return;
        reported = applied;
        locked.set(applied);
        // Chat suspends the report without ending the request. Don't announce a fresh toggle on resume.
        if (applied && source != null && !silentStart) {
            triggers.fire(ON, Map.of("axes", label, "source", source));
        } else if (!applied && reason != null) {
            off(reason);
        }
        source = reason = null;
    }

    private void off(String why) {
        triggers.fire(OFF, Map.of("reason", why));
    }

    private void show(boolean enabled) {
        if (indicator != null) indicator.close();
        indicator = healthy && enabled ? hud.add(widget()) : null;
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.mouse_lock").name("Mouse lock").settings("garden.mouse_lock")
                .placement(Placement.below(Id.of("garden.look"), 4)).show(Show.ALWAYS).rows(1)
                .activity(LOCK_AXES).content(v -> {
                    long left = v.get(LEFT).orElse(0L);
                    if (left > 0) return Ui.card(Ui.line("Mouse at " + left + "%"));
                    String label = v.get(LOCK_AXES).orElse(null);
                    if (label == null) return Element.EMPTY;
                    return Ui.card(Ui.line(switch (label) {
                        case "yaw" -> "Left and right locked";
                        case "pitch" -> "Up and down locked";
                        default -> "Mouse locked";
                    }));
                }).preview(LOCK_AXES, "both").build();
    }
}
