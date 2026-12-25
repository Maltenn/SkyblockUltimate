package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.ToolLevels.Needs;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Level, XP and time to the next level of the held farming tool, what a stuck one needs, and its capsules. */
@RegisterFeature(id = "garden.tool_level", islands = {"garden"})
public final class ToolLevel implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.tool_level.alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("garden.tool_level.sound", false);
    public static final Setting<Boolean> CHAT = Setting.toggle("garden.tool_level.chat", true);
    public static final ValueKey<Long> LEVEL = ValueKey.of("garden.tool_level", Long.class);
    public static final ValueKey<Long> XP = ValueKey.of("garden.tool_xp", Long.class);
    public static final ValueKey<Long> NEEDED = ValueKey.of("garden.tool_xp_needed", Long.class);
    public static final ValueKey<Long> PERCENT = ValueKey.of("garden.tool_percent", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("garden.tool_seconds_left", Long.class);
    public static final ValueKey<String> STUCK = ValueKey.of("garden.tool_stuck", String.class);
    public static final ValueKey<Long> CAPSULES = ValueKey.of("garden.tool_capsules", Long.class);
    /** A full tool may still level with the next reading: news only once it did not. */
    static final long SETTLE = 2_000;
    private static final Id LEVEL_UP = Id.of("garden.tool_level_up");
    private static final Id STOPPED = Id.of("garden.tool_stopped");
    private static final Id CAPSULE = Id.of("garden.tool_capsule");

    private final ToolLevels table = ToolLevels.DEFAULT;
    private final ToolPace pace = new ToolPace();
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private Prices prices;
    private InstantSource clock;
    private ValuePublisher<Long> level, xp, needed, percent, seconds, capsules;
    private ValuePublisher<String> stuck;
    private ValuePublisher<ToolLevelCard> card;
    private String profile;
    private ToolReading tool;
    /** The tool put away last: its capsule line can come after the swap. */
    private ToolReading previous;
    private long dropped;
    /** When the tool in hand filled its level, 0 when that is no news. */
    private long filledAt;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        level = context.own(values.publish(LEVEL));
        xp = context.own(values.publish(XP));
        needed = context.own(values.publish(NEEDED));
        percent = context.own(values.publish(PERCENT));
        seconds = context.own(values.publish(SECONDS));
        capsules = context.own(values.publish(CAPSULES));
        stuck = context.own(values.publish(STUCK));
        card = context.own(values.publish(ToolLevelCard.KEY));
        context.own(context.service(Hud.class).add(ToolLevelCard.widget()));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        held(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), ToolLevelPatterns.CAPSULE, this::capsule));
        context.own(context.service(ChatFilter.class).add(context.featureId(), this::label));
        context.own(context.service(ModCommands.class).add(context.featureId(), "capsules", this::correct));
        context.scheduler().every(20, () -> {
            if (tool == null) return;
            announce();
            publish(true);
        });
    }

    /** Another profile's tools start over. The first id after landing only says whose capsules to read. */
    private void profile(Optional<String> id) {
        if (id.isEmpty()) return;
        if (profile != null && !profile.equals(id.get())) {
            tool = previous = null;
            held(values.get(SkyblockValues.HELD_ITEM));
        }
        profile = id.get();
        dropped = count(tool);
        publish(true);
    }

    private void held(Optional<SkyblockItem> item) {
        var before = tool;
        tool = item.flatMap(ToolReading::of).orElse(null);
        boolean known = tool != null && tool.same(before);
        if (known) {
            follow(before);
        } else {
            if (before != null) previous = before;
            pace.reset();
            filledAt = 0;
            dropped = count(tool);
        }
        publish(!known || tool.level() != before.level());
    }

    private void follow(ToolReading before) {
        double gained = tool.xp() - before.xp();
        if (tool.level() != before.level() || gained < 0) pace.reset();
        else if (gained > 0) pace.gain(gained, clock.millis());
        if (!table.stuck(tool)) filledAt = 0;
        else if (!table.stuck(before)) filledAt = clock.millis();
        if (tool.level() > before.level()) {
            triggers.fire(LEVEL_UP, Map.of("tool", tool.name(), "level", (long) tool.level()));
        }
    }

    private void announce() {
        if (filledAt == 0 || clock.millis() - filledAt < SETTLE) return;
        filledAt = 0;
        var needs = ToolLevels.needs(tool.level());
        triggers.fire(STOPPED, Map.of("tool", tool.name(), "level", (long) tool.level(), "needs", word(needs)));
        if (settings.get(ALERT)) {
            long price = price(needs);
            alerts.line("Tool stuck at level " + tool.level() + " · needs " + (needs == Needs.UPGRADE ? "an upgrade"
                    : ToolLevelCard.OVERCLOCKER + (price > 0 ? " (" + ShortNumber.of(price) + ")" : "")), 4);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    /** The line names the tool without its reforge, so the held name contains it. */
    private void capsule(TextMatch line) {
        String name = line.group("tool");
        var from = named(tool, name) ? tool : named(previous, name) ? previous : null;
        if (from != null && !from.uuid().isEmpty()) {
            tracker.add(counter(from), 1);
            dropped = count(tool);
            publish(true);
        }
        triggers.fire(CAPSULE, Map.of("tool", name, "count", count(from)));
    }

    /** The tool's level behind its name in the capsule line. */
    private ChatFilter.Decision label(String line) {
        if (!line.contains(ToolLevelPatterns.CAPSULE.anchor().orElseThrow()) || !settings.get(CHAT)) {
            return ChatFilter.Decision.KEEP;
        }
        var match = ToolLevelPatterns.CAPSULE.compiled().matcher(line);
        if (!match.matches()) return ChatFilter.Decision.KEEP;
        String name = match.group("tool");
        var from = named(tool, name) ? tool : named(previous, name) ? previous : null;
        return from == null ? ChatFilter.Decision.KEEP : ChatFilter.Decision.insert(List.of(new ChatFilter.Insert(
                match.end("tool"), List.of(new ChatFilter.Span(" (level " + from.level() + ")", 0xAAAAAA, false)),
                Optional.empty())));
    }

    /** Capsules dropped before the mod counted: {@code /sbu capsules 40} with the tool in hand. */
    private String correct(String input) {
        if (tool == null || tool.uuid().isEmpty()) throw new IllegalArgumentException("Hold the farming tool first");
        if (!input.matches("\\d{1,6}")) throw new IllegalArgumentException("Type how many it dropped, like /sbu capsules 40");
        tracker.replace(counter(tool), Long.parseLong(input));
        dropped = count(tool);
        publish(true);
        return tool.name() + " has dropped " + dropped;
    }

    private static boolean named(ToolReading tool, String name) {
        return tool != null && tool.name().contains(name);
    }

    private long count(ToolReading of) {
        return of == null || of.uuid().isEmpty() ? 0 : (long) tracker.total(counter(of));
    }

    private static String counter(ToolReading of) {
        return "capsules." + of.uuid();
    }

    private static String word(Needs needs) {
        return needs.name().toLowerCase(Locale.ROOT);
    }

    /** What buying it costs, 0 when unknown or when this profile cannot trade. */
    private long price(Needs needs) {
        if (needs != Needs.OVERCLOCK || prices.valuation() == Valuation.NPC) return 0;
        var bazaar = prices.bazaarBuy("OVERCLOCKER_3000");
        return Math.round((bazaar.isPresent() ? bazaar : prices.lowestBin("OVERCLOCKER_3000")).orElse(0));
    }

    /** @param redraw also the card: a harvest changes the XP several times a second, and the card waits for the next second */
    private void publish(boolean redraw) {
        if (tool == null) {
            for (var value : List.of(level, xp, needed, percent, seconds, capsules, stuck, card)) value.clear();
            return;
        }
        long into = (long) tool.xp();
        long need = table.needed(tool.level());
        var needs = table.stuck(tool) ? ToolLevels.needs(tool.level()) : null;
        // At the last level more than a capsule's worth has no known meaning, so no time is given.
        double left = need - tool.xp();
        var rate = pace.perSecond(clock.millis());
        long time = left > 0 && rate.isPresent() ? (long) Math.ceil(left / rate.getAsDouble()) : 0;
        level.set((long) tool.level());
        xp.set(into);
        needed.set(need);
        percent.set(ToolLevelCard.percent(into, need));
        if (time > 0) seconds.set(time);
        else seconds.clear();
        if (needs == null) stuck.clear();
        else stuck.set(word(needs));
        if (dropped > 0) capsules.set(dropped);
        else capsules.clear();
        if (redraw) card.set(new ToolLevelCard(tool.level(), table.last(tool.level()), into, need, time, needs,
                needs == null ? 0 : price(needs), dropped));
    }
}
