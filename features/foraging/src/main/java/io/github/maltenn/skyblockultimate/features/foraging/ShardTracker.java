package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.CountedOnce;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Gain;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Source;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

@RegisterFeature(id = "foraging.shards")
public final class ShardTracker implements Feature {
    private static final String PREFIX = "foraging.shards.";
    public static final Setting<Boolean> TRACK_SENT = Setting.toggle(PREFIX + "track_sent", true);
    public static final Setting<Boolean> COUNT_FUSION = Setting.toggle(PREFIX + "count_fusion", false);
    public static final Setting<Boolean> ITEMS = Setting.toggle(PREFIX + "items", true);
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "value", "value", "count", "recent");
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 1, 8);
    public static final Setting<Boolean> LIFETIME_ROW = Setting.toggle(PREFIX + "lifetime_row", true);
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source", SellSource.AUTO,
            SellSource.AUTO, "insta_sell", "sell_order", "none");
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber(PREFIX + "alert_value", 0, 0, 1_000_000_000);
    public static final Setting<Boolean> ALERT_SOUND = Setting.toggle(PREFIX + "alert_sound", false);
    public static final Setting<String> IGNORE = Setting.text(PREFIX + "ignore", "");

    public static final ValueKey<Long> SESSION = ValueKey.of("foraging.shards_session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("foraging.shards_total", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("foraging.shards_per_hour", Double.class);
    public static final ValueKey<Long> COINS = ValueKey.of("foraging.shard_coins_session", Long.class);
    public static final ValueKey<Long> COINS_RATE = ValueKey.of("foraging.shard_coins_per_hour", Long.class);
    public static final ValueKey<Long> UNPRICED = ValueKey.of("foraging.shard_unpriced_session", Long.class);
    public static final ValueKey<Long> KINDS = ValueKey.of("foraging.shard_kinds_session", Long.class);
    public static final ValueKey<Double> PER_CATCH = ValueKey.of("foraging.shards_per_catch", Double.class);
    public static final ValueKey<String> LAST = ValueKey.of("foraging.shard_last", String.class);
    public static final ValueKey<Long> LAST_COUNT = ValueKey.of("foraging.shard_last_count", Long.class);
    public static final ValueKey<String> LAST_SOURCE = ValueKey.of("foraging.shard_last_source", String.class);
    public static final ValueKey<Long> LAST_VALUE = ValueKey.of("foraging.shard_last_value", Long.class);
    public static final ValueKey<Double> GAP = ValueKey.of("foraging.shard_last_gap_seconds", Double.class);
    public static final ValueKey<String> TOP = ValueKey.of("foraging.shard_top", String.class);
    public static final ValueKey<Long> SENT = ValueKey.of("foraging.shards_sent_session", Long.class);

    public static final ValueKey<Long> ITEM_COUNT = ValueKey.of("foraging.hunting_items_session", Long.class);
    public static final ValueKey<Long> ITEM_COINS = ValueKey.of("foraging.hunting_item_coins_session", Long.class);
    /** Shards and everything else together. */
    public static final ValueKey<Long> HUNT_COINS = ValueKey.of("foraging.hunting_coins_session", Long.class);
    public static final ValueKey<Long> HUNT_RATE = ValueKey.of("foraging.hunting_coins_per_hour", Long.class);

    private final ShardBook book = new ShardBook();
    /** What came in while the trackers are paused: only here to drop the second line about one catch. */
    private final ShardBook aside = new ShardBook();
    private final Map<String, OptionalDouble> quotes = new HashMap<>();
    private Settings settings;
    private Trackers trackers;
    private Tracker tracker;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private Scheduler scheduler;
    private OneVoice voice;
    private CountedOnce counted;
    private ValuePublisher<ShardCard> card;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> total;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Long> coins;
    private ValuePublisher<Long> coinsRate;
    private ValuePublisher<Long> unpriced;
    private ValuePublisher<Long> kinds;
    private ValuePublisher<Double> perCatch;
    private ValuePublisher<String> last;
    private ValuePublisher<Long> lastCount;
    private ValuePublisher<String> lastSource;
    private ValuePublisher<Long> lastValue;
    private ValuePublisher<Double> gap;
    private ValuePublisher<String> top;
    private ValuePublisher<Long> sent;
    private HuntLoot loot;
    private ValuePublisher<ShardCard.Loot> lootCard;
    private ValuePublisher<Long> itemCount;
    private ValuePublisher<Long> itemCoins;
    private ValuePublisher<Long> huntCoins;
    private ValuePublisher<Long> huntRate;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(Id.of("foraging_shards"));
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        voice = OneVoice.of(context);
        counted = CountedOnce.of(context);
        var values = context.service(Values.class);
        card = context.own(values.publish(ShardCard.KEY));
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        rate = context.own(values.publish(RATE));
        coins = context.own(values.publish(COINS));
        coinsRate = context.own(values.publish(COINS_RATE));
        unpriced = context.own(values.publish(UNPRICED));
        kinds = context.own(values.publish(KINDS));
        perCatch = context.own(values.publish(PER_CATCH));
        last = context.own(values.publish(LAST));
        lastCount = context.own(values.publish(LAST_COUNT));
        lastSource = context.own(values.publish(LAST_SOURCE));
        lastValue = context.own(values.publish(LAST_VALUE));
        gap = context.own(values.publish(GAP));
        top = context.own(values.publish(TOP));
        sent = context.own(values.publish(SENT));
        lootCard = context.own(values.publish(ShardCard.LOOT));
        itemCount = context.own(values.publish(ITEM_COUNT));
        itemCoins = context.own(values.publish(ITEM_COINS));
        huntCoins = context.own(values.publish(HUNT_COINS));
        huntRate = context.own(values.publish(HUNT_RATE));
        loot = new HuntLoot(tracker, prices);
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> loot.hold(item, clock.millis())));
        loot.hold(values.get(SkyblockValues.HELD_ITEM), clock.millis());
        context.on(ItemGained.class, e -> {
            if (settings.get(ITEMS) && loot.gained(e.id(), e.priceKey(), e.name(), e.count(), clock.millis())) publish();
        });
        context.on(ItemLost.class, e -> {
            if (loot.lost(e.priceKey(), e.count())) publish();
        });
        context.on(ChatReceived.class, e -> {
            if (settings.get(ITEMS) && loot.sacks(e, clock.millis())) publish();
        });
        context.on(MenuChanged.class, e -> loot.menu(e.menu().isPresent(), clock.millis()));
        context.own(settings.onChange(ITEMS, ignored -> publish()));

        var chat = context.service(ChatPatterns.class);
        for (Source source : Source.values()) {
            var enabled = switch (source) {
                case SENT -> TRACK_SENT;
                case FUSION -> COUNT_FUSION;
                default -> Setting.toggle(PREFIX + source.id(), true);
            };
            settings.get(enabled);
            context.own(chat.on(context.featureId(), source.pattern(), match -> {
                if (settings.get(enabled)) ShardLines.read(source, match).ifPresent(this::accept);
            }));
        }
        settings.get(IGNORE);
        settings.get(ALERT_VALUE);
        settings.get(ALERT_SOUND);
        settings.get(ROWS);
        settings.get(SORT);
        settings.get(LIFETIME_ROW);
        for (var setting : List.of(ROWS, SORT, LIFETIME_ROW)) {
            context.own(settings.onChange(setting, ignored -> publishCard()));
        }
        context.own(settings.onChange(PRICE_SOURCE, ignored -> publish()));
        context.on(PricesUpdated.class, ignored -> publish());
        context.on(ProfileChanged.class, ignored -> restore());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> restore()));
        context.own(triggers.listen(Id.of("foraging.shards_reset"), ignored -> {
            tracker.resetSession();
        }));
        context.own(tracker.onReset(this::restore));
        context.own(trackers.onPause(aside::clear));
        context.scheduler().every(20, this::followReset);
        restore();
        context.own(context.service(Hud.class).add(ShardCard.widget()));
    }

    private static String key(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    /** Moves what an older version counted under the shard's former id, so its total goes on. */
    private void renamed(String name, String id) {
        String former = ShardIds.formerId(name);
        if (former.equals(id)) return;
        var known = new LinkedHashSet<>(List.of(tracker.label("known").orElse("").split(",")));
        if (!known.remove(former)) return;
        known.add(id);
        tracker.setLabel("known", String.join(",", known));
        double before = tracker.total("n_" + key(former));
        if (tracker.session("n_" + key(id)) > 0) return;
        tracker.replace("n_" + key(former), 0);
        tracker.replace("n_" + key(id), tracker.total("n_" + key(id)) + before);
    }

    private void accept(Gain gain) {
        if (Arrays.stream(settings.get(IGNORE).split(",")).anyMatch(s -> s.strip().equalsIgnoreCase(gain.name()))) return;
        long now = clock.millis();
        followReset();
        boolean paused = trackers.paused();
        if (!(paused ? aside : book).add(gain, now)) return;
        String id = ShardIds.productId(gain.name());
        String suffix = key(id);
        long count = gain.count();
        if (gain.source() == Source.SENT) {
            if (tracker.count("sent", count)) sent.set((long) tracker.session("sent"));
            triggers.fire(Id.of("foraging.shard_sent"), Map.of("name", gain.name(), "id", id, "count", count));
            return;
        }

        renamed(gain.name(), id);
        String known = tracker.label("known").orElse("");
        boolean first = !("," + known + ",").contains("," + id + ",");
        if (first) tracker.setLabel("known", known.isEmpty() ? id : known + "," + id);
        tracker.setLabel("name_" + suffix, gain.name());
        // Other lists still hear of the catch; only what this one counts stands still.
        if (paused) {
            quotes.computeIfAbsent(id, i -> SellSource.shard(prices, i, SellSource.of(settings, PRICE_SOURCE, prices)));
        } else {
            // Only consult timing labels alongside nonzero session counters, never across a reset.
            if (tracker.session("n_" + suffix) == 0) tracker.setLabel("first_" + suffix, Long.toString(now));
            tracker.setLabel("last_" + suffix, Long.toString(now));
            tracker.setLabel("latest", id + "," + gain.source().id() + "," + count);
            tracker.count("all", count);
            tracker.count("src_" + gain.source().id(), count);
            tracker.count("n_" + suffix, count);
            tracker.count("events_" + suffix, 1);
            if (gain.source().catchEvent()) tracker.count("catches", 1);
            if (gain.source() != Source.FUSION) scheduler.after(1, () -> earned(id, count));
            publish();
        }
        long value = worth(id, count);
        Map<String, Object> fields = new HashMap<>(Map.of("name", gain.name(), "id", id,
                "count", count, "source", gain.source().id(), "value", value,
                "session_count", (long) tracker.session("n_" + suffix),
                "total", (long) tracker.total("n_" + suffix), "first_ever", first));
        if (!gain.by().isEmpty()) fields.put("by", gain.by());
        triggers.fire(Id.of("foraging.shard_gained"), fields);
        long threshold = settings.get(ALERT_VALUE);
        if (threshold > 0 && value >= threshold) {
            // One shard, one line: that it reached the player's goal says more.
            voice.unlessTold(scheduler, OneVoice.shardGoal(id), ShardGoals.TOLD_TICKS, () -> {
                alerts.line(ShardCard.alert(gain, value), 3);
                if (settings.get(ALERT_SOUND)) alerts.sound(Alerts.Sound.PING);
            });
        }
    }

    /**
     * Coins at the price of this moment, for the Earnings card. A shard is income once, when it is found: one that was
     * bought or came out of a fusion is none, and one that goes into a fusion takes nothing off. What fishing, pests,
     * Diana or a Nucleus run count themselves is left to them.
     */
    private void earned(String id, long count) {
        long own = counted.unclaimed(id, count);
        if (own == 0) return;
        SellSource.shard(prices, id, SellSource.of(settings, PRICE_SOURCE, prices))
                .ifPresent(each -> tracker.count("coins", own * each));
    }

    /** {@code /sbu tracker reset} clears the counters without a word: the list follows. */
    private void followReset() {
        if (!book.entries().isEmpty() && tracker.session("all") == 0
                || book.count(Source.SENT) > 0 && tracker.session("sent") == 0) restore();
    }

    private void restore() {
        book.clear();
        var counts = new EnumMap<Source, Long>(Source.class);
        for (Source source : Source.values()) {
            counts.put(source, (long) tracker.session(source == Source.SENT ? "sent" : "src_" + source.id()));
        }
        book.restoreCounts(counts, (long) tracker.session("catches"));
        String[] latest = tracker.label("latest").orElse("").split(",");
        for (String counter : tracker.sessionCounters()) {
            if (!counter.startsWith("n_")) continue;
            String suffix = counter.substring(2);
            String id = suffix.toUpperCase(Locale.ROOT);
            String name = tracker.label("name_" + suffix).orElse(id);
            long start = tracker.label("first_" + suffix).flatMap(SavedNumbers::whole).orElse(0L);
            long end = tracker.label("last_" + suffix).flatMap(SavedNumbers::whole).orElse(0L);
            Gain newest = latest.length == 3 && latest[0].equals(id)
                    ? new Gain(name, Integer.parseInt(latest[2]), Source.valueOf(latest[1].toUpperCase(Locale.ROOT))) : null;
            book.restore(new ShardBook.Entry(name, id, (long) tracker.session(counter), start, end,
                    (long) tracker.session("events_" + suffix)), newest);
        }
        publish();
    }

    private long worth(String id, long count) {
        var price = quotes.get(id);
        if (price == null) price = SellSource.shard(prices, id, SellSource.of(settings, PRICE_SOURCE, prices));
        return price.isPresent() ? Math.round(count * price.getAsDouble()) : -1;
    }

    private void publish() {
        long amount = (long) tracker.session("all");
        session.set(amount);
        total.set((long) tracker.total("all"));
        kinds.set((long) book.entries().size());
        sent.set(book.count(Source.SENT));
        long active = tracker.activeTime().toMillis();
        if (active >= 60_000 && amount > 0) rate.set(Math.round(tracker.perHour("all") * 10) / 10.0);
        else rate.clear();
        book.perCatch().ifPresentOrElse(v -> perCatch.set(Math.round(v * 100) / 100.0), perCatch::clear);

        quotes.clear();
        String mode = SellSource.of(settings, PRICE_SOURCE, prices);
        double sum = 0;
        long missing = 0;
        for (var entry : book.entries()) {
            var price = SellSource.shard(prices, entry.id(), mode);
            quotes.put(entry.id(), price);
            if (price.isEmpty()) missing += entry.count();
            else sum += entry.value(price);
        }
        // Without a single NPC price there is nothing to sum: counts only, as with no prices.
        boolean pricing = mode.equals("npc") ? missing < amount : !mode.equals("none");
        if (amount > 0 && pricing) {
            coins.set(Math.round(sum));
            unpriced.set(missing);
            if (active >= 60_000) coinsRate.set(Math.round(sum * 3_600_000 / active));
            else coinsRate.clear();
        } else {
            coins.clear();
            coinsRate.clear();
            unpriced.clear();
        }
        var other = settings.get(ITEMS) ? loot.total(mode) : HuntLoot.Total.NONE;
        itemCount.set(other.count());
        if (other.coins() > 0) itemCoins.set(Math.round(other.coins()));
        else itemCoins.clear();
        if (amount > 0 && pricing || other.coins() > 0) {
            huntCoins.set(Math.round(sum + other.coins()));
            if (active >= 60_000) huntRate.set(Math.round((sum + other.coins()) * 3_600_000 / active));
            else huntRate.clear();
        } else {
            huntCoins.clear();
            huntRate.clear();
        }
        if (other.count() == 0) lootCard.clear();
        else lootCard.set(new ShardCard.Loot(other.items().stream().limit(ShardCard.LOOT_ROWS)
                .map(i -> new ShardCard.Row(i.name(), i.count(), Math.round(i.coins()), null)).toList()));
        Gain gain = book.last();
        if (gain == null) {
            last.clear();
            lastCount.clear();
            lastSource.clear();
            lastValue.clear();
            gap.clear();
        } else {
            String id = ShardIds.productId(gain.name());
            last.set(gain.name());
            lastCount.set((long) gain.count());
            lastSource.set(gain.source().id());
            long value = worth(id, gain.count());
            if (value >= 0) lastValue.set(value);
            else lastValue.clear();
            book.averageGapSeconds(id).ifPresentOrElse(gap::set, gap::clear);
        }
        publishCard();
    }

    private void publishCard() {
        if (book.entries().isEmpty()) {
            card.clear();
            top.clear();
            return;
        }
        var sort = ShardBook.Sort.valueOf(settings.get(SORT).toUpperCase(Locale.ROOT));
        boolean rates = tracker.activeTime().toSeconds() >= 60;
        var rows = book.top(settings.get(ROWS).intValue(), sort, quotes::get).stream()
                .map(e -> new ShardCard.Row(e.name(), e.count(), worth(e.id(), e.count()),
                        rates ? tracker.perHour("n_" + key(e.id())) : null)).toList();
        top.set(rows.getFirst().name());
        Long lifetime = settings.get(LIFETIME_ROW) && book.last() != null
                ? (long) tracker.total("n_" + key(ShardIds.productId(book.last().name()))) : null;
        long newest = book.entries().stream().mapToLong(ShardBook.Entry::last).max().orElse(0);
        card.set(new ShardCard(rows, lifetime, newest + 3000, clock));
    }
}
