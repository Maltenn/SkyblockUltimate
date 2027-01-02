package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.EquipmentSnapshot;
import io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/** Compare the held tool with independent evidence of what the player is harvesting. */
@RegisterFeature(id = "garden.tool", islands = {"garden"})
public final class FarmingTool implements Feature {
    public static final ValueKey<String> STATE = ValueKey.of("garden.tool_state", String.class);
    public static final ValueKey<String> CROP = ValueKey.of("garden.tool_crop", String.class);
    public static final ValueKey<String> CROP_ICON = ValueKey.of("garden.tool_crop_icon", String.class);
    public static final ValueKey<String> HELD_CROP = ValueKey.of("garden.tool_held_crop", String.class);
    public static final ValueKey<String> NEEDED = ValueKey.of("garden.tool_needed", String.class);
    public static final ValueKey<String> SOURCE = ValueKey.of("garden.tool_source", String.class);
    public static final ValueKey<Long> WRONG_SESSION = ValueKey.of("garden.tool_wrong_session", Long.class);
    static final ValueKey<Boolean> GENERIC_HINT = ValueKey.of("garden.tool_generic_hint", Boolean.class);

    public static final Setting<Boolean> TITLE = Setting.toggle("garden.tool.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("garden.tool.sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("garden.tool.chat", false);
    public static final Setting<Boolean> GENERIC_WARN = Setting.toggle("garden.tool.generic_warn", false);
    public static final Setting<Boolean> NO_TOOL_WARN = Setting.toggle("garden.tool.no_tool_warn", false);
    public static final Setting<Boolean> COUNTER_CHECK = Setting.toggle("garden.tool.counter_check", true).more();
    public static final Setting<Boolean> TOOLKIT_ICONS = Setting.toggle("garden.tool.toolkit_icons", true);
    public static final Setting<Long> BREAKS = Setting.wholeNumber("garden.tool.breaks", 3, 1, 10);
    public static final Setting<Long> REPEAT_SECONDS = Setting.wholeNumber("garden.tool.repeat_seconds", 30, 5, 600);

    private static final SlotDecoration BLANK = new SlotDecoration(Optional.empty(), 0, OptionalInt.empty());
    private static final Map<FarmingRate.Crop, SlotOverlays.Guide> PICTURES = FarmingRate.TOOLS.values().stream()
            .collect(Collectors.toUnmodifiableMap(crop -> crop, crop -> new SlotOverlays.Guide(crop.itemId(), BLANK)));

    private ToolCheck check;
    private Instant wrongSince;
    private Instant lastWarning;
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);

    @Override
    public void activate(FeatureContext context) {
        var clock = context.service(InstantSource.class);
        var settings = context.service(Settings.class);
        var values = context.service(Values.class);
        var alerts = context.service(Alerts.class);
        var triggers = context.service(Triggers.class);
        var state = context.own(values.publish(STATE));
        var crop = context.own(values.publish(CROP));
        var icon = context.own(values.publish(CROP_ICON));
        var held = context.own(values.publish(HELD_CROP));
        var needed = context.own(values.publish(NEEDED));
        var source = context.own(values.publish(SOURCE));
        var total = context.own(values.publish(WRONG_SESSION));
        var hint = context.own(values.publish(GENERIC_HINT));
        var warnings = COUNTS.of(values);
        if (warnings[0] > 0) total.set(warnings[0]);

        Runnable publish = () -> {
            Instant now = clock.instant();
            var result = check.state(now, settings.get(BREAKS), settings.get(COUNTER_CHECK));
            if (result == ToolCheck.State.IDLE) {
                wrongSince = lastWarning = null;
                state.clear();
                crop.clear();
                icon.clear();
                held.clear();
                needed.clear();
                source.clear();
                hint.clear();
                return;
            }
            if (result.crop().isEmpty()) {
                crop.clear();
                icon.clear();
            } else {
                crop.set(result.crop());
                icon.set(result.icon());
            }
            held.set(result.held());
            needed.set(result.needed());
            source.set(result.source());
            hint.set(settings.get(GENERIC_WARN));
            state.set(result.status());

            boolean warn = switch (result.status()) {
                case "wrong" -> true;
                case "no_tool" -> settings.get(NO_TOOL_WARN);
                case "generic" -> settings.get(GENERIC_WARN);
                default -> false;
            };
            if (!warn) lastWarning = null;
            boolean due = warn && (lastWarning == null || !now.isBefore(lastWarning.plusSeconds(settings.get(REPEAT_SECONDS))));
            if (due) {
                lastWarning = now;
                warnings[0]++;
            }
            total.set(warnings[0]);
            if (result.wrong()) {
                if (wrongSince == null) wrongSince = now;
            } else {
                if (wrongSince != null && result.status().equals("ok")) {
                    triggers.fire(Id.of("garden.tool_fixed"), Map.of("crop", result.crop(),
                            "seconds", Duration.between(wrongSince, now).toSeconds()));
                }
                wrongSince = null;
            }
            if (due) {
                triggers.fire(Id.of("garden.tool_wrong"), Map.of("crop", result.crop(), "held", result.held(),
                        "needed", result.needed(), "source", result.source()));
                alert(settings, alerts, result);
            }
        };
        Runnable reset = () -> {
            check = new ToolCheck();
            check.hold(values.get(SkyblockValues.HELD_ITEM));
            check.fist(SunsGrasp.active(values));
            publish.run();
        };
        reset.run();
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset.run()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset.run()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset.run()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            check.hold(item);
            check.fist(SunsGrasp.active(values));
            publish.run();
        }));
        context.own(values.observe(EquipmentSnapshot.KEY, ignored -> {
            check.fist(SunsGrasp.active(values));
            publish.run();
        }));
        context.on(BlockBroken.class, e -> {
            check.block(e.block(), clock.instant());
            publish.run();
        });
        context.on(SkillXpGained.class, e -> {
            if (e.skill().equals("Farming") && e.gained() > 0) {
                check.farmingXp(clock.instant());
                publish.run();
            }
        });
        context.on(ItemGained.class, e -> {
            if (e.count() > 0) {
                check.drop(e.id(), clock.instant());
                publish.run();
            }
        });
        context.own(settings.onChange(GENERIC_WARN, ignored -> publish.run()));
        context.own(settings.onChange(NO_TOOL_WARN, ignored -> publish.run()));
        context.own(settings.onChange(COUNTER_CHECK, ignored -> publish.run()));
        context.own(settings.onChange(BREAKS, ignored -> publish.run()));
        context.scheduler().every(20, publish);
        toolkit(context);
    }

    /** Every hoe looks alike in the Farming Toolkit, so each tool carries its crop. */
    private static void toolkit(FeatureContext context) {
        var settings = context.service(Settings.class);
        settings.get(TOOLKIT_ICONS);
        var title = new TitleMatch(GardenIconPatterns.TOOLKIT);
        context.own(context.service(SlotOverlays.class).addGuides(context.featureId(), (slot, menu) -> {
            if (!title.test(menu.title()) || !settings.get(TOOLKIT_ICONS)) return Optional.empty();
            return menu.item(slot).flatMap(MenuItem::skyblockId).flatMap(FarmingRate::crop).map(PICTURES::get);
        }));
    }

    private static void alert(Settings settings, Alerts alerts, ToolCheck.State result) {
        boolean unknown = result.crop().isEmpty();
        if (settings.get(TITLE)) alerts.notice("minecraft:golden_hoe", unknown ? result.needed() : "Use " + result.needed(), 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        if (settings.get(CHAT)) {
            String tool = switch (result.status()) {
                case "generic" -> "a tool for any crop";
                case "no_tool" -> "no farming tool";
                default -> "a " + ToolCheck.heldLabel(result.held());
            };
            alerts.chat(unknown ? "Your " + ToolCheck.heldLabel(result.held()) + " does not count the crops you break"
                    : "Breaking " + result.crop() + " with " + tool + ": use the " + result.needed());
        }
    }
}
