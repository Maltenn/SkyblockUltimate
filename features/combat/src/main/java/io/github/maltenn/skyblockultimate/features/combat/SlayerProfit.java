package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * Slayer profit (roadmap area 9; #118): every rare drop in chat priced (Bazaar sell, else lowest
 * BIN, else NPC) minus what the quests cost, per session and per hour, kept per profile in the
 * {@code slayer} tracker. A drop worth at least {@link #ALERT_VALUE} gets a title and a bell, with
 * its price. Publishes {@code slayer.profit_session}, {@code slayer.profit_per_hour} and
 * {@code slayer.last_drop}; fires {@code slayer.drop} (fields {@code item}, {@code count},
 * {@code value}).
 *
 * <p>Counted: drops while a quest is shown or within {@link #AFTER_KILL} of a kill. Not counted
 * yet: the common token drops that go straight to sacks (their chat line has no item list).
 * Unverified wording, from the wiki and other mods' tests: the drop lines and the quest costs.
 */
@RegisterFeature(id = "combat.slayer_profit")
public final class SlayerProfit implements Feature {
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("slayer.profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("slayer.profit_per_hour", Long.class);
    public static final ValueKey<String> LAST_DROP = ValueKey.of("slayer.last_drop", String.class);
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber("combat.slayer_profit.alert_value",
            1_000_000, 0, 10_000_000_000L);
    /** Mayor Aatrox's "Slashed Pricing" halves quest costs. */
    public static final Setting<Boolean> HALF_PRICE = Setting.toggle("combat.slayer_profit.half_price", false);

    public static final TextPattern DROP = TextPattern.of("chat.combat.slayer_drop",
            "(?<rarity>RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS) DROP! +\\(?(?:(?<count>\\d+)x )?"
                    + "(?<item>[^()]+?)\\)?(?: \\(\\+[\\d,]+% ✯ Magic Find\\))?",
            "RARE DROP! (Revenant Viscera) (+124% ✯ Magic Find)",
            "VERY RARE DROP! (2x Foul Flesh)",
            "CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)",
            "PRAY TO RNGESUS DROP! Judgement Core");

    static final Duration AFTER_KILL = Duration.ofSeconds(15);
    static final String PROFIT = "profit";

    private Instant lastKill;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Prices prices = context.service(Prices.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        Tracker tracker = context.service(Trackers.class).tracker(SlayerTracker.TRACKER);
        ChatPatterns chat = context.service(ChatPatterns.class);
        ValuePublisher<Long> session = context.own(values.publish(PROFIT_SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PROFIT_PER_HOUR));
        ValuePublisher<String> lastDrop = context.own(values.publish(LAST_DROP));
        lastKill = null;

        Runnable publish = () -> {
            session.set(Math.round(tracker.session(PROFIT)));
            perHour.set(Math.round(tracker.perHour(PROFIT)));
        };
        context.own(chat.on(context.featureId(), DROP, m -> {
            boolean questShown = values.get(SlayerTracker.BOSS).isPresent();
            boolean justKilled = lastKill != null && Duration.between(lastKill, clock.instant()).compareTo(AFTER_KILL) <= 0;
            if (!questShown && !justKilled) {
                return;
            }
            Drop drop = drop(m, prices);
            if (drop.value().isPresent()) {
                tracker.add(PROFIT, drop.value().getAsDouble());
            }
            lastDrop.set(drop.label());
            triggers.fire(Id.of("slayer.drop"), Map.of("item", drop.item(), "count", drop.count(),
                    "value", drop.value().isPresent() ? Math.round(drop.value().getAsDouble()) : 0L));
            if (drop.value().isPresent() && drop.value().getAsDouble() >= settings.get(ALERT_VALUE)) {
                alerts.title(drop.label(), 3);
                alerts.sound(Alerts.Sound.BELL);
            }
            publish.run();
        }));
        context.own(chat.on(context.featureId(), SlayerTracker.SLAIN, m -> {
            lastKill = clock.instant();
            charge(values.get(SlayerTracker.BOSS), settings.get(HALF_PRICE), tracker);
            publish.run();
        }));
        context.own(chat.on(context.featureId(), SlayerTracker.FAILED, m -> {
            charge(values.get(SlayerTracker.BOSS), settings.get(HALF_PRICE), tracker);
            publish.run();
        }));
        context.scheduler().every(100, publish);
        publish.run();
    }

    /** A priced drop: its label reads {@code Scythe Blade 18.2M} or {@code 2x Foul Flesh 31k}. */
    record Drop(String item, long count, OptionalDouble value) {
        String label() {
            String name = count > 1 ? count + "x " + item : item;
            return value.isPresent() ? name + " " + SlayerTracker.shortNumber(Math.round(value.getAsDouble())) : name;
        }
    }

    static Drop drop(TextMatch m, Prices prices) {
        String item = m.group("item").strip();
        long count = m.group("count") == null ? 1 : Long.parseLong(m.group("count"));
        OptionalDouble each = prices.idForName(item).map(prices::valueOf).orElse(OptionalDouble.empty());
        return new Drop(item, count, each.isPresent() ? OptionalDouble.of(each.getAsDouble() * count) : OptionalDouble.empty());
    }

    private static void charge(Optional<String> boss, boolean halfPrice, Tracker tracker) {
        OptionalLong cost = boss.map(SlayerProfit::questCost).orElse(OptionalLong.empty());
        if (cost.isPresent()) {
            tracker.add(PROFIT, -(halfPrice ? cost.getAsLong() / 2.0 : cost.getAsLong()));
        }
    }

    /**
     * Coins a quest costs, by boss and tier as the sidebar names them ({@code Revenant Horror IV}).
     * Riftstalker quests cost Motes, not coins, so they count as free here.
     */
    static OptionalLong questCost(String bossWithTier) {
        int space = bossWithTier.lastIndexOf(' ');
        if (space < 0) {
            return OptionalLong.empty();
        }
        String boss = bossWithTier.substring(0, space);
        int tier = switch (bossWithTier.substring(space + 1)) {
            case "I" -> 1;
            case "II" -> 2;
            case "III" -> 3;
            case "IV" -> 4;
            case "V" -> 5;
            default -> 0;
        };
        long[] costs = switch (boss) {
            case "Revenant Horror", "Tarantula Broodfather", "Sven Packmaster", "Voidgloom Seraph" ->
                    new long[] {2_000, 7_500, 20_000, 50_000, 100_000};
            case "Inferno Demonlord" -> new long[] {10_000, 25_000, 60_000, 150_000};
            case "Riftstalker Bloodfiend" -> new long[] {0, 0, 0, 0, 0};
            default -> new long[0];
        };
        return tier >= 1 && tier <= costs.length ? OptionalLong.of(costs[tier - 1]) : OptionalLong.empty();
    }
}
