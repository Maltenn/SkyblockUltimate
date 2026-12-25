package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Adapts already netted game events and the shared chat catalogue to the farming counter. */
final class IncomeReadings {
    private static final Kept<Map<String, FarmIncome.Harvest>> HARVESTS = new Kept<>(HashMap::new);
    private final Prices prices;
    private final Settings settings;
    private final Values values;
    private final InstantSource clock;
    private final SkyblockState state;
    private final Tracker tracker;
    private final ValuePublisher<Long> total;
    private final ValuePublisher<Long> replanting;
    private final ValuePublisher<Long> bonus;
    private final ValuePublisher<Long> mushrooms;
    private final ValuePublisher<Long> seeds;
    private final ValuePublisher<Long> rare;
    private final ValuePublisher<Boolean> estimated;
    private final ValuePublisher<FarmIncome.Split> split;
    private final PetHistory history;
    private FarmIncome income;
    private String profile;
    private PetReading pet;
    /** Broken blocks per crop on the counter while farming, for the pauses of this crop. */
    private double blockShare;

    IncomeReadings(FeatureContext context) {
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        state = context.service(SkyblockState.class);
        history = context.service(PetHistory.class);
        tracker = context.service(Trackers.class).tracker(Id.of("garden.income"));
        total = context.own(values.publish(FarmingRate.INCOME));
        replanting = context.own(values.publish(FarmingRate.REPLANTING));
        bonus = context.own(values.publish(FarmingRate.INCOME_BOUNTIFUL));
        mushrooms = context.own(values.publish(FarmingRate.INCOME_MOOSHROOM));
        seeds = context.own(values.publish(FarmingRate.INCOME_SEEDS));
        rare = context.own(values.publish(FarmingRate.INCOME_RARE));
        estimated = context.own(values.publish(FarmingRate.ESTIMATED));
        split = context.own(values.publish(FarmingRate.SPLIT));
        HARVESTS.open(context);
    }

    FarmIncome open() {
        income = new FarmIncome(HARVESTS.of(values));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> {
            if (profile != null && !profile.equals(id)) pet = null;
            profile = id;
        });
        // The tab names the pet when its lines change, often before the profile is known and maybe not again.
        if (pet == null) Profiles.key(values).flatMap(history::last).ifPresent(p -> income.pet(p, clock.millis()));
        else income.pet(pet, clock.millis());
        return income;
    }

    void listen(FeatureContext context, Runnable publish) {
        for (var option : List.of(FarmingRate.BOUNTIFUL, FarmingRate.MOOSHROOM, FarmingRate.SEEDS, FarmingRate.RARE_CROPS)) {
            context.own(settings.onChange(option, ignored -> publish.run()));
        }
        context.on(PetReading.class, reading -> {
            // A late farewell to the pet before does not dismiss the one that followed it.
            if (pet == null || !reading.dismissed() || reading.name().isEmpty() || reading.name().equals(pet.name())) {
                pet = reading;
            }
            income.pet(reading, clock.millis());
            publish.run();
        });
        context.on(PurseChanged.class, p -> income.purse(p.difference(), state.menu().isPresent()
                || !values.get(SkyblockValues.MENU).orElse("").isEmpty(), clock.millis()));
        context.on(ItemGained.class, i -> income.inventory(i.id(), i.count(), clock.millis()));
        context.on(ItemLost.class, i -> income.removed(i.id(), i.count()));
        context.on(InventoryShifted.class, shift -> shift.net().forEach((id, delta) -> income.removed(id, -delta)));
        context.on(ChatReceived.class, this::sack);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RareCropPatterns.CROP, line -> {
            if (line.group("donated") == null) {
                income.rare(line.group("item").strip(), clock.millis());
                publish.run();
            }
        }));
        context.own(chat.on(context.featureId(), PestLootPatterns.LOOT, line -> {
            income.pest(clock.millis());
            exclude(line);
        }));
        context.own(chat.on(context.featureId(), PestLootPatterns.RARE, this::exclude));
        context.own(chat.on(context.featureId(), FarmEventPatterns.DROP, this::exclude));
    }

    private void exclude(TextMatch line) {
        prices.idForName(line.group("item")).ifPresent(id ->
                income.exclude(id, line.group("amount") == null ? 1 : line.number("amount"), clock.millis()));
    }

    private void sack(ChatReceived event) {
        if (!event.text().contains(SackPatterns.SUMMARY.anchor().orElseThrow())) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(event.text());
        if (!summary.matches()) return;
        var net = new EnumMap<FarmIncome.Drop, Long>(FarmIncome.Drop.class);
        for (String part : event.hover()) {
            for (String line : part.lines().toList()) {
                var row = state.compiled(SackPatterns.ROW).matcher(line);
                if (!row.matches()) continue;
                String id = prices.idForName(row.group("item")).orElse("");
                var drop = FarmIncome.Drop.of(id);
                if (drop == null) continue;
                long delta = Long.parseLong(row.group("delta").replace(",", ""));
                net.merge(drop, FarmIncome.Drop.units(id, delta), Long::sum);
            }
        }
        income.sack(net, Long.parseLong(summary.group("seconds")), clock.millis());
    }

    double cowPerHour() {
        return income.cowPerHour();
    }

    void clear() {
        blockShare = 0;
        total.clear();
        replanting.clear();
        bonus.clear();
        mushrooms.clear();
        seeds.clear();
        rare.clear();
        estimated.clear();
        split.clear();
    }

    FarmIncome.Split publish(long now, long first, double hourly, double unitPrice, String crop, String source,
                             boolean harvesting) {
        double bps = values.get(BlocksPerSecond.CROP).orElse(crop).equals(crop)
                ? values.get(BlocksPerSecond.BPS).orElse(0.0) : 0;
        // Blocks/s fades within seconds of a pause, the crop rate over 20. Without the same pace for
        // both, the planting cost would vanish and the profit rise while nothing is farmed.
        if (harvesting && bps > 0 && hourly > 0) blockShare = bps / hourly;
        else if (blockShare > 0) bps = blockShare * hourly;
        var options = new FarmIncome.Options(settings.get(FarmingRate.BOUNTIFUL), settings.get(FarmingRate.MOOSHROOM),
                settings.get(FarmingRate.SEEDS), settings.get(FarmingRate.RARE_CROPS));
        var result = income.quote(now, first, hourly, unitPrice, crop, bps, prices, source, options);
        replanting.set(result.replanting());
        if (result.total() > 0) total.set(result.total());
        else total.clear();
        bonus.set(result.bountiful().coins());
        mushrooms.set(result.mooshroom().coins());
        seeds.set(result.seeds().coins());
        rare.set(result.rare().coins());
        estimated.set(result.estimated());
        split.set(result);
        if (harvesting && values.get(SkyblockValues.PROFILE_ID).isPresent()) {
            // Keep the last working pace, never the tail as the card fades out.
            tracker.setLabel(CropBlocks.key(crop), source + " " + encode(result.crop()) + " " + encode(result.bountiful())
                    + " " + encode(result.mooshroom()) + " " + encode(result.seeds()) + " " + encode(result.rare())
                    + " " + result.replanting() + "\n" + String.join("\n", result.missing()));
        }
        return result;
    }

    private static long encode(FarmIncome.Part part) {
        return part.estimated() ? -part.coins() : part.coins();
    }

    static Optional<FarmIncome.Split> last(Tracker tracker, String crop, String source) {
        var lines = tracker.label(CropBlocks.key(crop)).orElse("").lines().toList();
        if (lines.isEmpty()) return Optional.empty();
        String[] fields = lines.getFirst().split(" ");
        if ((fields.length != 6 && fields.length != 7) || !fields[0].equals(source)) return Optional.empty();
        long cost = fields.length == 6 ? 0 : SavedNumbers.whole(fields[6]).orElse(-1L);
        if (cost < 0) return Optional.empty();
        var parts = new FarmIncome.Part[5];
        for (int i = 0; i < parts.length; i++) {
            Long coins = SavedNumbers.whole(fields[i + 1]).orElse(null);
            if (coins == null || coins == Long.MIN_VALUE) return Optional.empty();
            parts[i] = new FarmIncome.Part(Math.abs(coins), coins < 0);
        }
        return Optional.of(new FarmIncome.Split(parts[0], parts[1], parts[2], parts[3], parts[4], cost,
                lines.subList(1, lines.size())));
    }
}
