package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.compact;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What treasure chests gave besides powder. The card works with counts, so the worth follows the prices of now and the
 * profile's own; only the Earnings card adds up coins. Gems from chests are in Gemstone profit too: two views of the
 * same gems, never one sum.
 */
@RegisterFeature(id = "mining.chest_loot", islands = {MiningTab.CRYSTAL_HOLLOWS, MiningTab.DWARVEN_MINES})
public final class ChestLoot implements Feature {
    private static final String ID = "mining.chest_loot";
    private static final String COUNT = "count.", CHESTS_COUNTER = "chests", NAMES = "names";
    /** The card stays this long after a chest: the next one is often a minute of mining away. */
    static final long RECENT_MILLIS = 180_000;
    private static final int TOP = 3, ALL = 12;

    public static final Setting<Boolean> STRUCTURE = Setting.toggle(ID + ".structure_chests", false);

    static final ValueKey<Long> COINS = ValueKey.of(ID + "_coins", Long.class);
    static final ValueKey<Long> PER_HOUR = ValueKey.of(ID + "_per_hour", Long.class);
    static final ValueKey<Long> PER_CHEST = ValueKey.of(ID + "_per_chest", Long.class);
    static final ValueKey<Long> CHESTS = ValueKey.of(ID + "_chests", Long.class);
    static final ValueKey<Long> CHESTS_PER_HOUR = ValueKey.of(ID + "_chests_per_hour", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of(ID + "_total", Long.class);
    static final ValueKey<Long> CHESTS_TOTAL = ValueKey.of(ID + "_chests_total", Long.class);
    static final ValueKey<Long> PARTS = ValueKey.of(ID + "_parts", Long.class);
    static final ValueKey<String> PARTS_MISSING = ValueKey.of(ID + "_parts_missing", String.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of(ID + "_recent", Boolean.class);

    /** @param priced whether every item in it has a price */
    record Row(String name, long count, long coins, boolean priced) {
        String worth() { return CorpseLedger.amount(coins, !priced).replace("+", ""); }
    }
    /** @param partsFound a chest gave a part this session, so the set matters now */
    record Card(List<Row> rows, boolean partial, boolean totalPartial, boolean partsFound) {}
    static final ValueKey<Card> CARD = ValueKey.of(ID + "_card", Card.class);

    private final ChestReward reader = new ChestReward();
    private Settings settings;
    private Values values;
    private Prices prices;
    private Tracker tracker;
    private InstantSource clock;
    private RobotParts parts;
    private long until;
    private ValuePublisher<Long> coins, perHour, perChest, chests, chestsPerHour, total, chestsTotal, partsOut;
    private ValuePublisher<String> partsMissing;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_chest_loot"));
        parts = new RobotParts(tracker);
        settings.get(STRUCTURE);
        coins = context.own(values.publish(COINS));
        perHour = context.own(values.publish(PER_HOUR));
        perChest = context.own(values.publish(PER_CHEST));
        chests = context.own(values.publish(CHESTS));
        chestsPerHour = context.own(values.publish(CHESTS_PER_HOUR));
        total = context.own(values.publish(TOTAL));
        chestsTotal = context.own(values.publish(CHESTS_TOTAL));
        partsOut = context.own(values.publish(PARTS));
        partsMissing = context.own(values.publish(PARTS_MISSING));
        recent = context.own(values.publish(RECENT));
        card = context.own(values.publish(CARD));

        var chat = context.service(ChatPatterns.class);
        for (var pattern : List.of(ChestPatterns.OPENED, ChestPatterns.LOOT, ChestPatterns.REWARD, ChestPatterns.END)) {
            context.own(chat.on(context.featureId(), pattern, line -> reader.accept(line, clock.millis()).ifPresent(this::record)));
        }
        context.own(chat.on(context.featureId(), ChestPatterns.COMPACT, ignored -> stone()));
        context.own(chat.on(context.featureId(), NucleusPatterns.PROFESSOR, line -> {
            parts.professor(line);
            parts();
        }));
        context.on(InventorySnapshot.class, snapshot -> {
            parts.inventory(snapshot);
            parts();
        });
        context.own(values.observe(SackStock.STOCK, ignored -> parts()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            parts.reload();
            publish();
        }));
        context.own(context.service(Triggers.class).listen(Id.of("mining.chests_reset"), ignored -> {
            tracker.resetSession();
        }));
        context.own(tracker.onReset(() -> {
            until = 0;
            publish();
        }));
        context.on(PricesUpdated.class, ignored -> publish());
        context.scheduler().every(20, () -> {
            reader.expire(clock.millis()).ifPresent(this::record);
            recent.set(clock.millis() < until);
        });
        publish();
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Chest loot")
                .show(Show.WHEN_ACTIVE).placement(Placement.below(Id.of("mining.fossil_profit"), 4))
                .activity(CHESTS).happening(r -> r.get(RECENT).orElse(false)).content(ChestLoot::content)
                .preview(CHESTS, 38L).preview(CHESTS_PER_HOUR, 74L).preview(COINS, 1_420_000L)
                .preview(PER_HOUR, 2_760_000L).preview(PER_CHEST, 37_400L).preview(PARTS, 4L)
                .preview(PARTS_MISSING, "FTX 3070, Synthetic Heart").preview(RECENT, true)
                .preview(CARD, new Card(List.of(new Row(ChestLootPrices.PARTS, 3, 810_000, true),
                        new Row("Amber", 96, 240_000, true), new Row(ChestLootPrices.EGGS, 5, 160_000, true)),
                        false, false, true)).build()));
    }

    private void record(ChestReward.Reward reward) {
        if (reward.loot() && !settings.get(STRUCTURE)) {
            // Its parts are in the inventory all the same.
            reward.items().forEach(parts::found);
            parts();
            return;
        }
        // An opening whose rewards never came through is not a chest worth nothing.
        if (reward.items().isEmpty() && reward.powder().isEmpty()) return;
        if (!tracker.count(CHESTS_COUNTER, 1)) {
            reward.items().forEach(parts::found);
            parts();
            return;
        }
        var names = names();
        boolean grown = false;
        for (var item : reward.items().entrySet()) {
            tracker.count(COUNT + item.getKey(), item.getValue());
            earned(item.getKey(), item.getValue());
            parts.found(item.getKey(), item.getValue());
            grown |= names.add(item.getKey());
        }
        if (grown) tracker.setLabel(NAMES, String.join("\n", names));
        until = clock.millis() + RECENT_MILLIS;
        publish();
    }

    /** Coins at the price of this moment, for the Earnings card. Gems that Gemstone profit counts are left to it. */
    private void earned(String name, long count) {
        // Its value is there only while it runs: switched on is not enough, it can have stopped after errors.
        boolean counts = settings.get(GemProfit.LOOT_GEMS) && values.get(GemProfit.SOURCE).isPresent();
        if (counts && Gem.parse(name).filter(gem -> gem.tier() != Gem.Tier.PERFECT).isPresent()) return;
        double each = ChestLootPrices.price(prices, name);
        if (each > 0) tracker.count("coins", count * each);
    }

    /** The stone between two chests, made smaller by the tool. Only a player who opens chests gets it on this card. */
    private void stone() {
        if (clock.millis() >= until || !tracker.count(COUNT + ChestLootPrices.STONE, 1)) return;
        earned(ChestLootPrices.STONE, 1);
        var names = names();
        if (names.add(ChestLootPrices.STONE)) tracker.setLabel(NAMES, String.join("\n", names));
        until = clock.millis() + RECENT_MILLIS;
        publish();
    }

    /** Every item ever counted on this profile, as a tracker does not list its totals. */
    private Set<String> names() {
        var names = new LinkedHashSet<String>();
        tracker.label(NAMES).ifPresent(text -> text.lines().filter(line -> !line.isBlank()).forEach(names::add));
        return names;
    }

    private void publish() {
        double worth = 0, hourly = 0, all = 0, mined = 0;
        boolean partial = false, totalPartial = false;
        var groups = new HashMap<String, double[]>();
        for (String name : names()) {
            double unit = ChestLootPrices.price(prices, name);
            double count = tracker.session(COUNT + name), ever = tracker.total(COUNT + name);
            all += ever * unit;
            totalPartial |= unit <= 0 && ever > 0;
            if (count <= 0) continue;
            worth += count * unit;
            if (name.equals(ChestLootPrices.STONE)) mined = count * unit;
            hourly += tracker.perHour(COUNT + name) * unit;
            partial |= unit <= 0;
            var sum = groups.computeIfAbsent(ChestLootPrices.group(name), ignored -> new double[3]);
            sum[0] += count;
            sum[1] += count * unit;
            if (unit <= 0) sum[2] = 1;
        }
        long opened = (long) tracker.session(CHESTS_COUNTER);
        var rows = new ArrayList<Row>();
        groups.forEach((name, sum) -> rows.add(new Row(name, (long) sum[0], Math.round(sum[1]), sum[2] == 0)));
        rows.sort(Comparator.comparingLong(Row::coins).reversed().thenComparing(Row::name));
        chests.set(opened);
        chestsPerHour.set(Math.round(tracker.perHour(CHESTS_COUNTER)));
        chestsTotal.set((long) tracker.total(CHESTS_COUNTER));
        coins.set(Math.round(worth));
        perHour.set(Math.round(hourly));
        if (opened > 0) perChest.set(Math.round((worth - mined) / opened));
        else perChest.clear();
        total.set(Math.round(all));
        recent.set(clock.millis() < until);
        card.set(new Card(List.copyOf(rows), partial, totalPartial, groups.containsKey(ChestLootPrices.PARTS)));
        parts();
    }

    private void parts() {
        var missing = parts.missing(values.get(SackStock.STOCK));
        partsOut.set((long) NucleusCosts.PARTS.size() - missing.size());
        partsMissing.set(String.join(", ", missing));
    }

    static Element content(ValueReader values) {
        long opened = values.get(CHESTS).orElse(0L);
        boolean expanded = values.get(HudWidget.EXPANDED).orElse(false);
        long ever = values.get(CHESTS_TOTAL).orElse(0L);
        if (opened == 0 && !(expanded && ever > 0)) return Element.EMPTY;
        var card = values.get(CARD).orElse(new Card(List.of(), false, false, false));
        var rows = new ArrayList<Element>();
        if (opened > 0) {
            long coins = values.get(COINS).orElse(0L);
            // Chests that only gave powder are not worth "0".
            if (coins > 0 || card.partial()) rate(rows, "Loot", worth(coins, card.partial()), values.get(PER_HOUR).orElse(0L));
            rate(rows, "Chests", MiningTab.grouped(opened), values.get(CHESTS_PER_HOUR).orElse(0L));
            values.get(PER_CHEST).filter(n -> n > 0).ifPresent(n ->
                    rows.add(Ui.keyRow("Per chest", worth(n, card.partial()))));
            int most = expanded ? ALL : TOP;
            for (Row row : card.rows().subList(0, Math.min(most, card.rows().size()))) {
                rows.add(Ui.row(row.name() + " ×" + compact(row.count()), row.worth()));
            }
            if (expanded && card.rows().size() > ALL) rows.add(Ui.hint("+" + (card.rows().size() - ALL) + " more"));
        }
        if (card.partsFound() || expanded) parts(values, rows, expanded);
        if (expanded && ever > opened) {
            rows.add(Ui.row("All time", worth(values.get(TOTAL).orElse(0L), card.totalPartial())
                    + " · " + MiningTab.grouped(ever) + " " + Plural.of(ever, "chest")));
        }
        return Ui.card(Ui.header("Chest loot"), rows);
    }

    private static void parts(ValueReader values, List<Element> rows, boolean expanded) {
        long have = values.get(PARTS).orElse(0L);
        if (have == 0) return;
        rows.add(Ui.row("Robot parts", have + "/6", have == 6 ? Tone.SUCCESS : Tone.NEUTRAL));
        String missing = values.get(PARTS_MISSING).orElse("");
        if (!missing.isEmpty() && (expanded || have >= 4)) {
            for (String name : missing.split(", ")) rows.add(Ui.hint("Missing " + name));
        }
    }

    private static void rate(List<Element> rows, String name, String amount, long hourly) {
        rows.add(Ui.row(name, Span.of(amount, ThemeTokens.TEXT),
                Span.of(Ui.perHour(hourly, compact(hourly)), ThemeTokens.HUD_LABEL)));
    }

    private static String worth(long coins, boolean partial) {
        return CorpseLedger.amount(coins, partial).replace("+", "");
    }
}
