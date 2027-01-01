package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;

@Experimental
public final class EnchantValue {
    private static final Set<String> STACKING = Set.of("ABSORB", "CHAMPION", "COMPACT", "CULTIVATING",
            "EXPERTISE", "HECATOMB", "TOXOPHILITE");

    private EnchantValue() {}

    @Experimental
    public record Priced(double coins, List<Part> parts, int unpriced) {}

    public static Priced coins(SkyblockItem item, Prices prices) {
        var weights = ValueWeights.load();
        List<Part> books = new ArrayList<>();
        double total = 0;
        int missing = 0;
        for (var entry : new TreeMap<>(item.enchantments()).entrySet()) {
            String id = entry.getKey().strip().toUpperCase(Locale.ROOT);
            if (id.isEmpty() || id.equals("EFFICIENCY") || entry.getValue() <= 0) continue;
            int free = weights.freeLevel(item.id(), id);
            if (entry.getValue() <= free) continue;
            int level = STACKING.contains(id) ? 1 : entry.getValue();
            String prefix = "ENCHANTMENT_" + id + "_";
            int source = level;
            var price = PartPrice.of(prefix + source, prices);
            while (price.coins().isEmpty() && level <= 5 && source > 1) {
                price = PartPrice.of(prefix + --source, prices);
            }
            if (price.coins().isEmpty()) {
                source = level;
                missing++;
            }
            int copies = 1 << (level - source);
            // Combining starts from the level the item is made with, so those copies are not bought.
            if (free >= source) copies -= 1 << (free - source);
            boolean ultimate = id.startsWith("ULTIMATE_");
            String label = ProductNames.enchantmentName(id) + " " + EstimateFormat.roman(source);
            Part book = new Part(ultimate ? "ultimate" : "ench", label, prefix + source, copies, price);
            books.add(book);
            total += book.coins();
        }
        return new Priced(total, List.copyOf(books), missing);
    }
}
