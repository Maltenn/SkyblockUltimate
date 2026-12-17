package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class EnchantValue {
    private static final Set<String> STACKING = Set.of("ABSORB", "CHAMPION", "COMPACT", "CULTIVATING",
            "EXPERTISE", "HECATOMB", "TOXOPHILITE");

    private EnchantValue() {}

    record Priced(double coins, List<Part> parts, int unpriced) {}

    static Priced coins(SkyblockItem item, Prices prices) {
        List<Part> books = new ArrayList<>();
        double total = 0;
        int missing = 0;
        for (var entry : item.enchantments().entrySet()) {
            String id = entry.getKey().strip().toUpperCase(Locale.ROOT);
            if (id.isEmpty() || id.equals("EFFICIENCY") || entry.getValue() <= 0) continue;
            int level = STACKING.contains(id) ? 1 : entry.getValue();
            String prefix = "ENCHANTMENT_" + id + "_";
            int source = level;
            var price = prices.valueOf(prefix + source);
            while (price.isEmpty() && level <= 5 && source > 1) {
                price = prices.valueOf(prefix + --source);
            }
            if (price.isEmpty()) {
                source = level;
                missing++;
            }
            boolean ultimate = id.startsWith("ULTIMATE_");
            String label = Part.name(id) + " " + Format.roman(source);
            Part book = new Part(ultimate ? "ultimate" : "ench", label, prefix + source, 1 << (level - source), price);
            books.add(book);
            total += book.coins();
        }
        return new Priced(total, List.copyOf(books), missing);
    }
}
