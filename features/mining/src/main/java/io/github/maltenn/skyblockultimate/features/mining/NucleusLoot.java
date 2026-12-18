package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

final class NucleusLoot {
    record Item(String name, long count) {}
    record Block(List<Item> items, Map<String, Long> powder, long hotmXp, int untypedBooks) {}

    private final Map<String, Long> items = new LinkedHashMap<>();
    private final Map<String, Long> powder = new LinkedHashMap<>();
    private Instant deadline;
    private long xp;
    private int books;

    Optional<Block> accept(TextMatch line, Instant now) {
        if (line.pattern() == NucleusProfitPatterns.LOOT) {
            var previous = finish();
            deadline = now.plusSeconds(3);
            return previous;
        }
        if (line.pattern() == ChestPatterns.END) return finish();
        var expired = expire(now);
        if (deadline != null && line.pattern() == NucleusProfitPatterns.REWARD) {
            String raw = line.group("front") == null ? line.group("amount") : line.group("front");
            long count = raw == null ? 1 : MiningTab.number(raw).orElse(0);
            if (count > 0 && count <= Integer.MAX_VALUE) add(line.group("item").strip(), count);
        }
        return expired;
    }

    private void add(String name, long count) {
        if (name.endsWith(" Powder")) {
            powder.merge(name.substring(0, name.length() - 7).toLowerCase(Locale.ROOT), count, Long::sum);
        } else if (name.equalsIgnoreCase("HOTM Experience")) {
            xp += count;
        } else if (name.equals("Enchanted Book")) {
            if (count <= Integer.MAX_VALUE - books) books += (int) count;
        } else {
            items.merge(name, count, Long::sum);
        }
    }

    Optional<Block> expire(Instant now) {
        return deadline != null && !now.isBefore(deadline) ? finish() : Optional.empty();
    }

    private Optional<Block> finish() {
        if (deadline == null) return Optional.empty();
        var block = new Block(items.entrySet().stream().map(e -> new Item(e.getKey(), e.getValue())).toList(),
                Map.copyOf(powder), xp, books);
        deadline = null;
        items.clear();
        powder.clear();
        xp = books = 0;
        return Optional.of(block);
    }
}
