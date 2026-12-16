package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Farming rate (#120): from the held farming tool's crop counter ({@code mined_crops}), crops per
 * second and per hour over the last {@link #WINDOW}, and the profit per hour at the price the
 * player picked ({@link #PRICE_SOURCE}: Bazaar insta-sell, Bazaar sell order or NPC; round 5, a
 * click on the Garden card in the open chat cycles it). Shown as a line in the Garden panel while you farm; it goes
 * away {@link #IDLE} after the counter stops. Publishes {@code garden.crop}, {@code garden.crops_per_second}
 * (tenths, so {@code 214} is 21.4), {@code garden.crops_per_hour}, {@code garden.coins_per_hour}.
 */
@RegisterFeature(id = "garden.farming", islands = {"garden"})
public final class FarmingRate implements Feature {
    public static final ValueKey<String> CROP = ValueKey.of("garden.crop", String.class);
    public static final ValueKey<Long> PER_SECOND_TENTHS = ValueKey.of("garden.crops_per_second", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.crops_per_hour", Long.class);
    public static final ValueKey<Long> COINS_PER_HOUR = ValueKey.of("garden.coins_per_hour", Long.class);
    /** The crop's icon, a vanilla item id ({@code wheat}), for the card's symbol (round 5). */
    public static final ValueKey<String> CROP_ICON = ValueKey.of("garden.crop_icon", String.class);
    /** The price source the profit counts at now: a value of {@link #PRICE_SOURCE}. */
    public static final ValueKey<String> SOURCE = ValueKey.of("garden.price_source", String.class);

    /** The price sources in the order a click cycles them. */
    public static final List<String> SOURCES = List.of("insta_sell", "sell_order", "npc");
    /**
     * What the profit counts a crop at: Bazaar insta-sell (what selling now gives, the default),
     * Bazaar sell order (the lowest sell offer, what a patient order fetches) or the NPC price.
     */
    public static final Setting<String> PRICE_SOURCE = Setting.choice("garden.farming.price_source",
            SOURCES.getFirst(), SOURCES.toArray(String[]::new));

    static final Duration WINDOW = Duration.ofSeconds(30);
    static final Duration IDLE = Duration.ofSeconds(20);
    static final String COUNTER = "mined_crops";

    /** A crop: its name, the id its drop is priced under and the vanilla item drawn as its symbol. */
    record Crop(String name, String itemId, String icon) {
    }

    /** Tool id prefixes to crops. Unverified ids, from the wiki. */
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
            Map.entry("FUNGI_CUTTER", new Crop("Mushroom", "RED_MUSHROOM", "red_mushroom")));

    private record Sample(Instant at, long counter) {
    }

    private final Deque<Sample> samples = new ArrayDeque<>();
    private Optional<Crop> crop = Optional.empty();
    private Instant lastChange;

    @Override
    public void activate(FeatureContext context) {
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
        samples.clear();
        crop = Optional.empty();
        lastChange = null;

        Runnable publish = () -> {
            Instant now = clock.instant();
            if (crop.isEmpty() || lastChange == null || Duration.between(lastChange, now).compareTo(IDLE) > 0) {
                cropValue.clear();
                icon.clear();
                perSecond.clear();
                perHour.clear();
                coins.clear();
                return;
            }
            double rate = rate(now);
            String chosen = settings.get(PRICE_SOURCE);
            cropValue.set(crop.get().name());
            icon.set(crop.get().icon());
            perSecond.set(Math.round(rate * 10));
            perHour.set(Math.round(rate * 3600));
            OptionalDouble price = price(prices, crop.get().itemId(), chosen);
            if (price.isPresent()) {
                coins.set(Math.round(rate * 3600 * price.getAsDouble()));
            } else {
                coins.clear();
            }
        };
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> {
            onHeld(held, clock.instant());
            publish.run();
        }));
        context.scheduler().every(20, publish);
        // The source is published on its own, so the card's strip shows it even between crops.
        source.set(settings.get(PRICE_SOURCE));
        context.own(settings.onChange(PRICE_SOURCE, value -> {
            source.set(value);
            publish.run();
        }));
    }

    void onHeld(Optional<SkyblockItem> held, Instant now) {
        Optional<Crop> next = held.flatMap(FarmingRate::crop);
        Optional<Number> counter = held.flatMap(i -> i.number(COUNTER));
        if (next.isEmpty() || counter.isEmpty()) {
            return; // switching away keeps the rate until it goes idle
        }
        if (!next.equals(crop)) {
            samples.clear();
            crop = next;
        }
        long value = counter.get().longValue();
        if (!samples.isEmpty() && samples.peekLast().counter() == value) {
            return;
        }
        if (!samples.isEmpty() && value < samples.peekLast().counter()) {
            samples.clear(); // another tool of the same crop
        }
        if (!samples.isEmpty()) {
            lastChange = now;
        }
        samples.addLast(new Sample(now, value));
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
        return TOOLS.entrySet().stream().filter(e -> tool.id().startsWith(e.getKey())).map(Map.Entry::getValue).findFirst();
    }

    /**
     * One crop's price at a source: {@code insta_sell} the Bazaar instant-sell price, {@code
     * sell_order} the lowest sell offer (the Bazaar's instant-buy price, what an order at the top
     * fetches), {@code npc} the NPC price. A Bazaar price that is missing falls back to the NPC one.
     */
    static OptionalDouble price(Prices prices, String itemId, String source) {
        OptionalDouble bazaar = switch (source) {
            case "npc" -> OptionalDouble.empty();
            case "sell_order" -> prices.bazaarBuy(itemId);
            default -> prices.bazaarSell(itemId);
        };
        return bazaar.isPresent() ? bazaar : prices.npcSell(itemId);
    }

    /** The source after {@code current} in {@link #SOURCES}, for a click on the card. */
    public static String next(String current) {
        int at = SOURCES.indexOf(current);
        return SOURCES.get((at + 1) % SOURCES.size());
    }
}
