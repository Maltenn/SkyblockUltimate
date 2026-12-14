package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Farming rate (#120): from the held farming tool's crop counter ({@code mined_crops}), crops per
 * second and per hour over the last {@link #WINDOW}, and coins per hour at the better of the NPC
 * and the Bazaar price of that crop. Shown as a line in the Garden panel while you farm; it goes
 * away {@link #IDLE} after the counter stops. Publishes {@code garden.crop}, {@code garden.crops_per_second}
 * (tenths, so {@code 214} is 21.4), {@code garden.crops_per_hour}, {@code garden.coins_per_hour}.
 */
@RegisterFeature(id = "garden.farming", islands = {"garden"})
public final class FarmingRate implements Feature {
    public static final ValueKey<String> CROP = ValueKey.of("garden.crop", String.class);
    public static final ValueKey<Long> PER_SECOND_TENTHS = ValueKey.of("garden.crops_per_second", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.crops_per_hour", Long.class);
    public static final ValueKey<Long> COINS_PER_HOUR = ValueKey.of("garden.coins_per_hour", Long.class);

    static final Duration WINDOW = Duration.ofSeconds(30);
    static final Duration IDLE = Duration.ofSeconds(20);
    static final String COUNTER = "mined_crops";

    /** A crop: its name and the id its drop is priced under. */
    record Crop(String name, String itemId) {
    }

    /** Tool id prefixes to crops. Unverified ids, from the wiki. */
    static final Map<String, Crop> TOOLS = Map.ofEntries(
            Map.entry("THEORETICAL_HOE_WHEAT", new Crop("Wheat", "WHEAT")),
            Map.entry("THEORETICAL_HOE_CARROT", new Crop("Carrot", "CARROT_ITEM")),
            Map.entry("THEORETICAL_HOE_POTATO", new Crop("Potato", "POTATO_ITEM")),
            Map.entry("THEORETICAL_HOE_CANE", new Crop("Sugar Cane", "SUGAR_CANE")),
            Map.entry("THEORETICAL_HOE_WARTS", new Crop("Nether Wart", "NETHER_STALK")),
            Map.entry("MELON_DICER", new Crop("Melon", "MELON")),
            Map.entry("PUMPKIN_DICER", new Crop("Pumpkin", "PUMPKIN")),
            Map.entry("CACTUS_KNIFE", new Crop("Cactus", "CACTUS")),
            Map.entry("COCO_CHOPPER", new Crop("Cocoa Beans", "INK_SACK:3")),
            Map.entry("FUNGI_CUTTER", new Crop("Mushroom", "RED_MUSHROOM")));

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
        samples.clear();
        crop = Optional.empty();
        lastChange = null;

        Runnable publish = () -> {
            Instant now = clock.instant();
            if (crop.isEmpty() || lastChange == null || Duration.between(lastChange, now).compareTo(IDLE) > 0) {
                cropValue.clear();
                perSecond.clear();
                perHour.clear();
                coins.clear();
                return;
            }
            double rate = rate(now);
            cropValue.set(crop.get().name());
            perSecond.set(Math.round(rate * 10));
            perHour.set(Math.round(rate * 3600));
            OptionalDouble price = bestPrice(prices, crop.get().itemId());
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

    /** The better of selling to an NPC and instant-selling on the Bazaar. */
    static OptionalDouble bestPrice(Prices prices, String itemId) {
        OptionalDouble npc = prices.npcSell(itemId);
        OptionalDouble bazaar = prices.bazaarSell(itemId);
        if (npc.isEmpty()) {
            return bazaar;
        }
        return bazaar.isPresent() && bazaar.getAsDouble() > npc.getAsDouble() ? bazaar : npc;
    }
}
