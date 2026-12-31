package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FoundCoins;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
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
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Net income and delayed settlement for the shared slayer tracker. */
@RegisterFeature(id = "combat.slayer_profit")
public final class SlayerProfit implements Feature {
    private static final ValueKey<Boolean> NPC = ValueKey.of("slayer.npc", Boolean.class);
    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("slayer.profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("slayer.profit_per_hour", Long.class);
    public static final ValueKey<String> LAST_DROP = ValueKey.of("slayer.last_drop", String.class);
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber("combat.slayer_profit.alert_value",
            1_000_000, 0, 10_000_000_000L);
    /** Mayor Aatrox's "Slashed Pricing" halves quest costs. */
    public static final Setting<Boolean> HALF_PRICE = Setting.toggle("combat.slayer_profit.half_price", false);

    /**
     * "You dug out a Griffin Feather!" (SkyHanni DianaProfitTracker.kt) and "You dropped 48x Enchanted Melon Slice!"
     * (CropFeverTracker.kt) share the start but are no mob drops.
     * Source: Skyblocker RareDropSpecialEffects.java and SkyBlockIcons.java, SkyHanni RareDropMessages.kt; OBSERVED
     */
    public static final TextPattern DROP = TextPattern.of("chat.combat.slayer_drop",
            "(?<rarity>RARE|VERY RARE|CRAZY RARE|INSANE|PRAY TO RNGESUS) DROP! +(?!You d)\\(?"
                    + "(?:(?<count>[1-9]\\d{0,11}|[1-9]\\d{0,2}(?:,\\d{3}){1,3})x )?"
                    + "(?<item>[^():]+?(?: \\([^()+:]+\\))?)\\)?(?: \\(\\+[\\d,]+%? ?[✯\uE01A] Magic Find\\))?",
            "RARE DROP! Enchanted Book", "RARE DROP! Enchanted Book (+208 ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208% ✯ Magic Find)", "RARE DROP! Foul Flesh (+208%\uE01A Magic Find)",
            "RARE DROP! (Revenant Viscera) (+124% ✯ Magic Find)",
            "RARE DROP! Sorrow (+210% \uE01A Magic Find)", "RARE DROP! Plasma (+183\uE01A Magic Find)",
            "VERY RARE DROP! (2x Foul Flesh)",
            "CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)",
            "PRAY TO RNGESUS DROP! Judgement Core");

    static final Duration AFTER_KILL = Duration.ofSeconds(15);
    static final String PROFIT = "profit";

    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of("slayer.profit_total", Long.class);
    public static final ValueKey<Long> PROFIT_PER_BOSS = ValueKey.of("slayer.profit_per_boss", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR_FIGHT = ValueKey.of("slayer.profit_per_hour_fight", Long.class);
    public static final ValueKey<Long> PROFIT_DROPS = ValueKey.of("slayer.profit_drops", Long.class);
    public static final ValueKey<Long> PROFIT_SACKS = ValueKey.of("slayer.profit_sacks", Long.class);
    public static final ValueKey<Long> PROFIT_MOB_COINS = ValueKey.of("slayer.profit_mob_coins", Long.class);
    public static final ValueKey<Long> PROFIT_FEES = ValueKey.of("slayer.profit_fees", Long.class);
    public static final ValueKey<String> PROFIT_TIER = ValueKey.of("slayer.profit_tier", String.class);
    public static final ValueKey<Long> PROFIT_TIER_SESSION = ValueKey.of("slayer.profit_tier_session", Long.class);
    public static final ValueKey<String> PROFIT_BEST_TIER = ValueKey.of("slayer.profit_best_tier", String.class);
    public static final ValueKey<Boolean> PROFIT_UNPRICED = ValueKey.of("slayer.profit_unpriced", Boolean.class);
    public static final ValueKey<Long> PROFIT_TOKENS = ValueKey.of("slayer.profit_tokens", Long.class);
    public static final ValueKey<String> PROFIT_BY_TIER = ValueKey.of("slayer.profit_by_tier", String.class);
    public static final ValueKey<Boolean> PROFIT_BREAKDOWN = ValueKey.of("slayer.profit_breakdown", Boolean.class);
    static final ValueKey<Boolean> SLASHED = ValueKey.of("mayor.perk.slashed_pricing.active", Boolean.class);
    public static final Setting<String> SACK_ITEMS =
            Setting.choice("combat.slayer_profit.sack_items", "slayer", "slayer", "all");
    public static final Setting<Long> SACK_WINDOW_SECONDS =
            Setting.wholeNumber("combat.slayer_profit.sack_window_seconds", 45, 10, 120);
    public static final Setting<Boolean> MOB_COINS =
            Setting.toggle("combat.slayer_profit.mob_coins", true);
    public static final Setting<Long> MOB_COINS_CAP =
            Setting.wholeNumber("combat.slayer_profit.mob_coins_cap", 5_000, 100, 100_000).onlyIf(MOB_COINS);
    public static final Setting<Boolean> LEARN_FEE =
            Setting.toggle("combat.slayer_profit.learn_fee", true);
    public static final Setting<Long> GOAL =
            Setting.wholeNumber("combat.slayer_profit.goal", 0, 0, 10_000_000_000L);
    public static final Setting<Boolean> BREAKDOWN =
            Setting.toggle("combat.slayer_profit.breakdown", true);


    /** Source: SkyHanni SlayerProfitTracker.kt; OBSERVED */
    public static final TextPattern BANK = TextPattern.anchored("chat.combat.slayer_autoslayer_bank",
            "from your bank", "\\s*(?:Took (?=\\S+ coins from)|(?=\\S+ coins were))(?<coins>" + SlayerTracker.NUMBER
                    + ") (?:coins from your bank for auto-slayer\\.\\.\\.|"
                    + "coins were taken from your bank for Auto-Slayer\\.)\\s*",
            "Took 1.9k coins from your bank for auto-slayer...",
            "25,000 coins were taken from your bank for Auto-Slayer.",
            "1.9k coins were taken from your bank for Auto-Slayer.");

    private static final class Kept {
        ProfitBook book = new ProfitBook();
        boolean recorded;
        /** The boss of the quest that ended: its lines stay in the sidebar until it is claimed. */
        String ended;
    }

    private static final WarpMemory<Kept> MEMORY = new WarpMemory<>(Kept::new, WarpMemory.TRANSFER_MILLIS);
    private HelmetDrops helmet;
    private Kept kept;
    /** What the texts by tier were last written from. */
    private List<Tier> written;
    private Values values;
    private Prices prices;
    private Settings settings;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private Triggers triggers;
    private InstantSource clock;
    private FoundCoins found;
    private Recipes recipes;
    private Trackers trackers;
    private Tracker tracker;
    private SkyblockState state;
    private String key = "";
    private ValuePublisher<String> lastDrop;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> perBoss;
    private ValuePublisher<Long> perHourFight;
    private ValuePublisher<Long> drops;
    private ValuePublisher<Long> sacks;
    private ValuePublisher<Long> mobCoins;
    private ValuePublisher<Long> fees;
    private ValuePublisher<String> tier;
    private ValuePublisher<Long> tierSession;
    private ValuePublisher<String> bestTier;
    private ValuePublisher<Boolean> npc;
    private ValuePublisher<Boolean> unpriced;
    private ValuePublisher<Long> tokens;
    private ValuePublisher<String> byTier;
    private ValuePublisher<Boolean> breakdown;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        found = FoundCoins.of(context);
        recipes = context.service(Recipes.class);
        state = context.service(SkyblockState.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(SlayerTracker.TRACKER);
        ChatPatterns chat = context.service(ChatPatterns.class);
        written = null;
        lastDrop = context.own(values.publish(LAST_DROP));
        session = context.own(values.publish(PROFIT_SESSION));
        perHour = context.own(values.publish(PROFIT_PER_HOUR));
        total = context.own(values.publish(PROFIT_TOTAL));
        perBoss = context.own(values.publish(PROFIT_PER_BOSS));
        perHourFight = context.own(values.publish(PROFIT_PER_HOUR_FIGHT));
        drops = context.own(values.publish(PROFIT_DROPS));
        sacks = context.own(values.publish(PROFIT_SACKS));
        mobCoins = context.own(values.publish(PROFIT_MOB_COINS));
        fees = context.own(values.publish(PROFIT_FEES));
        tier = context.own(values.publish(PROFIT_TIER));
        tierSession = context.own(values.publish(PROFIT_TIER_SESSION));
        bestTier = context.own(values.publish(PROFIT_BEST_TIER));
        unpriced = context.own(values.publish(PROFIT_UNPRICED));
        npc = context.own(values.publish(NPC));
        context.on(PricesUpdated.class,
                ignored -> npc.set(prices.valuation() == Valuation.NPC));
        tokens = context.own(values.publish(PROFIT_TOKENS));
        byTier = context.own(values.publish(PROFIT_BY_TIER));
        breakdown = context.own(values.publish(PROFIT_BREAKDOWN));
        kept = MEMORY.open(context, fresh -> {
            kept = fresh;
            reset();
            // The new profile's quest stands in the sidebar before its id is known.
            if (values.get(SlayerTracker.XP_CURRENT).isPresent()) kept.ended = null;
            sync();
            publish();
        });
        context.own(values.observe(SlayerTracker.BOSS, boss -> {
            // After an island change the ended quest is shown again; only progress makes it a new one.
            if (boss.isPresent() && (!boss.get().equals(kept.ended) || values.get(SlayerTracker.XP_CURRENT).isPresent())) {
                kept.ended = null;
            }
            sync();
            publish();
        }));
        context.own(values.observe(SlayerTracker.AVERAGE, average -> publish()));
        context.own(chat.on(context.featureId(), SlayerTracker.STARTED, m -> {
            checkReset();
            kept.ended = null;
            kept.book.questStarted(clock.millis());
            sync();
            publish();
        }));
        context.own(chat.on(context.featureId(), BANK, m -> payment(bankCoins(m.group("coins")), true)));
        context.own(chat.on(context.featureId(), SlayerTracker.SLAIN, m -> end(true)));
        context.own(chat.on(context.featureId(), SlayerTracker.FAILED, m -> end(false)));
        context.own(chat.on(context.featureId(), DROP,
                m -> helmet.offer(m.group("item").strip(), settled -> chatDrop(m, settled.outcome()))));
        context.on(ChatReceived.class, this::sacks);
        context.on(ItemGained.class, this::pickup);
        context.on(ItemLost.class, item -> {
            if (looting()) kept.book.left(item.name(), item.count(), clock.millis());
        });
        context.on(PurseChanged.class, this::purse);
        context.scheduler().every(20, () -> {
            sync();
            publish();
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.slayer_profit")
                .name("hud.combat.slayer_profit")
                .placement(Placement.below(Id.of("combat.slayer"), 4))
                .hiddenByDefault().activity(PROFIT_SESSION, PROFIT_TIER)
                .content(SlayerProfit::content)
                .preview(PROFIT_BY_TIER, "Revenant V +4.1M (10) 410k/boss · Sven IV +900k (6) 150k/boss")
                .preview(PROFIT_SESSION, 5_000_000L)
                .preview(PROFIT_PER_HOUR_FIGHT, 12_000_000L)
                .build()));
        sync();
        publish();
        helmet = HelmetDrops.open(context);
    }

    static long bankCoins(String text) {
        return SlayerTracker.amount(text);
    }

    private void reset() {
        kept.book = new ProfitBook();
        lastDrop.clear();
        key = "";
        kept.ended = values.get(SlayerTracker.BOSS).orElse("");
        kept.recorded = false;
    }

    private void checkReset() {
        if (kept.recorded && tracker.session("profit_events") == 0) {
            String ended = kept.ended;
            reset();
            kept.ended = ended;
        }
    }

    private void sync() {
        checkReset();
        close(false);
        String boss = kept.ended != null ? "" : values.get(SlayerTracker.BOSS).orElse("");
        key = SlayerLoot.key(boss);
        if (!key.isEmpty()) {
            kept.book.shown(key, clock.millis(), questCost(boss).orElse(0),
                    settings.get(HALF_PRICE) || values.get(SLASHED).orElse(false), settings.get(LEARN_FEE));
        }
    }

    private void close(boolean batchFinished) {
        for (var result : kept.book.close(clock.millis(), settings.get(SACK_WINDOW_SECONDS) * 1000, batchFinished)) {
            var net = result.net();
            triggers.fire(Id.of("slayer.quest_profit"), Map.of("family", net.family(), "tier", net.tier(),
                    "profit", Math.round(net.amount()), "fee", result.fee(), "seconds", result.seconds()));
        }
    }

    private void end(boolean slain) {
        sync();
        var entry = kept.book.questEnded(slain, clock.millis(), settings.get(LEARN_FEE));
        kept.ended = values.get(SlayerTracker.BOSS).orElse(kept.ended == null ? "" : kept.ended);
        key = "";
        if (entry != null) {
            tracker.count("bosses_" + entry.key(), entry.count());
            add("profit_fees", entry);
        }
        publish();
    }

    private void add(String part, ProfitBook.Entry entry) {
        if (!tracker.count("profit_events", 1)) return; // paused
        kept.recorded = true;
        tracker.count(part, entry.amount());
        tracker.count(PROFIT, entry.amount());
        tracker.count("profit_" + entry.key(), entry.amount());
        long target = settings.get(GOAL);
        if (target > 0 && tracker.session(PROFIT) >= target && tracker.session("profit_goal") == 0) {
            tracker.count("profit_goal", 1);
            alerts.toast("Slayer goal reached", ShortNumber.of(target) + " coins", 4);
            alerts.sound(Alerts.Sound.LEVEL_UP);
            triggers.fire(Id.of("slayer.profit_goal"), Map.of("profit", Math.round(tracker.session(PROFIT))));
        }
    }

    private void payment(long coins, boolean bank) {
        if (settings.get(LEARN_FEE)) {
            checkReset();
            kept.book.fee(coins, bank, clock.millis());
        }
    }

    /**
     * The talismans that pay a coin or five each minute, wherever the player is. Live recordings 2026-12-14
     * and 2026-12-17: +5 once a minute, also without a quest. +1: SkyHanni PurseApi.kt.
     */
    private static final Set<Long> PASSIVE_COINS = Set.of(1L, 5L);

    private void purse(PurseChanged event) {
        if (event.difference() < 0) {
            payment(-event.difference(), false);
            return;
        }
        long amount = found.in(event);
        if (amount > 0 && !PASSIVE_COINS.contains(amount) && settings.get(MOB_COINS) && amount <= settings.get(MOB_COINS_CAP)) {
            sync();
            if (!key.isEmpty() && kept.book.canCountMob(clock.millis())) {
                add("profit_mob_coins", kept.book.mob(amount));
                publish();
            }
        }
    }

    private void loot(String part, ProfitBook.Entry entry, String item, boolean priced) {
        if (!priced) {
            tracker.count("unpriced", 1);
        }
        if (SlayerLoot.token(entry.family(), item)) {
            tracker.count("tokens_" + entry.family(), entry.count());
        }
        add(part, entry);
    }

    private void chatDrop(TextMatch m, HelmetDrops.Outcome outcome) {
        if (outcome == HelmetDrops.Outcome.DELETED) return;
        sync();
        Drop drop = drop(m, prices).after(outcome);
        var entry = kept.book.chatDrop(drop.item(), drop.count(), drop.value().orElse(0) / drop.count(),
                clock.millis(), !key.isEmpty());
        if (entry == null || entry.count() == 0) {
            return;
        }
        loot("profit_drops", entry, drop.item(), drop.value().isPresent());
        String label = drop.label() + (drop.value().isPresent() && prices.valuation() == Valuation.NPC ? " NPC" : "");
        lastDrop.set(label);
        triggers.fire(Id.of("slayer.drop"), Map.of("item", drop.item(), "count", entry.count(),
                "value", Math.round(entry.amount())));
        if (drop.value().isPresent() && entry.amount() >= settings.get(ALERT_VALUE)) {
            voice.unlessTold(scheduler, OneVoice.drop(drop.item()), () -> alerts.line(label, 4));
        }
        publish();
    }

    /** Whether loot can belong to a quest: one is on, or one just ended. */
    private boolean looting() {
        return !key.isEmpty() || kept.book.awaitingLoot();
    }

    /** Boss loot without a sack for it comes with no message at all. */
    private void pickup(ItemGained gain) {
        // Remembered as counted, a sack could later take back what never was.
        if (!looting() || trackers.paused()) {
            return;
        }
        sync();
        var each = prices.worthOf(gain.priceKey());
        var entry = kept.book.pickedUp(gain.name(), gain.count(), each.orElse(0), clock.millis(), !key.isEmpty());
        if (entry != null && entry.count() > 0) {
            loot("profit_drops", entry, gain.name(), each.isPresent());
            publish();
        }
    }

    private void takeBack(String item, long count) {
        for (var entry : kept.book.fromSack(item, count, clock.millis())) {
            if (SlayerLoot.token(entry.family(), item)) {
                tracker.count("tokens_" + entry.family(), entry.count());
            }
            add("profit_drops", entry);
        }
    }

    private void sacks(ChatReceived event) {
        if (event.hover().isEmpty() || !state.compiled(SackPatterns.SUMMARY).matcher(event.text()).matches()) {
            return;
        }
        sync();
        if (!looting()) {
            return;
        }
        var gains = SackGains.read(event.hover(), state.compiled(SackPatterns.ROW), prices::idForName, recipes);
        gains.added().forEach((item, count) -> {
            var each = prices.idForName(item).map(prices::worthOf).orElse(OptionalDouble.empty());
            var entry = kept.book.sackRow(item, count, each.orElse(0), clock.millis(),
                    !key.isEmpty(), settings.get(SACK_ITEMS).equals("all"));
            if (entry != null && entry.count() > 0) {
                loot("profit_sacks", entry, item, each.isPresent());
                triggers.fire(Id.of("slayer.sack_loot"), Map.of("item", item, "count", entry.count(),
                        "value", Math.round(entry.amount()), "family", entry.family(), "tier", entry.tier()));
            }
        });
        gains.removed().forEach(this::takeBack);
        close(true);
        publish();
    }

    private record Tier(String key, double net, long bosses) {
        double rate() { return net / bosses; }

        String row() {
            return SlayerLoot.label(key) + " " + signed(Math.round(net)) + " (" + bosses + ")"
                    + (bosses > 0 ? " " + compact(Math.round(rate())) + "/boss" : "");
        }
    }

    private void publish() {
        npc.set(prices.valuation() == Valuation.NPC);
        double net = tracker.session(PROFIT);
        session.set(Math.round(net));
        total.set(Math.round(tracker.total(PROFIT)));
        perHour.set(Math.round(tracker.perHour(PROFIT)));
        drops.set(Math.round(tracker.session("profit_drops")));
        sacks.set(Math.round(tracker.session("profit_sacks")));
        fees.set(Math.round(tracker.session("profit_fees")));
        mobCoins.set(Math.round(tracker.session("profit_mob_coins")));
        unpriced.set(tracker.session("unpriced") > 0);
        breakdown.set(settings.get(BREAKDOWN));
        if (key.isEmpty()) {
            tier.clear();
            tierSession.clear();
        } else {
            tier.set(key);
            tierSession.set(Math.round(tracker.session("profit_" + key)));
        }

        var counters = tracker.sessionCounters();
        var keys = new TreeSet<String>();
        long count = 0;
        for (String counter : counters) {
            if (counter.startsWith("tokens_")) {
                count += Math.round(tracker.session(counter));
            } else if (counter.startsWith("bosses_") || counter.startsWith("profit_")) {
                String suffix = counter.substring(7);
                if (SlayerLoot.validKey(suffix)) {
                    keys.add(suffix);
                }
            }
        }
        tokens.set(count);
        var tiers = keys.stream().map(k -> new Tier(k, tracker.session("profit_" + k),
                Math.round(tracker.session("bosses_" + k)))).sorted(Comparator.comparingDouble(Tier::net).reversed())
                .toList();
        if (!tiers.equals(written)) {
            written = tiers;
            write(tiers);
        }
        long kills = tiers.stream().mapToLong(Tier::bosses).sum();
        long seconds = values.get(SlayerTracker.AVERAGE).orElse(0L);
        if (kills > 0) {
            perBoss.set(Math.round(net / kills));
        } else {
            perBoss.clear();
        }
        if (kills > 0 && seconds > 0) {
            perHourFight.set(Math.round(Math.round(net / kills) * 3600.0 / seconds));
        } else {
            perHourFight.clear();
        }
    }

    private void write(List<Tier> tiers) {
        byTier.set(tiers.stream().map(Tier::row).collect(Collectors.joining(" · ")));
        tiers.stream().filter(t -> t.bosses >= 3).max(Comparator.comparingDouble(Tier::rate))
                .ifPresentOrElse(t -> bestTier.set(SlayerLoot.label(t.key) + " · " + compact(Math.round(t.rate()))
                        + "/boss"), bestTier::clear);
    }

    static String compact(long amount) {
        return (amount < 0 ? "−" : "") + SlayerTracker.shortNumber(Math.abs(amount));
    }

    static String signed(long amount) {
        return (amount >= 0 ? "+" : "") + compact(amount);
    }

    // Parts of our own summary row, "+4.1M (10) 410k/boss".
    private static final Pattern BOSS_COUNT = Pattern.compile("^[^(]*\\((\\d+)\\).*$");
    private static final Pattern COUNT_BETWEEN = Pattern.compile(" \\(\\d+\\) ?");
    private static final Pattern LAST_DOT = Pattern.compile(" · $");

    static Element content(ValueReader values) {
        String summary = values.get(PROFIT_BY_TIER).orElse("");
        if (summary.isEmpty()) {
            return Element.EMPTY;
        }
        String prefix = values.get(PROFIT_UNPRICED).orElse(false) ? "~" : "";
        List<Element> rows = new ArrayList<>();
        for (String row : summary.split(" · ")) {
            int split = row.indexOf(' ', row.indexOf(' ') + 1);
            if (split > 0) {
                String amounts = row.substring(split + 1);
                // "+4.1M (10) 410k/boss": the count goes to the boss it belongs to, "Revenant V ×10".
                String count = BOSS_COUNT.matcher(amounts).replaceFirst(" ×$1");
                String worth = LAST_DOT.matcher(COUNT_BETWEEN.matcher(amounts).replaceFirst(" · ")).replaceFirst("");
                int each = worth.indexOf(" · ");
                rows.add(Ui.columns(row.substring(0, split) + (count.equals(amounts) ? "" : count),
                        Ui.value(prefix + (each < 0 ? worth : worth.substring(0, each)),
                                amounts.startsWith("−") ? Tone.DANGER : Tone.SUCCESS),
                        Ui.value(each < 0 ? "" : worth.substring(each + 3))));
            }
            if (rows.size() == 5) {
                break;
            }
        }
        values.get(PROFIT_SESSION).ifPresent(n -> rows.add(Ui.row("Session profit", prefix + signed(n),
                n < 0 ? Tone.DANGER : Tone.SUCCESS)));
        values.get(PROFIT_PER_HOUR_FIGHT).ifPresent(n -> rows.add(Ui.row("Profit/h in fights", prefix + signed(n),
                n < 0 ? Tone.DANGER : Tone.SUCCESS)));
        return Ui.card(values.get(NPC).orElse(false) ? "Slayer profit · NPC prices" : "Slayer profit", rows.toArray(Element[]::new));
    }

    /** A priced drop: its label reads {@code Scythe Blade 18.2M} or {@code Foul Flesh ×2 31k}. */
    record Drop(String item, long count, OptionalDouble value) {
        Drop after(HelmetDrops.Outcome outcome) {
            return outcome == HelmetDrops.Outcome.DOUBLED ? new Drop(item, count * 2,
                    value.isPresent() ? OptionalDouble.of(value.getAsDouble() * 2) : value) : this;
        }

        String label() {
            String name = count > 1 ? item + " ×" + count : item;
            return value.isPresent() ? name + " " + SlayerTracker.shortNumber(Math.round(value.getAsDouble())) : name;
        }
    }

    static Drop drop(TextMatch m, Prices prices) {
        String item = m.group("item").strip();
        long count = m.group("count") == null ? 1 : Long.parseLong(m.group("count").replace(",", ""));
        OptionalDouble each = prices.idForName(item).map(prices::worthOf).orElse(OptionalDouble.empty());
        return new Drop(item, count, each.isPresent() ? OptionalDouble.of(each.getAsDouble() * count) : OptionalDouble.empty());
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
