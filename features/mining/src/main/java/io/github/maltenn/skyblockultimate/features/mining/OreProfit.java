package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.List;

/** Quiet input to Earnings. Only the player's own mining opens a window for an ore. */
@RegisterFeature(id = "mining.ore_profit", islands = {
        "mining_3", "dwarven_mines", "mineshaft", "glacite_mineshafts", "crystal_hollows"})
public final class OreProfit implements Feature {
    public static final Setting<String> PRICE_SOURCE = Setting.choice("mining.ore_profit.price_source",
            "auto", "auto", "insta_sell", "sell_order", "npc");
    public static final ValueKey<Long> COINS = ValueKey.of("mining.ore_coins", Long.class);
    public static final ValueKey<Long> RATE = ValueKey.of("mining.ore_coins_per_hour", Long.class);
    public static final ValueKey<String> TOP = ValueKey.of("mining.ore_top", String.class);

    private final OreLedger[] ledgers = new OreLedger[Ore.ALL.length];
    private final SkyblockItem[] stacks = new SkyblockItem[36];
    private final Ore.Form[] forms = new Ore.Form[36];
    private final long[] held = new long[Ore.ALL.length];
    private final long[] reading = new long[Ore.ALL.length];
    private boolean baseline, menu, open;
    private long arrived, menuAt, lootUntil;
    private Values values;
    private ValuePublisher<Long> coins, rate;
    private ValuePublisher<String> top;
    private Tracker tracker;
    private Trackers trackers;
    private Prices prices;
    private Settings settings;
    private InstantSource clock;
    private SkyblockState state;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(Id.of("mining_ore"));
        prices = context.service(Prices.class);
        state = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        settings.get(PRICE_SOURCE);
        coins = context.own(values.publish(COINS));
        rate = context.own(values.publish(RATE));
        top = context.own(values.publish(TOP));
        reset();
        context.own(tracker.onReset(this::reset));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.on(BlockMined.class, this::mined);
        context.on(MenuChanged.class, event -> {
            open = event.menu().isPresent();
            if (open || event.previous().isPresent()) {
                menu = true;
                menuAt = clock.millis();
            }
        });
        context.on(InventorySnapshot.class, this::inventory);
        context.on(ChatReceived.class, this::sacks);
        var chat = context.service(ChatPatterns.class);
        for (var header : List.of(ChestPatterns.OPENED, ChestPatterns.LOOT, NucleusProfitPatterns.LOOT,
                CorpsePatterns.HEADER, FossilPatterns.DONE)) {
            context.own(chat.on(context.featureId(), header, ignored -> lootUntil = clock.millis() + 5000));
        }
        context.own(chat.on(context.featureId(), ChestPatterns.END, ignored -> lootUntil = 0));
        context.own(chat.on(context.featureId(), ChestPatterns.REWARD, line -> gift(line, line.group("amount"))));
        // A short indent or leading 10x can escape the common chest reader.
        context.own(chat.on(context.featureId(), CorpsePatterns.REWARD, line -> {
            if (clock.millis() < lootUntil && !state.compiled(ChestPatterns.REWARD).matcher(line.text()).matches()) {
                gift(line, line.group("count"));
            }
        }));
        context.own(chat.on(context.featureId(), NucleusProfitPatterns.REWARD, line -> {
            if (clock.millis() < lootUntil && line.group("front") != null
                    && !state.compiled(ChestPatterns.REWARD).matcher(line.text()).matches()) {
                gift(line, line.group("front"));
            }
        }));
        context.scheduler().every(20, this::publish);
    }

    private void reset() {
        Arrays.setAll(ledgers, ignored -> new OreLedger());
        Arrays.fill(stacks, null);
        Arrays.fill(forms, null);
        baseline = menu = open = false;
        lootUntil = 0;
        arrived = clock.millis();
        menuAt = Long.MIN_VALUE;
        publish();
    }

    private void mined(BlockMined event) {
        if (trackers.paused()) return;
        String island = switch (Islands.id(values.get(SkyblockValues.ISLAND).orElse(""))) {
            case "dwarven_mines" -> "mining_3";
            case "glacite_mineshafts" -> "mineshaft";
            default -> "crystal_hollows";
        };
        if (event.block().equals("minecraft:ice")) {
            ledgers[Ore.ICE.ordinal()].mined(clock.millis());
            return;
        }
        var row = BlockTable.lookup(event.block(), island, values.get(SkyblockValues.AREA).orElse("")).orElse(null);
        if (row == null) return;
        Ore ore = switch (row.category()) {
            case MITHRIL -> Ore.MITHRIL;
            case TITANIUM -> Ore.TITANIUM;
            case GLACITE -> {
                ledgers[Ore.ICE.ordinal()].mined(clock.millis());
                yield Ore.GLACITE;
            }
            default -> switch (row.name()) {
                case "Iron Ore", "Pure Iron" -> Ore.IRON;
                case "Gold Ore", "Pure Gold" -> Ore.GOLD;
                case "Lapis Ore", "Pure Lapis" -> Ore.LAPIS;
                case "Quartz Ore", "Pure Quartz" -> Ore.QUARTZ;
                case "Coal Ore", "Pure Coal" -> Ore.COAL;
                case "Emerald Ore", "Pure Emerald" -> Ore.EMERALD;
                case "Redstone Ore", "Pure Redstone" -> Ore.REDSTONE;
                case "Diamond Ore", "Pure Diamond" -> Ore.DIAMOND;
                case "Umber" -> Ore.UMBER;
                case "Tungsten" -> Ore.TUNGSTEN;
                case "Hard Stone" -> Ore.HARD_STONE;
                case "Cobblestone" -> Ore.COBBLESTONE;
                case "Obsidian" -> Ore.OBSIDIAN;
                default -> null;
            };
        };
        if (ore != null) ledgers[ore.ordinal()].mined(clock.millis());
    }

    private void gift(TextMatch line, String amount) {
        long now = clock.millis();
        if (now >= lootUntil) return;
        var form = Ore.find(line.group("item").strip());
        long count = amount == null ? 1 : MiningTab.number(amount).orElse(0);
        if (form != null && count > 0 && count <= Integer.MAX_VALUE) {
            long units = count * form.units();
            if (!undo(form.ore(), now - 1000, units)) ledgers[form.ore().ordinal()].gift(now, units);
        }
    }

    private void inventory(InventorySnapshot snapshot) {
        Arrays.fill(reading, 0);
        for (int slot = 0; slot < stacks.length; slot++) {
            var item = snapshot.slots().get(slot);
            if (stacks[slot] != item) {
                stacks[slot] = item;
                forms[slot] = item == null ? null : Ore.find(item.id());
            }
            var form = forms[slot];
            if (form != null) reading[form.ore().ordinal()] += item.count() * form.units();
        }
        long now = clock.millis();
        for (Ore ore : Ore.ALL) {
            int i = ore.ordinal();
            long delta = reading[i] - held[i];
            held[i] = reading[i];
            if (!baseline || delta == 0) continue;
            long units = ledgers[i].inventory(now, delta, menu || open);
            if (units > 0 && !trackers.paused()) ledgers[i].credited(now, units, count(ore, units));
        }
        baseline = true;
        menu = open;
    }

    private void sacks(ChatReceived chat) {
        if (open || chat.hover().isEmpty() || trackers.paused()) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return;
        long now = clock.millis();
        long start = now - 1000 * Long.parseLong(summary.group("seconds"));
        if (start < arrived || menuAt >= start - 5000) return;
        var row = state.compiled(SackPatterns.ROW);
        long[] net = new long[Ore.ALL.length];
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var match = row.matcher(line);
                if (!match.matches()) continue;
                var form = Ore.find(match.group("item").strip());
                if (form == null) continue;
                int i = form.ore().ordinal();
                long delta = Long.parseLong(match.group("delta").replace(",", ""));
                if (Math.abs(delta) > Integer.MAX_VALUE) return;
                net[i] += delta * form.units();
            }
        }
        for (Ore ore : Ore.ALL) {
            int i = ore.ordinal();
            if (net[i] < 0 && undo(ore, start, -net[i])) continue;
            if (net[i] != 0) count(ore, ledgers[i].sack(now, start - 5000, net[i]));
        }
    }

    private boolean undo(Ore ore, long since, long units) {
        if (trackers.paused() || tracker.session(ore.counter) < units) return false;
        var credit = ledgers[ore.ordinal()].matching(since, units);
        if (credit == null) return false;
        tracker.count("units", -units);
        tracker.count(ore.counter, -units);
        tracker.count("coins", -credit.coins());
        tracker.count(ore.coinCounter, -credit.coins());
        publish();
        return true;
    }

    private double count(Ore ore, long units) {
        if (units <= 0 || !tracker.count("units", units)) return 0;
        tracker.count(ore.counter, units);
        double gain = units * ore.price(prices, settings.get(PRICE_SOURCE));
        if (gain > 0) {
            tracker.count("coins", gain);
            tracker.count(ore.coinCounter, gain);
        }
        publish();
        return gain;
    }

    private void publish() {
        coins.set(Math.round(tracker.session("coins")));
        rate.set(Math.round(tracker.perHour("coins")));
        double most = 0;
        String best = "";
        for (Ore ore : Ore.ALL) {
            double amount = tracker.session(ore.coinCounter);
            if (amount > most) {
                most = amount;
                best = ore.label;
            }
        }
        top.set(best);
    }
}
