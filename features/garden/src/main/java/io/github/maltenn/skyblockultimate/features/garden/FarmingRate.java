package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Farming rate (#120): from the held farming tool's counter
 * ({@code farmed_cultivating} or {@code mined_crops}), crops per
 * second and per hour over the last {@link #WINDOW}, and the profit per hour at the price the
 * player picked ({@link #PRICE_SOURCE}: automatic, Bazaar insta-sell, Bazaar sell order or NPC; round 5, a
 * click on the Garden card in the open chat cycles it). Shown as a line in the Garden panel while you farm; it goes
 * away {@link #IDLE} after the counter stops. Publishes {@code garden.crop}, {@code garden.crops_per_second}
 * (tenths, so {@code 214} is 21.4), {@code garden.crops_per_hour}, {@code garden.coins_per_hour}.
 */
@RegisterFeature(id = "garden.farming", islands = {"garden"}, ownOnly = true)
public final class FarmingRate implements Feature {
    public static final ValueKey<String> CROP = ValueKey.of("garden.crop", String.class);
    public static final ValueKey<Long> PER_SECOND_TENTHS = ValueKey.of("garden.crops_per_second", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.crops_per_hour", Long.class);
    public static final ValueKey<Long> COINS_PER_HOUR = ValueKey.of("garden.coins_per_hour", Long.class);
    public static final ValueKey<Long> INCOME = ValueKey.of("garden.income_per_hour", Long.class);
    public static final ValueKey<Long> REPLANTING = ValueKey.of("garden.income_replanting", Long.class);
    public static final ValueKey<Long> INCOME_BOUNTIFUL = ValueKey.of("garden.income_bountiful", Long.class);
    public static final ValueKey<Long> INCOME_MOOSHROOM = ValueKey.of("garden.income_mooshroom", Long.class);
    public static final ValueKey<Long> INCOME_SEEDS = ValueKey.of("garden.income_seeds", Long.class);
    public static final ValueKey<Long> INCOME_RARE = ValueKey.of("garden.income_rare_crops", Long.class);
    public static final ValueKey<Boolean> ESTIMATED = ValueKey.of("garden.income_estimated", Boolean.class);
    static final ValueKey<FarmIncome.Split> SPLIT = ValueKey.of("garden.income_split", FarmIncome.Split.class);
    public static final Setting<Boolean> BOUNTIFUL = Setting.toggle("garden.farming.bountiful", true);
    public static final Setting<Boolean> MOOSHROOM = Setting.toggle("garden.farming.mooshroom", true);
    public static final Setting<Boolean> SEEDS = Setting.toggle("garden.farming.seeds", true);
    public static final Setting<Boolean> RARE_CROPS = Setting.toggle("garden.farming.rare_crops", true);
    /** The crop's icon, a vanilla item id ({@code wheat}), for the card's symbol (round 5). */
    public static final ValueKey<String> CROP_ICON = ValueKey.of("garden.crop_icon", String.class);
    /** The price source the profit counts at now, one of {@link #SOURCES}: never {@code auto}. */
    public static final ValueKey<String> SOURCE = ValueKey.of("garden.price_source", String.class);

    private static final String AUTO = "auto";
    /** The price sources in the order a click cycles them. */
    public static final List<String> SOURCES = List.of("insta_sell", "sell_order", "npc");
    /**
     * What the profit counts a crop at: Bazaar insta-sell (what selling now gives), Bazaar sell
     * order (the lowest sell offer, what a patient order fetches) or the NPC price. The default
     * {@code auto} is insta-sell, and NPC where the shared item values are (Ironman, Stranded, Bingo).
     */
    public static final Setting<String> PRICE_SOURCE = Setting.choice("garden.farming.price_source",
            AUTO, AUTO, "insta_sell", "sell_order", "npc");

    static final ValueKey<Long> TIER = ValueKey.of("garden.milestone.tier", Long.class);
    static final ValueKey<Double> PERCENT = ValueKey.of("garden.milestone.percent", Double.class);
    static final ValueKey<Long> ETA = ValueKey.of("garden.milestone.eta", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("garden.milestone.remaining", Long.class);
    static final ValueKey<Long> MUSHROOM_TIER = ValueKey.of("garden.milestone.mushroom_tier", Long.class);
    static final ValueKey<Long> MUSHROOM_ETA = ValueKey.of("garden.milestone.mushroom_eta", Long.class);
    static final ValueKey<String> BEST = ValueKey.of("garden.milestone.best", String.class);

    /** The menu alone shows the mushroom count, so what came in since must outlive a warp. */
    private static final Kept<CowMilestone> COWS = new Kept<>(CowMilestone::new);

    static final Duration WINDOW = Duration.ofSeconds(30);
    static final Duration IDLE = Duration.ofSeconds(20);
    /** Farming this long without a pause is a pace worth saving. */
    private static final Duration STEADY = Duration.ofSeconds(10);
    static final String COUNTER = "mined_crops";

    /** A crop: its name, the id its drop is priced under and the vanilla item drawn as its symbol. */
    record Crop(String name, String itemId, String icon) {
    }

    /** Tool id prefixes to crops. Source: SkyHanni CropType.kt; OBSERVED */
    static final Map<String, Crop> TOOLS = Map.ofEntries(
            Map.entry("THEORETICAL_HOE_WHEAT", new Crop("Wheat", "WHEAT", "wheat")),
            Map.entry("THEORETICAL_HOE_CARROT", new Crop("Carrot", "CARROT_ITEM", "carrot")),
            Map.entry("THEORETICAL_HOE_POTATO", new Crop("Potato", "POTATO_ITEM", "potato")),
            Map.entry("THEORETICAL_HOE_CANE", new Crop("Sugar Cane", "SUGAR_CANE", "sugar_cane")),
            Map.entry("THEORETICAL_HOE_WARTS", new Crop("Nether Wart", "NETHER_STALK", "nether_wart")),
            Map.entry("MELON_DICER", new Crop("Melon", "MELON", "melon_slice")),
            Map.entry("PUMPKIN_DICER", new Crop("Pumpkin", "PUMPKIN", "pumpkin")),
            Map.entry("CACTUS_KNIFE", new Crop("Cactus", "CACTUS", "cactus")),
            Map.entry("COCO_CHOPPER", new Crop("Cocoa Beans", "INK_SACK:3", "cocoa_beans")),
            Map.entry("THEORETICAL_HOE_SUNFLOWER", new Crop("Sunflower", "DOUBLE_PLANT", "sunflower")),
            Map.entry("THEORETICAL_HOE_WILD_ROSE", new Crop("Wild Rose", "WILD_ROSE", "rose_bush")),
            Map.entry("FUNGI_CUTTER", new Crop("Mushroom", "RED_MUSHROOM", "red_mushroom")));

    private static final List<Map.Entry<String, Crop>> PREFIXES = List.copyOf(TOOLS.entrySet());

    private record Sample(Instant at, long counter) {
    }

    private final Deque<Sample> samples = new ArrayDeque<>();
    private Optional<Crop> crop = Optional.empty();
    private Instant lastChange;
    /** Crops harvested since the last time their coins were counted. */
    private long uncounted;
    /** First harvest since the last pause: one stray crop says nothing about a crop's pace. */
    private Instant runStart;
    private String tool;
    private final Map<String, Optional<SlotDecoration>> icons = new HashMap<>();
    private Pattern iconPattern;
    private FarmIncome income = new FarmIncome(new java.util.HashMap<>());

    private void reset() {
        samples.clear();
        crop = Optional.empty();
        lastChange = runStart = null;
        tool = null;
        uncounted = 0;
    }

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.FARMING.join(context);
        SlotOverlays overlays = context.service(SlotOverlays.class);
        context.own(overlays.addIcons(context.featureId(), (name, lore, menu) -> icon(name, menu)));
        context.own(overlays.add(context.featureId(), (item, menu) ->
                menu.flatMap(m -> icon(item.name(), m))));
    }

    /** Everything but the marks in the Crop Milestones menu, for every feature that needs the crop or its rate. */
    void read(FeatureContext context) {
        Values values = context.service(Values.class);
        Prices prices = context.service(Prices.class);
        InstantSource clock = context.service(InstantSource.class);
        ValuePublisher<String> cropValue = context.own(values.publish(CROP));
        ValuePublisher<Long> perSecond = context.own(values.publish(PER_SECOND_TENTHS));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> coins = context.own(values.publish(COINS_PER_HOUR));
        ValuePublisher<String> icon = context.own(values.publish(CROP_ICON));
        ValuePublisher<String> source = context.own(values.publish(SOURCE));
        Settings settings = context.service(Settings.class);
        reset();
        var milestones = new CropMilestones(context.service(Trackers.class).tracker(Id.of("garden.milestones")),
                context.service(Triggers.class));
        var tier = context.own(values.publish(TIER));
        var percent = context.own(values.publish(PERCENT));
        var eta = context.own(values.publish(ETA));
        var left = context.own(values.publish(LEFT));
        var best = context.own(values.publish(BEST));
        var mushroomTier = context.own(values.publish(MUSHROOM_TIER));
        var mushroomEta = context.own(values.publish(MUSHROOM_ETA));
        COWS.open(context);
        milestones.profile(values.get(SkyblockValues.PROFILE_ID).isPresent());
        var readings = new IncomeReadings(context);
        var earned = context.service(Trackers.class).tracker(Id.of("garden.income"));
        income = readings.open();

        Instant[] counted = {Instant.EPOCH};
        Runnable publish = () -> {
            Instant now = clock.instant();
            String hint = milestones.best(CropPace.of(values, milestones.rates()));
            if (hint.isEmpty()) {
                best.clear();
            } else {
                best.set(hint);
            }
            boolean active = lastChange != null && Duration.between(lastChange, now).compareTo(IDLE) < 0;
            double rate = active ? rate(now) : 0;
            long hourly = Math.round(rate * 3600);
            crop.filter(c -> active).flatMap(c -> milestones.progress(c.name())).ifPresentOrElse(p -> {
                tier.set((long) p.tier());
                percent.set(p.percent());
                left.set(p.remaining());
                if (hourly > 0 && p.remaining() > 0) {
                    eta.set(p.seconds(hourly));
                } else {
                    eta.clear();
                }
            }, () -> {
                tier.clear();
                percent.clear();
                eta.clear();
                left.clear();
            });
            if (crop.isEmpty() || !active) {
                cropValue.clear();
                icon.clear();
                perSecond.clear();
                perHour.clear();
                coins.clear();
                readings.clear();
                mushroomTier.clear();
                mushroomEta.clear();
                COWS.of(values).read(milestones.count("Mushroom"), 0, now.toEpochMilli());
                return;
            }
            String chosen = source(settings, prices);
            cropValue.set(crop.get().name());
            icon.set(crop.get().icon());
            perSecond.set(Math.round(rate * 10));
            perHour.set(hourly);
            OptionalDouble price = price(prices, crop.get().itemId(), chosen);
            var result = readings.publish(now.toEpochMilli(), samples.getFirst().at().toEpochMilli(), rate * 3600,
                    price.orElse(-1), crop.get().name(), chosen, Duration.between(lastChange, now).toMillis() < 1000 && tool != null);
            // Once a second at most, at what a crop brings now with everything that comes beside it.
            if (hourly > 0 && uncounted > 0 && Duration.between(counted[0], now).toMillis() >= 1000) {
                if (result.total() > 0) earned.count("coins", (double) result.total() * uncounted / (rate * 3600));
                uncounted = 0;
                counted[0] = now;
            }
            var beside = COWS.of(values).read(milestones.count("Mushroom"), readings.cowPerHour(), now.toEpochMilli());
            if (beside == null) {
                mushroomTier.clear();
                mushroomEta.clear();
            } else {
                mushroomTier.set(beside.tier());
                // Whole minutes beyond the last one: this row is no countdown.
                mushroomEta.set(beside.seconds() > 60 ? beside.seconds() / 60 * 60 : beside.seconds());
            }
            if (price.isPresent()) {
                coins.set(result.crop().coins());
            } else {
                coins.clear();
            }
        };
        readings.listen(context, publish);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reset();
            income = readings.open();
            milestones.profile(id.isPresent());
            publish.run();
        }));
        GardenTab.watch(context, "Crop Milestones", widget -> {
            widget.ifPresent(w -> w.lines().forEach(milestones::tab));
            publish.run();
        });
        Consumer<Menu> readMenu = menu -> {
            if (menu.type().equals("crop_milestones")) {
                var page = new CropMilestones.Page();
                menu.items().forEach(item -> milestones.menu(item.name(), item.lore(), page));
                publish.run();
            }
        };
        context.service(SkyblockState.class).menu().ifPresent(readMenu);
        context.on(MenuChanged.class, e -> e.menu().ifPresent(readMenu));
        onHeld(values.get(SkyblockValues.HELD_ITEM), clock.instant());
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> {
            Instant now = clock.instant();
            long delta = onHeld(held, now);
            if (delta > 0) {
                uncounted += delta;
                milestones.harvest(crop.orElseThrow().name(), delta, Math.round(rate(now) * 3600), steady(now));
            }
            publish.run();
        }));
        context.scheduler().every(20, publish);
        // The source is published on its own, so the card's strip shows it even between crops.
        Runnable follow = () -> {
            source.set(source(settings, prices));
            publish.run();
        };
        source.set(source(settings, prices));
        context.own(settings.onChange(PRICE_SOURCE, ignored -> follow.run()));
        context.on(PricesUpdated.class, event -> {
            if (event.source() == PricesUpdated.Source.VALUATION) follow.run();
        });
    }

    /** The registry asks again after every tick; a name keeps its tier. */
    private Optional<SlotDecoration> icon(String name, Menu menu) {
        if (!menu.type().equals("crop_milestones")) return Optional.empty();
        var expression = GardenPatterns.ICON.compiled();
        if (iconPattern != expression || icons.size() >= 128) {
            iconPattern = expression;
            icons.clear();
        }
        var known = icons.get(name);
        if (known == null) {
            known = CropMilestones.icon(name, menu);
            icons.put(name, known);
        }
        return known;
    }

    long onHeld(Optional<SkyblockItem> held, Instant now) {
        Optional<Crop> next = held.flatMap(FarmingRate::crop);
        if (next.isPresent() && next.get().name().equals("Sunflower")) {
            int hour = SkyblockCalendar.at(now).hour();
            if (hour >= 18 || hour < 6) {
                next = Optional.of(new Crop("Moonflower", "MOONFLOWER", "blue_orchid"));
            }
        }
        String key = held.flatMap(i -> i.number("farmed_cultivating")).isPresent() ? "farmed_cultivating" : COUNTER;
        Optional<Number> counter = held.flatMap(i -> i.number(key));
        if (next.isEmpty() || counter.isEmpty()) {
            tool = null;
            income.reforge(false, now.toEpochMilli());
            return 0; // switching away keeps the rate until it goes idle
        }
        SkyblockItem item = held.orElseThrow();
        income.reforge(item.reforge().filter("bountiful"::equals).isPresent(), now.toEpochMilli());
        boolean replenish = item.enchantments().getOrDefault("replenish", 0) > 0;
        String identity = item.uuid().orElse(item.id()) + ":" + key + ":" + replenish;
        if (!next.equals(crop) || !identity.equals(tool)) {
            reset();
            tool = identity;
            crop = next;
        }
        long value = counter.get().longValue();
        if (!samples.isEmpty() && samples.peekLast().counter() == value) {
            return 0;
        }
        if (!samples.isEmpty() && value < samples.peekLast().counter()) {
            lastChange = runStart = null;
            samples.clear(); // another tool of the same crop
        }
        if (samples.isEmpty()) {
            income.tool(next.orElseThrow().name(), now.toEpochMilli(), replenish);
        } else {
            Sample last = samples.getLast();
            income.harvest(last.at().toEpochMilli(), now.toEpochMilli());
            if (Duration.between(last.at(), now).compareTo(IDLE) >= 0) {
                // The pause is over: it must not count as slow farming.
                samples.clear();
                samples.addLast(new Sample(now.minusSeconds(1), last.counter()));
                runStart = now;
            }
            if (runStart == null) runStart = now;
            lastChange = now;
        }
        long delta = samples.isEmpty() ? 0 : value - samples.peekLast().counter();
        samples.addLast(new Sample(now, value));
        return delta;
    }

    private boolean steady(Instant now) {
        return runStart != null && Duration.between(runStart, now).compareTo(STEADY) >= 0;
    }

    /** Crops per second over the window, counted from the first sample in it. */
    double rate(Instant now) {
        while (samples.size() > 2 && Duration.between(samples.peekFirst().at(), now).compareTo(WINDOW) > 0) {
            samples.removeFirst();
        }
        if (samples.size() < 2) {
            return 0;
        }
        Sample first = samples.peekFirst();
        Sample last = samples.peekLast();
        double seconds = Math.max(1, Duration.between(first.at(), now).toMillis() / 1000.0);
        return (last.counter() - first.counter()) / seconds;
    }

    static Optional<Crop> crop(SkyblockItem tool) {
        return crop(tool.id());
    }

    static Optional<Crop> crop(String tool) {
        for (int i = 0; i < PREFIXES.size(); i++) {
            var entry = PREFIXES.get(i);
            if (tool.startsWith(entry.getKey())) return Optional.of(entry.getValue());
        }
        return Optional.empty();
    }

    /** Nobody sells a harvest raw: 160 of a crop make one of these, and only that has a real market. */
    private static final Map<String, String> ENCHANTED = Map.ofEntries(Map.entry("WHEAT", "ENCHANTED_WHEAT"),
            Map.entry("SEEDS", "ENCHANTED_SEEDS"), Map.entry("CARROT_ITEM", "ENCHANTED_CARROT"),
            Map.entry("POTATO_ITEM", "ENCHANTED_POTATO"), Map.entry("PUMPKIN", "ENCHANTED_PUMPKIN"),
            Map.entry("MELON", "ENCHANTED_MELON"), Map.entry("SUGAR_CANE", "ENCHANTED_SUGAR"),
            Map.entry("CACTUS", "ENCHANTED_CACTUS_GREEN"), Map.entry("INK_SACK:3", "ENCHANTED_COCOA"),
            Map.entry("NETHER_STALK", "ENCHANTED_NETHER_STALK"), Map.entry("RED_MUSHROOM", "ENCHANTED_RED_MUSHROOM"),
            Map.entry("BROWN_MUSHROOM", "ENCHANTED_BROWN_MUSHROOM"), Map.entry("DOUBLE_PLANT", "ENCHANTED_SUNFLOWER"),
            Map.entry("MOONFLOWER", "ENCHANTED_MOONFLOWER"), Map.entry("WILD_ROSE", "ENCHANTED_WILD_ROSE"));
    private static final int COMPACTED = 160;

    /**
     * What one of an item brings at a source, before the Bazaar tax: {@code insta_sell} the Bazaar instant-sell
     * price, {@code sell_order} the lowest sell offer (the Bazaar's instant-buy price, what an order at the top
     * fetches), {@code npc} the NPC price. A crop counts as the enchanted item it is compacted to, and nothing
     * counts less than an NPC pays. A raw crop's offer stands far above what anybody pays for a harvest, so it only
     * counts while the enchanted one is unknown.
     * What nobody buys is unknown, never 0. Pass {@link #source}, not the setting.
     */
    static OptionalDouble price(Prices prices, String itemId, String source) {
        String enchanted = ENCHANTED.get(itemId);
        double best = Math.max(prices.npcSell(itemId).orElse(0),
                enchanted == null ? 0 : prices.npcSell(enchanted).orElse(0) / COMPACTED);
        if (!source.equals("npc")) {
            boolean offer = source.equals("sell_order");
            double compacted = enchanted == null ? 0
                    : (offer ? prices.bazaarBuy(enchanted) : prices.bazaarSell(enchanted)).orElse(0) / COMPACTED;
            best = Math.max(best, Math.max(compacted, prices.bazaarSell(itemId).orElse(0)));
            if (offer && compacted <= 0) best = Math.max(best, prices.bazaarBuy(itemId).orElse(0));
        }
        return best > 0 ? OptionalDouble.of(best) : OptionalDouble.empty();
    }

    private static String automatic(Prices prices) {
        return prices.valuation() == Valuation.NPC ? "npc" : "insta_sell";
    }

    /** The source that counts now, one of {@link #SOURCES}: the player's choice, else the profile's. */
    static String source(Settings settings, Prices prices) {
        String chosen = settings.get(PRICE_SOURCE);
        return chosen.equals(AUTO) ? automatic(prices) : chosen;
    }

    /** Whether only what an NPC pays counts: this profile cannot trade and no market source was chosen. */
    static boolean npcOnly(Settings settings, Prices prices) {
        return prices.valuation() == Valuation.NPC && source(settings, prices).equals("npc");
    }

    /** What a click on the card sets: the next source, or automatic again where that is the same one. */
    static String clicked(Settings settings, Prices prices) {
        String next = next(source(settings, prices));
        return next.equals(automatic(prices)) ? AUTO : next;
    }

    /** The source after {@code current} in {@link #SOURCES}, for a click on the card. */
    public static String next(String current) {
        int at = SOURCES.indexOf(current);
        return SOURCES.get((at + 1) % SOURCES.size());
    }
}
