package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Live rotation card and look values. Reads PlayerPosition.look() and never moves the camera. */
@RegisterFeature(id = "garden.look")
public final class LookDisplay implements Feature {
    public static final ValueKey<Double> YAW = ValueKey.of("look.yaw", Double.class);
    public static final ValueKey<Double> PITCH = ValueKey.of("look.pitch", Double.class);
    public static final ValueKey<String> YAW_TEXT = ValueKey.of("look.yaw_text", String.class);
    public static final ValueKey<String> PITCH_TEXT = ValueKey.of("look.pitch_text", String.class);
    public static final ValueKey<String> FACING = ValueKey.of("look.facing", String.class);
    public static final ValueKey<Double> AXIS_OFFSET = ValueKey.of("look.axis_offset", Double.class);
    public static final ValueKey<Long> STILL_SECONDS = ValueKey.of("look.still_seconds", Long.class);
    public static final ValueKey<Boolean> SHOWN = ValueKey.of("look.shown", Boolean.class);

    public static final Setting<Long> DECIMALS = Setting.wholeNumber("garden.look.decimals", 2, 0, 4);
    public static final Setting<Long> IDLE_SECONDS = Setting.wholeNumber("garden.look.idle_seconds", 5, 0, 60);
    public static final Setting<Boolean> TOOL_ONLY = Setting.toggle("garden.look.tool_only", true);
    public static final Setting<Boolean> OUTSIDE_GARDEN = Setting.toggle("garden.look.outside_garden", false);

    private ValuePublisher<Double> yaw, pitch, offset;
    private ValuePublisher<String> yawText, pitchText, facing;
    private ValuePublisher<Long> still;
    private ValuePublisher<Boolean> shown;
    private PlayerPosition player;
    private Settings settings;
    private InstantSource clock;
    private String island, tool;
    private Look previous;
    private long lastChange, seconds;
    private boolean visible;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        yaw = context.own(values.publish(YAW));
        pitch = context.own(values.publish(PITCH));
        offset = context.own(values.publish(AXIS_OFFSET));
        yawText = context.own(values.publish(YAW_TEXT));
        pitchText = context.own(values.publish(PITCH_TEXT));
        facing = context.own(values.publish(FACING));
        still = context.own(values.publish(STILL_SECONDS));
        shown = context.own(values.publish(SHOWN));
        previous = null;
        seconds = -1;
        visible = false;
        shown.set(false);
        island = values.get(SkyblockValues.ISLAND).orElse(null);
        tool = null;
        hold(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.ISLAND, value -> {
            island = value.orElse(null);
            lastChange = clock.millis();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        context.own(settings.onChange(DECIMALS, ignored -> format()));
        context.own(settings.onChange(IDLE_SECONDS, ignored -> refresh()));
        context.own(settings.onChange(TOOL_ONLY, ignored -> refresh()));
        context.own(settings.onChange(OUTSIDE_GARDEN, ignored -> refresh()));
        context.own(context.service(Hud.class).add(widget()));
        context.scheduler().every(1, this::tick);
    }

    private void hold(Optional<SkyblockItem> item) {
        // Counter and lore updates on the same tool must not keep the card awake.
        String next = item.filter(i -> FarmingRate.crop(i).isPresent()).map(SkyblockItem::id).orElse(null);
        if (next != null && !next.equals(tool)) lastChange = clock.millis();
        tool = next;
        refresh();
    }

    private void tick() {
        Look look = player.look().orElse(null);
        if (look == null) {
            if (previous != null) {
                previous = null;
                seconds = -1;
                setShown(false);
                yaw.clear();
                pitch.clear();
                offset.clear();
                yawText.clear();
                pitchText.clear();
                facing.clear();
                still.clear();
            }
            return;
        }
        boolean turned = previous == null || look.yaw() != previous.yaw();
        boolean tilted = previous == null || look.pitch() != previous.pitch();
        if (turned || tilted) {
            previous = look;
            lastChange = clock.millis();
            if (turned) {
                yaw.set((double) look.yaw());
                facing.set(LookText.facing(look.yaw()));
                offset.set((double) LookText.axisOffset(look.yaw()));
            }
            if (tilted) pitch.set((double) look.pitch());
            format();
        }
        refresh();
    }

    private void format() {
        if (previous == null) return;
        int decimals = settings.get(DECIMALS).intValue();
        // Publishers suppress equal strings when a turn is smaller than the displayed precision.
        yawText.set(LookText.angle(previous.yaw(), decimals, true));
        pitchText.set(LookText.angle(previous.pitch(), decimals, false));
    }

    private void refresh() {
        if (previous == null) return;
        long elapsed = Math.max(0, clock.millis() - lastChange) / 1000;
        if (elapsed != seconds) {
            seconds = elapsed;
            still.set(seconds);
        }
        long timeout = settings.get(IDLE_SECONDS);
        setShown(LookText.place(island, settings.get(OUTSIDE_GARDEN))
                && (!settings.get(TOOL_ONLY) || tool != null)
                && (timeout == 0 || seconds < timeout));
    }

    private void setShown(boolean show) {
        if (visible != show) {
            visible = show;
            shown.set(show);
        }
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.look").name("Yaw and pitch").settings("garden.look")
                .placement(Placement.below(Id.of("garden.farm_guide"), 4)).show(Show.ALWAYS)
                .hiddenByDefault().rows(2).activity(YAW_TEXT, PITCH_TEXT).content(LookDisplay::content)
                .preview(YAW_TEXT, "90.00").preview(PITCH_TEXT, "-58.50").preview(FACING, "west")
                .preview(AXIS_OFFSET, 0.0).preview(SHOWN, true).build();
    }

    static Element content(ValueReader v) {
        if (!v.get(SHOWN).orElse(false)) return Element.EMPTY;
        String direction = v.get(FACING).orElse("?").substring(0, 1).toUpperCase(Locale.ROOT);
        String heading = v.get(YAW_TEXT).orElse("");
        int dot = heading.indexOf('.');
        int decimals = dot < 0 ? 0 : heading.length() - dot - 1;
        double axisDegrees = v.get(AXIS_OFFSET).orElse(0.0);
        if (Math.abs(axisDegrees) < 0.5 / Math.pow(10, decimals)) axisDegrees = 0;
        String axis = String.format(Locale.ROOT, "%+." + decimals + "f", axisDegrees).replace('-', '−');
        // No title: the card shows two lines, and both angles are what it is for.
        return Ui.card(Element.EMPTY, List.of(
                Ui.itemRow("compass", "Yaw", heading.replace('-', '−') + "° · " + direction), Ui.row("Pitch", v.get(PITCH_TEXT).map(p -> p.replace('-', '−') + "°").orElse("")), Ui.row("Off straight by", axis + "°")));
    }
}
