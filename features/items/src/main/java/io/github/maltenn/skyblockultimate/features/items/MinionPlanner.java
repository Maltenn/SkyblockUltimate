package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.link.Links;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** {@code /sbu minions}: every minion with its best tier, fuel and upgrades for this player. Nothing shows by itself. */
@RegisterFeature(id = "items.minion_planner")
public final class MinionPlanner implements Feature, MinionPage.Source {
    private static final String PREFIX = "items.minion_planner.";
    static final List<String> EVERY = List.of("12h", "1d", "3d", "7d", "14d");
    static final List<String> FUELS = List.of("auto", "none", "lava", "magma", "plasma");
    static final List<String> SETS = List.of("auto", "none", "compactor", "compactor_diamonds");
    public static final Setting<String> EMPTY = Setting.choice(PREFIX + "empty", "1d", EVERY.toArray(String[]::new)).main();
    public static final Setting<Long> BUDGET = Setting.wholeNumber(PREFIX + "budget", 0, 0, 100_000_000_000L).main();
    public static final Setting<String> FUEL = Setting.choice(PREFIX + "fuel", "auto", FUELS.toArray(String[]::new));
    public static final Setting<String> UPGRADES = Setting.choice(PREFIX + "upgrades", "auto", SETS.toArray(String[]::new));
    /** How long a dearer tier may take to beat a cheaper one. */
    public static final Setting<Long> PATIENCE = Setting.wholeNumber(PREFIX + "patience_days", 180, 7, 1000).more();
    /** Minion slots without the ladder, for a player whose island and crafts were never read. */
    private static final int SLOTS = 25;
    private static final int FIRST_SLOTS = 5;

    private Settings settings;
    private Values values;
    private Prices prices;
    private InstantSource clock;
    private Recipes recipes;
    private Trackers trackers;
    /** Where Minion storage remembers the minions of the player's island. */
    private Tracker placed;
    private InventoryQuery inventory;
    private Links links;
    private RankedPages pages;
    private long quotes;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        recipes = context.service(Recipes.class);
        trackers = context.service(Trackers.class);
        placed = trackers.tracker(Id.of("items.minion_storage"));
        inventory = context.service(InventoryQuery.class);
        links = context.service(Links.class);
        pages = context.service(RankedPages.class);
        for (Setting<?> setting : List.of(EMPTY, BUDGET, FUEL, UPGRADES, PATIENCE)) settings.get(setting);
        context.on(PricesUpdated.class, event -> quotes++);
        context.own(context.service(ModCommands.class).add(context.featureId(), "minions", input -> {
            configure(input);
            return pages.open(new MinionPage(this)) ? "" : "Can't open it right now";
        }));
    }

    /** {@code 3d}, {@code 20m} or both; {@code auto} goes back to the purse and the bank. */
    private void configure(String input) {
        for (String word : input.strip().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (word.isEmpty() || word.equals("budget")) continue;
            if (EVERY.contains(word)) settings.set(EMPTY, word);
            else if (word.equals("auto") || word.equals("0")) settings.set(BUDGET, 0L);
            else {
                double coins;
                try {
                    coins = AlertList.coins(word);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Type /sbu minions, /sbu minions 3d for how often you empty them (12h, 1d, "
                            + "3d, 7d or 14d), or /sbu minions 20m for a budget");
                }
                settings.set(BUDGET, (long) Math.clamp(coins, 1, 100_000_000_000L));
            }
        }
    }

    static double hours(String every) {
        double count = Double.parseDouble(every.substring(0, every.length() - 1));
        return every.endsWith("d") ? 24 * count : count;
    }

    static String fuel(String word) {
        return switch (word) {
            case "lava" -> "ENCHANTED_LAVA_BUCKET";
            case "magma" -> "MAGMA_BUCKET";
            case "plasma" -> "PLASMA_BUCKET";
            default -> word;
        };
    }

    /** What the player set, else purse and bank to two digits: a few coins more change no plan. Infinite when unknown. */
    @Override
    public double budget() {
        long set = settings.get(BUDGET);
        if (set > 0) return set;
        if (MinionCoins.npc(prices, settings.get(MinionStorage.PRICE))) return Double.POSITIVE_INFINITY;
        double coins = 0;
        boolean seen = false;
        var purse = values.get(SkyblockValues.PURSE);
        if (purse.isPresent()) {
            coins += purse.get();
            seen = true;
        }
        for (var key : List.of(SkyblockValues.BANK, SkyblockValues.PERSONAL_BANK)) {
            var bank = values.get(key);
            if (bank.isEmpty()) continue;
            try {
                coins += AlertList.coins(bank.get());
                seen = true;
            } catch (IllegalArgumentException e) {
                // "..." while the tab list loads
            }
        }
        if (!seen) return Double.POSITIVE_INFINITY;
        double step = Math.pow(10, Math.max(0, Math.floor(Math.log10(Math.max(1, coins))) - 1));
        return Math.floor(coins / step) * step;
    }

    @Override
    public Object state() {
        return Arrays.asList(quotes, recipes.version(), prices.valuation(), budget(), settings.get(EMPTY), settings.get(FUEL),
                settings.get(UPGRADES), settings.get(PATIENCE), settings.get(MinionStorage.PRICE), settings.get(MinionHelper.PRICE),
                values.get(BazaarTax.PERCENT), values.get(AuctionFees.CLAIM_PERCENT),
                System.identityHashCode(values.get(PlayerProgress.VALUE).orElse(null)), values.get(SkyblockValues.CRAFTED_MINIONS),
                System.identityHashCode(values.get(SackStock.STOCK).orElse(null)), values.get(MinionHelper.SLOTS),
                values.get(SkyblockValues.PROFILE_ID), MinionLabels.saved(placed));
    }

    @Override
    public MinionPlans plans() {
        String source = settings.get(MinionStorage.PRICE);
        boolean npc = MinionCoins.npc(prices, source);
        var costs = new MinionUpgrades(recipes, prices, npc ? MinionUpgrades.NPC_VALUE : settings.get(MinionHelper.PRICE), MinionStock.none(prices));
        return new MinionPlans(prices, source, SaleFees.of(values), costs, values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE),
                values.get(SkyblockValues.PROFILE_ID).isEmpty() ? Map.of() : MinionLabels.chests(MinionLabels.saved(placed)), new MinionPlans.Wish(hours(settings.get(EMPTY)), budget(), fuel(settings.get(FUEL)), settings.get(UPGRADES),
                        settings.get(PATIENCE)));
    }

    /** The same materials and prices as the Crafted Minions card. */
    @Override
    public MinionUpgrades crafts() {
        return new MinionUpgrades(recipes, prices, settings.get(MinionHelper.PRICE), MinionStock.of(prices,
                settings.get(MinionHelper.SACKS) ? values.get(SackStock.STOCK).orElse(null) : null, inventory));
    }

    @Override
    public CraftedMinions crafted() {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return CraftedMinions.EMPTY;
        var data = new MinionBook(trackers.tracker(Id.of("items.minion_helper"))).crafted();
        return values.get(SkyblockValues.CRAFTED_MINIONS).map(total -> data.known(total.intValue())).orElse(data);
    }

    /** Without the slots of the community shop and the like, unless the tab list has shown them all. */
    @Override
    public long slots() {
        return values.get(MinionHelper.SLOTS).or(() -> values.get(SkyblockValues.CRAFTED_MINIONS)
                .map(crafts -> (long) FIRST_SLOTS + CraftedMinions.slots(crafts.intValue()))).orElse((long) SLOTS);
    }

    @Override public Prices prices() { return prices; }
    @Override public Settings settings() { return settings; }
    @Override public Instant now() { return clock.instant(); }

    @Override
    public void wiki(String name) {
        links.confirm(WikiUrls.build(settings.get(ItemWiki.DESTINATION), settings.get(ItemWiki.CUSTOM_PAGE),
                settings.get(ItemWiki.CUSTOM_SEARCH), new WikiTitles.WikiTarget(name, name)).page());
    }
}
