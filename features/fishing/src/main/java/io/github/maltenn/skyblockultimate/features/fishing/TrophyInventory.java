package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCatalog.Fish;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.TreeMap;

final class TrophyInventory {
    private static final int KEEP_TINT = 0x55FFB347;
    private static final int SELL_TINT = 0x554DABFF;
    private static final Map<String, Variant> VARIANTS = variants();

    private record Variant(Fish fish, TrophyTier tier) {}
    private record Advice(Variant variant, int magma, OptionalDouble coins, Optional<String> keep, double sell) {}

    record Totals(long fillet, long keep, long sell, long magma, OptionalDouble coins, Map<String, Integer> bait) {}

    private final Prices prices;
    private final TrophyCollection book;
    private final Map<SkyblockItem, SlotDecoration> marks = new HashMap<>();
    private static final int SLOTS = 36;
    private final SkyblockItem[] held = new SkyblockItem[SLOTS];
    /** Which trophy fish each slot holds, null for anything else. */
    private final Variant[] variants = new Variant[SLOTS];
    private SkyblockItem hovered;
    private Variant hoveredVariant;
    private long margin;

    TrophyInventory(Prices prices, TrophyCollection book) {
        this.prices = prices;
        this.book = book;
    }

    /** Source: Skyblocker TrophySpecialEffects.java, SkyHanni FishingApi.kt; OBSERVED */
    static List<String> ids(Fish fish, TrophyTier tier) {
        return List.of(fish.idBase() + "_" + tier, fish.idBase().replace("OBFUSCATED_", "OBFUSCATED_FISH_")
                .replace("LAVAHORSE", "LAVA_HORSE") + "_" + tier);
    }

    private static Map<String, Variant> variants() {
        Map<String, Variant> variants = new HashMap<>();
        for (Fish fish : TrophyCatalog.all()) {
            for (TrophyTier tier : TrophyTier.values()) {
                Variant variant = new Variant(fish, tier);
                for (String id : ids(fish, tier)) variants.put(id, variant);
                variants.put(fish.key().replace("_", "").toUpperCase(Locale.ROOT) + tier, variant);
            }
        }
        return Map.copyOf(variants);
    }

    private static String id(Variant variant) {
        return variant.fish().idBase().replace("OBFUSCATED_", "OBFUSCATED_FISH_").replace("LAVAHORSE", "LAVA_HORSE")
                + "_" + variant.tier();
    }

    /** One id for a trophy fish, whichever way the game wrote its name or id. */
    static Optional<String> id(String text) {
        Variant variant = VARIANTS.get(text);
        if (variant == null) {
            variant = VARIANTS.get(text.strip().toUpperCase(Locale.ROOT).replace(" ", "").replace("-", ""));
        }
        return Optional.ofNullable(variant).map(TrophyInventory::id);
    }

    /** Magmafish for one, 0 for anything that is not a trophy fish. */
    static int fillet(String id) {
        Variant variant = VARIANTS.get(id);
        return variant == null ? 0 : variant.fish().fillet().get(variant.tier().ordinal());
    }

    private static Variant identify(SkyblockItem item) {
        Variant variant = VARIANTS.get(item.id());
        return variant != null ? variant : VARIANTS.get(item.name().strip().toUpperCase(Locale.ROOT)
                .replace(" ", "").replace("-", ""));
    }

    void inventory(InventorySnapshot snapshot) {
        for (int slot = 0; slot < SLOTS; slot++) {
            SkyblockItem item = snapshot.slots().get(slot);
            if (item == held[slot]) continue;
            held[slot] = item;
            variants[slot] = item == null ? null : identify(item);
        }
    }

    private boolean npcOnly() {
        return prices.valuation() == Valuation.NPC;
    }

    /** What the Magmafish bring, empty when that is unknown. */
    private OptionalDouble coins(long magma) {
        var price = npcOnly() ? prices.worthOf("MAGMA_FISH") : prices.bazaarSell("MAGMA_FISH");
        return price.isPresent() ? OptionalDouble.of(magma * price.getAsDouble()) : OptionalDouble.empty();
    }

    private Advice advice(SkyblockItem item, Variant variant) {
        Fish fish = variant.fish();
        int magma = fish.fillet().get(variant.tier().ordinal());
        var keep = book.keep(fish.key());
        var coins = coins(magma);
        // Without the Auction House there is nothing to sell the fish for.
        double bin = npcOnly() ? 0 : prices.lowestBin(prices.priceKey(item)).orElse(0);
        boolean sell = keep.isEmpty() && coins.isPresent() && bin * 100 > coins.getAsDouble() * (100 + margin);
        return new Advice(variant, magma, coins, keep, sell ? bin : 0);
    }

    Totals evaluate(long sellMargin) {
        margin = sellMargin;
        marks.clear();
        long fillet = 0, keep = 0, sell = 0, magma = 0;
        Map<String, Integer> bait = new TreeMap<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            if (variants[slot] == null) continue;
            SkyblockItem item = held[slot];
            Advice a = advice(item, variants[slot]);
            int count = item.count();
            if (a.keep().isPresent()) {
                keep += count;
                bait.merge(a.variant().fish().name(), count, Integer::sum);
                marks.put(item, SlotDecoration.highlight(KEEP_TINT));
            } else if (a.sell() > 0) {
                sell += count;
                marks.put(item, SlotDecoration.highlight(SELL_TINT));
            } else {
                fillet += count;
                magma += (long) a.magma() * count;
            }
        }
        return new Totals(fillet, keep, sell, magma, coins(magma), bait);
    }

    Optional<SlotDecoration> mark(SkyblockItem item) {
        // Looking a stack up hashes its lore.
        return marks.isEmpty() ? Optional.empty() : Optional.ofNullable(marks.get(item));
    }

    static String estimate(OptionalDouble coins, int count) {
        return coins.isEmpty() ? "" : " (~" + FishingProfit.compact(Math.round(coins.getAsDouble() * count)) + ")";
    }

    List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        if (item != hovered) {
            hovered = item;
            hoveredVariant = identify(item);
        }
        Variant variant = hoveredVariant;
        if (variant == null) return List.of();
        Advice a = advice(item, variant);
        int count = shift ? item.count() : 1;
        var value = new TooltipLine("Fillet: " + count * a.magma() + " Magmafish"
                + estimate(a.coins(), count), TooltipLine.GRAY);
        TooltipLine status;
        if (a.keep().isPresent()) status = new TooltipLine("Keep: " + a.keep().get(), TooltipLine.YELLOW);
        else if (a.sell() > 0) status = new TooltipLine("Sells for more on AH"
                + estimate(OptionalDouble.of(a.sell()), count), TooltipLine.AQUA);
        else status = new TooltipLine("Duplicate · fillet", TooltipLine.GRAY);
        return List.of(value, status);
    }
}
