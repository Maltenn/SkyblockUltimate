package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

/** Display only. Originals still reach features and rules. Hidden bestiary text is always given back. */
@RegisterFeature(id = "everyday.chat_compact")
public final class ChatCompact implements Feature {
    private static final String PREFIX = "everyday.chat_compact.";
    static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<Boolean> CONTEST = Setting.toggle(PREFIX + "contest", true).more();
    public static final Setting<Boolean> NUCLEUS = Setting.toggle(PREFIX + "nucleus", true).more();
    /** Level-ups in one line. On a Bingo profile dozens come in the first hours. */
    public static final Setting<String> LEVELS = Setting.choice(PREFIX + "levels", "bingo", "bingo", "always", "never").more();
    public static final Setting<Boolean> CHESTS = Setting.toggle(PREFIX + "chests", true);
    public static final Setting<Boolean> RABBITS = Setting.toggle(PREFIX + "rabbits", true);
    public static final Setting<Boolean> EXPERIMENTS = Setting.toggle(PREFIX + "experiments", true);
    public static final Setting<Boolean> POTIONS = Setting.toggle(PREFIX + "potions", true);
    public static final Setting<Boolean> POTION_BY = Setting.toggle(PREFIX + "potion_by", true).onlyIf(POTIONS);
    public static final Setting<Boolean> BESTIARY = Setting.toggle(PREFIX + "bestiary", true);
    public static final Setting<Boolean> COINS = Setting.toggle(PREFIX + "coins", false);
    public static final Setting<Long> COINS_MIN = Setting.wholeNumber(PREFIX + "coins_min", 10000, 1000, 1000000000).onlyIf(COINS);
    public static final Setting<Boolean> HOVER = Setting.toggle(PREFIX + "hover", true);
    public static final Setting<Boolean> STASH = Setting.toggle(PREFIX + "stash", true);
    public static final Setting<Boolean> STASH_REPEATS = Setting.toggle(PREFIX + "stash_repeats", true).more().onlyIf(STASH);
    public static final Setting<Long> STASH_MIN = Setting.wholeNumber(PREFIX + "stash_min", 0, 0, 1000000000).onlyIf(STASH);
    public static final Setting<Boolean> STASH_ADDED = Setting.toggle(PREFIX + "stash_added", true);
    static final ValueKey<Long> COMPACTED = ValueKey.of("chat_compact.compacted", Long.class);
    static final ValueKey<String> LAST_KIND = ValueKey.of("chat_compact.last_kind", String.class);
    static final Id TIER = Id.of("chat_compact.bestiary");

    private long total;
    private String last;
    private boolean dirty;

    private void count(String kind) {
        total++;
        last = kind;
        dirty = true;
    }

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        settings.get(POTIONS);
        settings.get(POTION_BY);
        settings.get(BESTIARY);
        settings.get(COINS);
        settings.get(COINS_MIN);
        settings.get(HOVER);
        // Not through the catalogue: it does not hold them all, and says so with an exception.
        var lines = new CompactLines(TextPattern::compiled);
        var values = context.service(Values.class);
        var compacted = context.own(values.publish(COMPACTED));
        var kind = context.own(values.publish(LAST_KIND));
        context.scheduler().every(20, () -> {
            if (!dirty) return;
            dirty = false;
            compacted.set(total);
            kind.set(last);
        });
        var triggers = context.service(Triggers.class);
        var block = new BestiaryBlock(context.service(InstantSource.class), context.service(Alerts.class), lines, summary -> {
            count("bestiary");
            triggers.fire(TIER, Map.of("line", summary.line(), "from", summary.from(),
                    "to", summary.to(), "closed_by", summary.closedBy()));
        });
        var payouts = new PayoutFold(settings, context.service(InstantSource.class), this::count,
                () -> switch (settings.get(LEVELS)) {
                    case "always" -> true;
                    case "never" -> false;
                    default -> values.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isPresent();
                });
        var filter = new ChatCompactFilter(lines, settings, block, this::count, payouts);
        for (var setting : java.util.List.of(CHESTS, RABBITS, EXPERIMENTS, CONTEST, NUCLEUS, LEVELS)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> payouts.clear()));
        }
        var stash = new StashFold(context.service(SkyblockState.class), settings, this::count);
        context.own(context.service(ChatFilter.class).addFold(context.featureId(), stash));
        context.own(settings.onChange(ENABLED, ignored -> stash.clear()));
        context.own(settings.onChange(STASH, ignored -> stash.clear()));
        context.own(settings.onChange(STASH_MIN, ignored -> stash.clear()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> stash.clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> stash.clear()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> stash.clear()));
        context.own(context.service(ChatFilter.class).add(context.featureId(), filter));
        context.scheduler().every(2, filter::expire);
        context.own(settings.onChange(ENABLED, ignored -> filter.clear()));
        context.own(settings.onChange(BESTIARY, ignored -> filter.clear()));
        context.own(settings.onChange(HOVER, ignored -> filter.clear()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> filter.clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> filter.clear()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> filter.clear()));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CompactPatterns.BESTIARY_TITLE, m -> filter.recordedTitle()));
        context.own(chat.on(context.featureId(), CompactPatterns.BESTIARY_BORDER, m -> filter.recordedBorder(m.text())));
        context.own(filter::clear);
    }
}
