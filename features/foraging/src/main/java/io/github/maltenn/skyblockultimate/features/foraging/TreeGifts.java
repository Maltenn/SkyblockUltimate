package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.tree_gifts", islands = {"galatea", "foraging_2", "torrhus_canyon", "foraging_3"})
public final class TreeGifts implements Feature {
    public static final Setting<Boolean> COMPACT = Setting.toggle("foraging.tree_gifts.compact", true);
    public static final ValueKey<Long> SESSION = ValueKey.of("foraging.gifts_session", Long.class);
    public static final ValueKey<Double> WHOLE = ValueKey.of("foraging.gifts_whole_trees", Double.class);
    public static final ValueKey<Double> AVERAGE = ValueKey.of("foraging.gift_share_average", Double.class);
    public static final ValueKey<Long> WHISPERS = ValueKey.of("foraging.gift_whispers_session", Long.class);
    public static final ValueKey<Long> WHISPERS_HOUR = ValueKey.of("foraging.gift_whispers_per_hour", Long.class);
    public static final ValueKey<Long> HOTF = ValueKey.of("foraging.gift_hotf_xp_session", Long.class);
    public static final ValueKey<Long> COINS = ValueKey.of("foraging.gift_coins_per_hour", Long.class);
    public static final ValueKey<String> BONUS = ValueKey.of("foraging.gift_last_bonus", String.class);
    static final ValueKey<String> UNPRICED = ValueKey.of("foraging.gift_unpriced", String.class);
    static final ValueKey<String> SHARES = ValueKey.of("foraging.gift_shares", String.class);
    private static final Id TRIGGER = Id.of("foraging.tree_gift");

    private final TreeGiftBlock display = new TreeGiftBlock();
    private final TreeGiftBlock facts = new TreeGiftBlock();
    private final Deque<List<String>> folded = new ArrayDeque<>();
    private ValuePublisher<Long> gifts, whispers, whispersHour, hotf, coins;
    private ValuePublisher<Double> whole, average;
    private ValuePublisher<String> bonus, unpriced, shares;
    private Tracker tracker;
    private InstantSource clock;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private GiftLoot loot;
    private Prices prices;
    private boolean hasSession;

    @Override public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        prices = context.service(Prices.class);
        loot = new GiftLoot(tracker, prices);
        gifts = context.own(values.publish(SESSION));
        whispers = context.own(values.publish(WHISPERS));
        whispersHour = context.own(values.publish(WHISPERS_HOUR));
        hotf = context.own(values.publish(HOTF));
        coins = context.own(values.publish(COINS));
        whole = context.own(values.publish(WHOLE));
        average = context.own(values.publish(AVERAGE));
        bonus = context.own(values.publish(BONUS));
        unpriced = context.own(values.publish(UNPRICED));
        shares = context.own(values.publish(SHARES));

        context.own(context.service(ChatFilter.class).add(context.featureId(), this::display));
        context.own(settings.onChange(COMPACT, ignored -> display.finish()));
        context.own(settings.onChange(WoodRate.PRICE_SOURCE, ignored -> reprice()));
        context.on(PricesUpdated.class, ignored -> reprice());
        context.on(ChatReceived.class, this::chat);
        context.on(ItemGained.class, item -> {
            if (loot.inventory(item, clock.millis(), source())) reprice();
        });
        context.scheduler().every(10, () -> {
            count(facts.expire(clock.millis()), true);
            if (hasSession && tracker.session("gifts") == 0) reset();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, profile -> {
            if (profile.isEmpty()) count(facts.finish(), false);
            reset();
        }));
        context.own(() -> count(facts.finish(), false));
        reset();
    }

    private void reset() {
        display.finish();
        facts.finish();
        folded.clear();
        loot.reset();
        bonus.clear();
        publish();
    }

    private Decision display(String line) {
        if (!settings.get(COMPACT)) return Decision.KEEP;
        long now = clock.millis();
        display.expire(now);
        var gift = display.accept(line, List.of(), now);
        if (gift == null) return Decision.KEEP;
        return gift.fold(() -> {
            if (folded.size() == 32) folded.removeFirst();
            folded.addLast(gift.lines);
        });
    }

    private void chat(ChatReceived chat) {
        long now = clock.millis();
        count(facts.expire(now), true);
        if (loot.sacks(chat, now, facts.open(), source())) reprice();
        boolean reading = facts.open();
        count(facts.accept(chat.text(), chat.hover(), now), true);
        if (!reading && facts.open()) bonus.clear();
    }

    private void count(TreeGiftBlock.Gift gift, boolean notify) {
        if (gift == null) return;
        String type = gift.type();
        tracker.count("gifts", 1);
        tracker.count("gifts:" + type, 1);
        tracker.count("share", gift.share);
        tracker.count("share:" + type, gift.share);
        double value = loot.record(gift, clock.millis(), source());
        String names = gift.bonusText();
        if (names.isEmpty()) bonus.clear();
        else bonus.set(names);
        publish();
        triggers.fire(TRIGGER, Map.of("type", type, "share", gift.share, "rewards", Math.max(0, gift.rewards),
                "bonus", names, "value", Math.round(value)));
        if (notify && !folded.removeFirstOccurrence(gift.lines)) {
            // The collection log shows a new slot with a banner of its own.
            gift.bonuses.stream().filter(name -> loot.rare(type, name)).forEach(name ->
                    voice.unlessPromised(scheduler, OneVoice.drop(name), () -> alerts.chat("Tree Gift · " + name)));
        }
    }

    private String source() {
        return SellSource.of(settings, WoodRate.PRICE_SOURCE, prices);
    }

    static String hint(double percent) {
        if (percent < 10) return "Cut 10% for a gift";
        if (percent < 20) return "Cut 20% for 50% more";
        if (percent < 33) return "Cut 33% for twice as much";
        return "";
    }

    private void clearSession() {
        gifts.set(0L);
        whispers.set(0L);
        whispersHour.clear();
        hotf.set(0L);
        average.clear();
        whole.clear();
        shares.clear();
        coins.clear();
        unpriced.clear();
        bonus.clear();
    }

    private void publish() {
        long count = (long) tracker.session("gifts");
        hasSession = count > 0;
        if (count == 0) {
            clearSession();
            return;
        }
        gifts.set(count);
        whispers.set((long) tracker.session("whispers"));
        long rate = Math.round(tracker.perHour("whispers"));
        if (rate > 0) whispersHour.set(rate);
        else whispersHour.clear();
        hotf.set((long) tracker.session("hotf"));
        average.set(tracker.session("share") / count);
        whole.set(tracker.session("share") / 100);
        var rows = new StringJoiner("\n");
        for (String key : new TreeSet<>(tracker.sessionCounters())) {
            if (!key.startsWith("gifts:")) continue;
            String type = key.substring(6);
            long n = (long) tracker.session(key);
            double sum = tracker.session("share:" + type);
            String label = Character.toUpperCase(type.charAt(0)) + type.substring(1).replace('_', ' ');
            rows.add(String.format(Locale.ROOT, "%s · %d %s · %.2f trees · %.1f%% avg",
                    label, n, n == 1 ? "gift" : "gifts", sum / 100, sum / n));
        }
        shares.set(rows.toString());
        reprice();
    }

    private void reprice() {
        if (tracker.session("gifts") == 0) return;
        String source = source();
        var missing = new TreeSet<String>();
        double rate = 0;
        for (String key : tracker.sessionCounters()) {
            if (!key.startsWith("item:")) continue;
            String name = key.substring(5);
            double price = loot.price(name, source);
            if (price <= 0) missing.add(name);
            else rate += price * tracker.perHour(key);
        }
        if (Math.round(rate) > 0) coins.set(Math.round(rate));
        else coins.clear();
        if (missing.isEmpty()) unpriced.clear();
        else unpriced.set(String.join(", ", missing));
    }
}
