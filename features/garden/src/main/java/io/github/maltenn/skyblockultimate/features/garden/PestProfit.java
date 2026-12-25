package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.GardenHud.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FoundCoins;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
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
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Reads Garden pest loot and rare drops, purse changes and sidebar Bits. Captures the Garden
 * price at drop time. Ideas from SkyHanni PestProfitTracker.kt, no code.
 */
@RegisterFeature(id = "garden.pest_profit", islands = {"garden"})
public final class PestProfit implements Feature {
    private static final String PREFIX = "garden.pest_profit.";
    public static final Setting<String> CHAT = Setting.choice(PREFIX + "chat", "value", "value", "keep", "hide");
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber(PREFIX + "alert_value", 0, 0, 10_000_000_000L);
    public static final Setting<Boolean> COINS = Setting.toggle(PREFIX + "coins", true);
    public static final Setting<Long> COINS_CAP = Setting.wholeNumber(PREFIX + "coins_cap", 10_000, 1000, 1_000_000);
    public static final Setting<Double> BITS_VALUE = Setting.number(PREFIX + "bits_value", 0, 0, 2000);
    public static final Setting<Boolean> SPRAYS = Setting.toggle(PREFIX + "sprays", true);
    public static final Setting<String> PEST = Setting.choice(PREFIX + "pest", PestDrops.ALL, PestDrops.ALL, "beetle",
            "cricket", "dragonfly", "earthworm", "field_mouse", "firefly", "fly", "locust", "lunar_moth", "mite",
            "mosquito", "moth", "praying_mantis", "rat", "slug");
    /** Names of drops, separated by commas, that do not count. They stay recorded and come back when removed here. */
    public static final Setting<String> SKIP = Setting.text(PREFIX + "skip", "");

    public static final ValueKey<Long> PROFIT_SESSION = ValueKey.of("garden.pest_profit_session", Long.class);
    public static final ValueKey<Long> PROFIT_PER_HOUR = ValueKey.of("garden.pest_profit_per_hour", Long.class);
    public static final ValueKey<Long> PROFIT_TOTAL = ValueKey.of("garden.pest_profit_total", Long.class);
    public static final ValueKey<Long> PROFIT_PER_KILL = ValueKey.of("garden.pest_profit_per_kill", Long.class);
    public static final ValueKey<Long> KILLS_SESSION = ValueKey.of("garden.pest_kills_session", Long.class);
    public static final ValueKey<Long> LOOT_VALUE = ValueKey.of("garden.pest_loot_value", Long.class);
    public static final ValueKey<Long> COINS_SESSION = ValueKey.of("garden.pest_coins_session", Long.class);
    public static final ValueKey<Long> BITS_SESSION = ValueKey.of("garden.pest_bits_session", Long.class);
    public static final ValueKey<Long> SPRAY_COST = ValueKey.of("garden.pest_spray_cost", Long.class);
    public static final ValueKey<String> LAST_DROP = ValueKey.of("garden.pest_last_drop", String.class);
    public static final ValueKey<String> LAST_KILL = ValueKey.of("garden.pest_last_kill", String.class);
    public static final ValueKey<String> TOP_DROP = ValueKey.of("garden.pest_top_drop", String.class);
    public static final ValueKey<String> PROFIT_BY_PEST = ValueKey.of("garden.pest_profit_by_pest", String.class);
    public static final ValueKey<Boolean> PROFIT_UNPRICED = ValueKey.of("garden.pest_profit_unpriced", Boolean.class);

    // Source: SkyHanni PestProfitTracker.kt (kill coins 1,000 to 10,000)
    private static final long COIN_FLOOR = 1000;
    private static final long COIN_MS = 2000;
    private static final long PET_MS = 10_000;
    private static final int DROP_ROWS = 8;

    /** @param unknown whether nothing of it has an NPC price, on a profile that only sells there */
    private record Bucket(String name, long value, long kills, boolean unknown) {
        String summary() {
            if (unknown) return name + " (" + kills + ")";
            return name + " " + signed(value) + " (" + kills + ")"
                    + (kills == 0 ? "" : " " + compact(Math.round((double) value / kills)) + "/kill");
        }
    }
    private record Ranking(List<Bucket> buckets, boolean unknown, List<PestDrops.Row> drops) {}
    private static final ValueKey<Ranking> RANKING = ValueKey.of("garden.pest_profit_rows", Ranking.class);
    private ValuePublisher<Ranking> ranking;
    private Settings settings;
    private Values values;
    private Prices prices;
    private Tracker tracker;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private boolean closing;
    private Triggers triggers;
    private InstantSource clock;
    private FoundCoins found;
    private ValuePublisher<Long> profitSession;
    private ValuePublisher<Long> profitPerHour;
    private ValuePublisher<Long> profitTotal;
    private ValuePublisher<Long> profitPerKill;
    private ValuePublisher<Long> killsSession;
    private ValuePublisher<Long> lootValue;
    private ValuePublisher<Long> coinsSession;
    private ValuePublisher<Long> bitsSession;
    private ValuePublisher<Long> sprayCost;
    private ValuePublisher<String> lastDrop;
    private ValuePublisher<String> lastKill;
    private ValuePublisher<String> topDrop;
    private ValuePublisher<String> profitByPest;
    private ValuePublisher<Boolean> profitUnpriced;

    private PestLedger ledger = new PestLedger();
    private final ArrayDeque<Drop> waiting = new ArrayDeque<>();
    private final List<Drop> pets = new ArrayList<>();
    private Drop best;
    private Drop last;
    private String pest;
    private long killNumber;
    private long killValue;
    private boolean paid;
    private Long bits;
    private Set<String> skipped = Set.of();
    private HelmetDrops helmet;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(Id.of("garden_pest_profit"));
        context.own(tracker.onReset(() -> {
            best = null;
            topDrop.clear();
            pets.removeIf(drop -> drop.owner != null); // its estimate is gone, so there is nothing to correct
            publish();
        }));
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        found = FoundCoins.of(context);
        settings.get(CHAT);
        settings.get(ALERT_VALUE);
        settings.get(COINS);
        settings.get(COINS_CAP);
        settings.get(BITS_VALUE);
        settings.get(SPRAYS);
        settings.get(FarmingRate.PRICE_SOURCE);
        settings.get(PEST);
        skipped = PestDrops.skipped(prices, tracker, settings.get(SKIP));
        ranking = context.own(values.publish(RANKING));
        profitSession = context.own(values.publish(PROFIT_SESSION));
        profitPerHour = context.own(values.publish(PROFIT_PER_HOUR));
        profitTotal = context.own(values.publish(PROFIT_TOTAL));
        profitPerKill = context.own(values.publish(PROFIT_PER_KILL));
        killsSession = context.own(values.publish(KILLS_SESSION));
        lootValue = context.own(values.publish(LOOT_VALUE));
        coinsSession = context.own(values.publish(COINS_SESSION));
        bitsSession = context.own(values.publish(BITS_SESSION));
        sprayCost = context.own(values.publish(SPRAY_COST));
        lastDrop = context.own(values.publish(LAST_DROP));
        lastKill = context.own(values.publish(LAST_KILL));
        topDrop = context.own(values.publish(TOP_DROP));
        profitByPest = context.own(values.publish(PROFIT_BY_PEST));
        profitUnpriced = context.own(values.publish(PROFIT_UNPRICED));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PestLootPatterns.LOOT, this::loot));
        context.own(chat.on(context.featureId(), PestLootPatterns.RARE, this::rare));
        context.own(chat.on(context.featureId(), RareCropPatterns.CROP, this::feast));
        context.own(chat.on(context.featureId(), PestLootPatterns.SHARD_CHARMED, this::shard));
        context.own(chat.on(context.featureId(), PestLootPatterns.SHARD_CAUGHT, this::shard));
        context.own(chat.on(context.featureId(), SprayPatterns.SPRAYED, this::spray));
        context.own(context.service(ChatFilter.class).add(context.featureId(), ChatFilter.Filter.named(
                new ChatFilter.Kind("Pest loot", () -> settings.set(CHAT, "keep")), this::filter)));
        context.on(PurseChanged.class, this::purse);
        context.on(ItemGained.class, this::gain);
        context.own(values.observe(SkyblockValues.BITS, next -> bits(next.orElse(null))));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refresh()));
        context.own(triggers.listen(Id.of("garden.pest_profit_reset"), ignored -> {
            finishPending();
            tracker.resetSession();
            refresh();
        }));
        context.own(settings.onChange(FarmingRate.PRICE_SOURCE, ignored -> publish()));
        context.own(settings.onChange(PEST, ignored -> publish()));
        context.own(settings.onChange(SKIP, ignored -> publish()));
        context.on(PricesUpdated.class, event -> {
            if (event.source() != PricesUpdated.Source.VALUATION) return;
            // A profile can be read after a drop. What is not booked yet follows it, what is booked stays.
            waiting.forEach(this::value);
            publish();
        });
        closing = false;
        context.own(() -> {
            closing = true;
            finishPending();
        });
        context.scheduler().every(20, this::tick);
        refresh();
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.pest_profit").hiddenByDefault()
                .name("hud.garden.pest_profit").placement(Placement.below(Id.of("garden.hud"), 4))
                .show(Show.WHEN_ACTIVE).activity(PROFIT_SESSION, LAST_DROP).content(PestProfit::content)
                .preview(PROFIT_SESSION, 1_200_000L).preview(PROFIT_PER_HOUR, 2_100_000L)
                .preview(PROFIT_PER_KILL, 30_000L).preview(PROFIT_UNPRICED, false)
                .preview(RANKING, new Ranking(List.of(new Bucket("Locust", 1_200_000, 40, false)), false,
                        List.of(new PestDrops.Row("ENCHANTED_POTATO", "Enchanted Potato", 280, 1_200_000)))).preview(SPRAY_COST, 0L)
                .preview(LAST_DROP, "Enchanted Potato ×7 4.5k").build()));
        helmet = HelmetDrops.open(context);
    }

    private void refresh() {
        ledger = new PestLedger();
        waiting.clear();
        pets.clear();
        last = best = null;
        pest = null;
        lastDrop.clear();
        if (tracker.session("best_value") > 0) tracker.label("best_label").ifPresent(topDrop::set);
        else topDrop.clear();
        lastKill.clear();
        bits = values.get(SkyblockValues.BITS).orElse(null);
        publish();
    }

    private void tick() {
        long now = clock.millis();
        pets.removeIf(drop -> now - drop.time > PET_MS);
        if (!waiting.isEmpty()) {
            expire(now);
            publish();
        }
        if ("garden".equals(values.get(SkyblockValues.ISLAND).orElse(""))
                && (values.get(FarmingRate.CROP).isPresent() || values.get(Pests.ALIVE).orElse(0L) > 0)) {
            tracker.count("active_seconds", 1);
            profitPerHour.set(Math.round(perHour()));
        }
    }

    // There can be no later claim when this activation or session ends.
    private void finishPending() {
        while (!waiting.isEmpty()) book(waiting.removeFirst(), "unknown", true);
    }

    private void expire(long now) {
        for (var ignored : ledger.expire(now)) book(waiting.removeFirst(), "unknown", true);
    }

    private void loot(TextMatch line) {
        long now = clock.millis();
        expire(now);
        Drop drop = quote(line, false);
        var loot = ledger.loot(line.group("pest"), drop.name, drop.count, now);
        if (loot.newKill()) {
            pest = loot.pest();
            paid = false;
            killNumber++;
            killValue = 0;
            tracker.count("kills", 1);
            tracker.count("kills_" + pest, 1);
            for (var ignored : ledger.claim(pest, now)) book(waiting.removeFirst(), pest, true);
        }
        book(drop, pest, false);
        publish();
        if (loot.newKill()) triggers.fire(Id.of("garden.pest_kill"), Map.of("pest", pest, "value", killValue));
    }

    private void rare(TextMatch line) {
        boolean pet = line.group("kind").equals("PET");
        Drop drop = quote(line, pet);
        if (pet) pets.add(drop);
        helmet.offer(drop.name, settled -> rare(drop, settled.outcome()));
    }

    private void rare(Drop drop, HelmetDrops.Outcome outcome) {
        if (outcome == HelmetDrops.Outcome.DELETED) {
            pets.remove(drop);
            return;
        }
        if (outcome == HelmetDrops.Outcome.DOUBLED) {
            drop.count *= 2;
            drop.value *= 2;
        }
        ledger.rare(drop.name, drop.time).ifPresentOrElse(owner -> {
            book(drop, owner, true);
            publish();
        }, () -> waiting.addLast(drop));
    }

    /** A Harvest Feast ingredient from a pest comes with the rare crop line instead of the pest's own. */
    private void feast(TextMatch line) {
        PestDrops.feastPest(line.group("item").strip(), values.get(SkyblockValues.HELD_ITEM)).ifPresent(owner -> {
            book(quote(line.group("item").strip(), 1, false), owner, true);
            publish();
        });
    }

    private void shard(TextMatch line) {
        // A Slug gives a Keeled Slug Shard, every other pest a shard of its own name.
        String owner = PestLedger.pestId(line.group("pest").equals("Keeled Slug") ? "Slug" : line.group("pest"));
        if (owner.equals("unknown")) return;
        long count = line.group("amount") == null ? 1 : line.number("amount");
        String name = line.group("pest") + " Shard";
        var drop = new Drop(ProductNames.shard(line.group("pest")), name, count,
                clock.millis(), false);
        value(drop);
        book(drop, owner, true);
        publish();
    }

    private Drop quote(TextMatch line, boolean pet) {
        return quote(line.group("item"), line.group("amount") == null ? 1 : line.number("amount"), pet);
    }

    private Drop quote(String name, long count, boolean pet) {
        var drop = new Drop(PestDrops.id(prices, name), name, count, clock.millis(), pet);
        value(drop);
        return drop;
    }

    /** Pets, vinyls and most books have no NPC price: where only that counts they stay unpriced. */
    private void value(Drop drop) {
        String id = drop.id;
        OptionalDouble price = OptionalDouble.empty();
        drop.npc = FarmingRate.npcOnly(settings, prices);
        drop.estimate = drop.pet;
        if (drop.npc) {
            if (!drop.pet) price = prices.worthOf(id);
        } else if (drop.pet) {
            price = IntStream.rangeClosed(0, 5).mapToObj(tier -> prices.lowestBin(id + ";" + tier))
                    .flatMapToDouble(OptionalDouble::stream).min();
        } else if (id.startsWith("SHARD_") || prices.idForName(drop.name).isPresent()) {
            price = FarmingRate.price(prices, id, FarmingRate.source(settings, prices));
            if (price.isEmpty() || (prices.bazaarSell(id).isEmpty() && prices.bazaarBuy(id).isEmpty())) {
                price = prices.lowestBin(id);
                if (price.isEmpty()) price = prices.npcSell(id);
            }
        }
        drop.price(price);
    }

    private ChatFilter.Decision filter(String text) {
        if (!text.contains(PestLootPatterns.LOOT.anchor().orElseThrow())) return ChatFilter.Decision.KEEP;
        var match = PestLootPatterns.LOOT.compiled().matcher(text);
        if (!match.matches()) return ChatFilter.Decision.KEEP;
        return switch (settings.get(CHAT)) {
            case "keep" -> ChatFilter.Decision.KEEP;
            case "hide" -> ChatFilter.Decision.HIDE;
            default -> {
                Drop drop = quote(new TextMatch(PestLootPatterns.LOOT, text, match), false);
                yield ChatFilter.Decision.replace("+" + drop.count + "x " + drop.name + " · " + match.group("pest")
                        + (drop.priced ? " · " + compact(drop.value) : ""));
            }
        };
    }

    /** Shared by the attribution queue and the inventory correction window. */
    private static final class Drop {
        final String id;
        final String name;
        long count;
        final long time;
        final boolean pet;
        /** Whether it was valued at NPC prices only. */
        boolean npc;
        boolean estimate;
        boolean priced;
        boolean alerted;
        long value;
        String owner;
        long kill;

        Drop(String id, String name, long count, long time, boolean pet) {
            this.id = id;
            this.name = name;
            this.count = count;
            this.time = time;
            this.pet = pet;
        }

        void price(OptionalDouble price) {
            priced = price.isPresent();
            value = Math.round(price.orElse(0) * count);
        }

        String label() {
            return name + (count > 1 ? " ×" + count : "")
                    + (priced ? (estimate ? " ~" : " ") + compact(value) : "");
        }
    }

    private void book(Drop drop, String owner, boolean rare) {
        drop.owner = owner;
        drop.kill = owner.equals(pest) && ledger.recentKill(clock.millis(), PestLedger.RARE_MS) ? killNumber : -1;
        tracker.count("item_" + drop.id, drop.count);
        tracker.count(PestDrops.COUNT + owner + "." + drop.id, drop.count);
        tracker.setLabel("name_" + drop.id, drop.name);
        PestDrops.remember(tracker, drop.name, drop.id);
        if (!drop.priced) tracker.count("unpriced", 1);
        if (last == null || last.time <= drop.time) last = drop;
        credit(drop, drop.value);
        triggers.fire(Id.of("garden.pest_drop"), Map.of("pest", owner, "item", drop.name,
                "count", drop.count, "value", drop.value, "rare", rare));
    }

    private void credit(Drop drop, long delta) {
        tracker.count("value_" + drop.id, delta);
        tracker.count(PestDrops.VALUE + drop.owner + "." + drop.id, delta);
        tracker.count("drops", delta);
        profit(drop.owner, delta);
        if (drop.kill == killNumber) {
            killValue += delta;
            lastKill.set(display(pest) + (killValue == 0 && drop.npc && !drop.priced ? "" : " " + signed(killValue)));
        }
        if (last == drop) lastDrop.set(drop.label());
        if (drop.priced && (best == drop || drop.value > tracker.session("best_value"))
                && tracker.count("best_value", drop.value - tracker.session("best_value"))) {
            tracker.setLabel("best_label", drop.label());
            best = drop;
            topDrop.set(drop.label());
        }
        long threshold = settings.get(ALERT_VALUE);
        if (!drop.alerted && threshold > 0 && drop.value >= threshold) {
            drop.alerted = true;
            Runnable notice = () -> alerts.notice(GardenHud.PEST_ICON, drop.label(), 3);
            // Nothing can wait any more while the feature stops.
            if (closing) notice.run();
            else voice.unlessTold(scheduler, OneVoice.drop(drop.name), notice);
            alerts.sound(Alerts.Sound.RARE);
            triggers.fire(Id.of("garden.pest_valuable_drop"), Map.of("pest", drop.owner,
                    "item", drop.name, "count", drop.count, "value", drop.value));
        }
    }

    private void profit(String owner, double value) {
        tracker.count("profit", value);
        tracker.count("profit_" + owner, value);
    }

    private void gain(ItemGained event) {
        long now = clock.millis();
        String key = event.priceKey();
        if (key.startsWith("ENCHANTMENT_") && ledger.recentKill(now, PestLedger.RARE_MS)) {
            var drop = new Drop(key, prices.nameForId(key).orElseGet(() -> bookName(event)), event.count(), now, false);
            drop.npc = FarmingRate.npcOnly(settings, prices);
            var price = drop.npc ? prices.worthOf(key) : prices.lowestBin(key);
            if (price.isEmpty() && !drop.npc) price = prices.valueOf(key);
            drop.price(price);
            book(drop, pest, true);
            publish();
            return;
        }
        // The inventory tells the rarity for the market price. It adds none where only NPC prices count.
        if (FarmingRate.npcOnly(settings, prices)) return;
        var iterator = pets.iterator();
        while (iterator.hasNext()) {
            Drop drop = iterator.next();
            if (drop.npc || now - drop.time > PET_MS || !key.startsWith(drop.id + ";")) continue;
            var exact = prices.lowestBin(key);
            if (exact.isEmpty()) return;
            iterator.remove();
            long previous = drop.value;
            drop.estimate = false;
            drop.value = Math.round(exact.getAsDouble() * drop.count);
            if (drop.owner != null && !drop.priced && tracker.session("unpriced") > 0) tracker.count("unpriced", -1);
            drop.priced = true;
            if (drop.owner != null) {
                credit(drop, drop.value - previous);
                publish();
            }
            return;
        }
    }

    // Inventory events can have only a generic book name. The price key includes the enchantment.
    private static String bookName(ItemGained event) {
        String key = event.priceKey();
        int start = "ENCHANTMENT_".length();
        int end = key.lastIndexOf('_');
        if (end <= start) return event.name();
        String level = switch (key.substring(end + 1)) {
            case "1" -> "I";
            case "2" -> "II";
            case "3" -> "III";
            case "4" -> "IV";
            case "5" -> "V";
            case "6" -> "VI";
            case "7" -> "VII";
            case "8" -> "VIII";
            case "9" -> "IX";
            case "10" -> "X";
            default -> key.substring(end + 1);
        };
        return display(key.substring(start, end).toLowerCase(Locale.ROOT)) + " " + level;
    }

    private void purse(PurseChanged event) {
        long rise = found.in(event);
        if (paid || !settings.get(COINS) || rise < COIN_FLOOR || rise > settings.get(COINS_CAP)
                || !ledger.recentKill(clock.millis(), COIN_MS)) return;
        paid = true;
        tracker.count("coins", rise);
        profit(pest, rise);
        publish();
    }

    private void bits(Long current) {
        Long previous = bits;
        bits = current;
        if (previous == null || current == null || current <= previous
                || !ledger.recentKill(clock.millis(), PestLedger.RARE_MS)) return;
        long rise = current - previous;
        double value = rise * settings.get(BITS_VALUE);
        tracker.count("bits", rise);
        tracker.count("bits_value", value);
        profit(pest, value);
        publish();
    }

    private void spray(TextMatch line) {
        if (!settings.get(SPRAYS)) return;
        long count = line.group("amount") == null ? 1 : line.number("amount");
        var price = SprayTable.idForMaterial(line.group("material")).map(prices::bazaarBuy)
                .orElse(OptionalDouble.empty());
        tracker.count("spray_count", count);
        // Nobody bought these at the Bazaar where only NPC prices count.
        if (FarmingRate.npcOnly(settings, prices)) {
            publish();
            return;
        }
        if (price.isEmpty()) tracker.count("unpriced", 1);
        double cost = count * price.orElse(0);
        tracker.count("sprays", -cost);
        tracker.count("profit", -cost);
        publish();
    }

    private long session(String key) {
        return Math.round(tracker.session(key));
    }

    private boolean every() {
        return settings.get(PEST).equals(PestDrops.ALL);
    }

    /** One number without the drops left out. */
    private double net(ToDoubleFunction<String> read, String pest) {
        boolean every = pest.equals(PestDrops.ALL);
        double sum = read.applyAsDouble(every ? "profit" : "profit_" + pest);
        String prefix = every ? "value_" : PestDrops.VALUE + pest + ".";
        for (String id : skipped) sum -= read.applyAsDouble(prefix + id);
        return sum;
    }

    private double perHour() {
        return net(tracker::perHour, settings.get(PEST));
    }

    private void publish() {
        skipped = PestDrops.skipped(prices, tracker, settings.get(SKIP));
        String shown = settings.get(PEST);
        long kills = session(every() ? "kills" : "kills_" + shown);
        double profit = net(tracker::session, shown);
        profitSession.set(Math.round(profit));
        profitPerHour.set(Math.round(perHour()));
        profitTotal.set(Math.round(net(tracker::total, shown)));
        if (kills == 0) profitPerKill.clear();
        else profitPerKill.set(Math.round(profit / kills));
        killsSession.set(kills);
        lootValue.set(session("drops"));
        coinsSession.set(session("coins"));
        bitsSession.set(session("bits"));
        // A spray draws every pest, so it belongs to the whole and not to one of them.
        sprayCost.set(every() ? -session("sprays") : 0);
        profitUnpriced.set(session("unpriced") > 0);
        boolean unknown = session("unpriced") > 0 && FarmingRate.npcOnly(settings, prices);
        var buckets = tracker.sessionCounters().stream()
                .filter(key -> key.startsWith("kills_") || key.startsWith("profit_"))
                .map(key -> key.substring(key.indexOf('_') + 1)).distinct()
                .filter(id -> every() || id.equals(shown))
                .map(id -> {
                    long value = Math.round(net(tracker::session, id));
                    return new Bucket(display(id), value, session("kills_" + id), unknown && value == 0);
                })
                .sorted(Comparator.comparingLong(Bucket::value).reversed().thenComparing(Bucket::name)).toList();
        ranking.set(new Ranking(buckets, unknown && Math.round(profit) == 0,
                PestDrops.rows(tracker, shown, skipped, DROP_ROWS)));
        profitByPest.set(buckets.stream().map(Bucket::summary).collect(Collectors.joining(" · ")));
    }

    private static String display(String id) {
        return java.util.Arrays.stream(id.split("_+")).filter(word -> !word.isEmpty()).map(word -> Character.toUpperCase(word.charAt(0))
                + word.substring(1)).collect(Collectors.joining(" "));
    }

    private static String signed(long amount) {
        return (amount < 0 ? "−" : "+") + compact(Math.abs(amount));
    }

    static Element content(ValueReader values) {
        var buckets = values.get(RANKING).map(Ranking::buckets).orElse(List.of());
        long spray = values.get(SPRAY_COST).orElse(0L);
        String mark = values.get(PROFIT_UNPRICED).orElse(false) ? "~" : "";
        if (buckets.isEmpty() && spray == 0 && mark.isEmpty()) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        // A pet alone on Ironman is worth an unknown amount, not nothing.
        boolean unknown = values.get(RANKING).filter(Ranking::unknown).isPresent();
        if (!unknown) {
            values.get(PROFIT_PER_HOUR).filter(rate -> rate != 0)
                    .ifPresent(rate -> rows.add(amount("Profit/h", mark, rate)));
            values.get(PROFIT_PER_KILL).ifPresent(value -> rows.add(amount("Profit per kill", mark, value)));
        }
        for (Bucket bucket : buckets.subList(0, Math.min(spray > 0 ? 2 : 3, buckets.size()))) {
            String kills = bucket.kills + (bucket.kills == 1 ? " kill" : " kills");
            rows.add(bucket.unknown ? Ui.row(bucket.name, kills)
                    : Ui.row(bucket.name, mark + signed(bucket.value) + " · " + kills, Tone.SUCCESS));
        }
        if (spray > 0) rows.add(amount("Spray cost", mark, -spray));
        if (unknown) return rows.isEmpty() ? Element.EMPTY : Ui.card("Pest profit", rows.toArray(Element[]::new));
        var drops = values.get(RANKING).map(Ranking::drops).orElse(List.of());
        if (values.get(HudWidget.EXPANDED).orElse(false) && !drops.isEmpty()) {
            rows.add(Ui.hint("Drops"));
            for (var drop : drops) rows.add(Ui.row(drop.label(), drop.value() == 0 ? "No price" : compact(drop.value())));
        }
        // The session's total beside the title: folded, the card still says what it is about.
        long session = values.get(PROFIT_SESSION).orElse(0L);
        return Ui.card(Ui.header("Pest profit", Ui.value(mark + signed(session),
                session < 0 ? Tone.DANGER : Tone.SUCCESS)), rows);
    }

    private static Element amount(String label, String mark, long value) {
        return Ui.row(label, mark + signed(value), value < 0 ? Tone.DANGER : Tone.SUCCESS);
    }
}
